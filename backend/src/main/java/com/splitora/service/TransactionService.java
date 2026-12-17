package com.splitora.service;

import com.splitora.dto.TransactionDtos.PagedTransactionsResponse;
import com.splitora.dto.TransactionDtos.TransactionResponse;
import com.splitora.entity.WalletTransaction;
import com.splitora.entity.enums.TransactionType;
import com.splitora.repository.WalletTransactionRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class TransactionService {

    private final WalletTransactionRepository transactionRepository;
    private final TransactionMappingHelper txMapper;

    public TransactionService(
            WalletTransactionRepository transactionRepository,
            TransactionMappingHelper txMapper
    ) {
        this.transactionRepository = transactionRepository;
        this.txMapper = txMapper;
    }

    @Transactional(readOnly = true)
    public PagedTransactionsResponse getTransactions(
            Long currentUserId,
            String search,
            String category,
            Instant fromDate,
            Instant toDate,
            String sortBy,
            String sortDir,
            int page,
            int size
    ) {
        String resolvedSortField = switch (sortBy != null ? sortBy : "createdAt") {
            case "amount" -> "amount";
            case "transactionType" -> "transactionType";
            default -> "createdAt";
        };
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(direction, resolvedSortField).and(Sort.by(direction, "id")));

        Specification<WalletTransaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // User visibility: sender, receiver, or active member of transaction's group
            var groupSubquery = query.subquery(Long.class);
            var gmRoot = groupSubquery.from(com.splitora.entity.GroupMember.class);
            groupSubquery.select(gmRoot.get("group").get("id"))
                    .where(
                            cb.equal(gmRoot.get("user").get("id"), currentUserId),
                            cb.isTrue(gmRoot.get("active"))
                    );

            Predicate userVisible = cb.or(
                    cb.equal(root.get("sender").get("id"), currentUserId),
                    cb.equal(root.get("receiver").get("id"), currentUserId),
                    root.get("group").get("id").in(groupSubquery)
            );
            predicates.add(userVisible);

            if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
                switch (category.toUpperCase()) {
                    case "WALLET_FUNDING" -> predicates.add(cb.equal(root.get("transactionType"), TransactionType.WALLET_FUNDING));
                    case "MONEY_SENT" -> predicates.add(cb.and(
                            cb.equal(root.get("transactionType"), TransactionType.PEER_TRANSFER),
                            cb.equal(root.get("sender").get("id"), currentUserId)
                    ));
                    case "MONEY_RECEIVED" -> predicates.add(cb.and(
                            cb.equal(root.get("transactionType"), TransactionType.PEER_TRANSFER),
                            cb.equal(root.get("receiver").get("id"), currentUserId)
                    ));
                    case "SHARED_EXPENSE" -> predicates.add(cb.equal(root.get("transactionType"), TransactionType.SHARED_EXPENSE));
                    case "SETTLEMENT_PAYMENT" -> predicates.add(cb.equal(root.get("transactionType"), TransactionType.SETTLEMENT_PAYMENT));
                    default -> {
                    }
                }
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), toDate));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                var senderJoin = root.join("sender", jakarta.persistence.criteria.JoinType.LEFT);
                var receiverJoin = root.join("receiver", jakarta.persistence.criteria.JoinType.LEFT);
                var groupJoin = root.join("group", jakarta.persistence.criteria.JoinType.LEFT);

                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("referenceCode")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern),
                        cb.like(cb.lower(senderJoin.get("username")), pattern),
                        cb.like(cb.lower(senderJoin.get("fullName")), pattern),
                        cb.like(cb.lower(receiverJoin.get("username")), pattern),
                        cb.like(cb.lower(receiverJoin.get("fullName")), pattern),
                        cb.like(cb.lower(groupJoin.get("name")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<WalletTransaction> pageResult = transactionRepository.findAll(spec, pageable);
        List<TransactionResponse> items = pageResult.getContent().stream()
                .map(tx -> txMapper.toDto(tx, currentUserId))
                .toList();

        return new PagedTransactionsResponse(
                items,
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.getTotalPages()
        );
    }
}

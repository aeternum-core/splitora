package com.splitora.service;

import com.splitora.domain.SharedExpenseOperation;
import com.splitora.dto.ExpenseDtos.*;
import com.splitora.entity.*;
import com.splitora.entity.enums.ExpenseCategory;
import com.splitora.entity.enums.ExpenseStatus;
import com.splitora.entity.enums.NotificationType;
import com.splitora.exception.InvalidFinancialOperationException;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.repository.ExpenseRepository;
import com.splitora.repository.GroupMemberRepository;
import com.splitora.repository.UserRepository;
import com.splitora.repository.WalletTransactionRepository;
import com.splitora.service.strategy.SplitStrategy;
import com.splitora.service.strategy.SplitStrategyFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final WalletTransactionRepository transactionRepository;
    private final GroupService groupService;
    private final SplitStrategyFactory splitStrategyFactory;
    private final NotificationService notificationService;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            GroupMemberRepository memberRepository,
            UserRepository userRepository,
            WalletTransactionRepository transactionRepository,
            GroupService groupService,
            SplitStrategyFactory splitStrategyFactory,
            NotificationService notificationService
    ) {
        this.expenseRepository = expenseRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.groupService = groupService;
        this.splitStrategyFactory = splitStrategyFactory;
        this.notificationService = notificationService;
    }

    @Transactional
    public ExpenseResponse createExpense(Long currentUserId, CreateExpenseRequest request) {
        String idempotencyKey = normalizeKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<Expense> existing = expenseRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return groupService.toExpenseDto(existing.get());
            }
        }

        ExpenseGroup group = groupService.getGroupAndAssertActiveMember(currentUserId, request.groupId());
        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Expense saved = createAndPersistExpense(
                group,
                creator,
                request.paidByUserId(),
                request.description(),
                request.category(),
                request.totalAmount(),
                request.splitMethod(),
                request.expenseDate(),
                request.participants(),
                idempotencyKey
        );

        return groupService.toExpenseDto(saved);
    }

    @Transactional
    public ExpenseResponse updateExpense(Long currentUserId, Long expenseId, UpdateExpenseRequest request) {
        Expense original = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found."));
        ExpenseGroup group = groupService.getGroupAndAssertActiveMember(currentUserId, original.getGroup().getId());

        if (original.getStatus() == ExpenseStatus.REVERSED) {
            throw new InvalidFinancialOperationException("Cannot edit an already reversed expense.");
        }

        User actor = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Expense replacement = createAndPersistExpense(
                group,
                actor,
                request.paidByUserId(),
                request.description(),
                request.category(),
                request.totalAmount(),
                request.splitMethod(),
                request.expenseDate(),
                request.participants(),
                null
        );

        original.markReversed(replacement.getId());
        expenseRepository.save(original);

        return groupService.toExpenseDto(replacement);
    }

    @Transactional
    public ExpenseResponse reverseExpense(Long currentUserId, Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found."));
        groupService.getGroupAndAssertActiveMember(currentUserId, expense.getGroup().getId());

        if (expense.getStatus() == ExpenseStatus.REVERSED) {
            throw new InvalidFinancialOperationException("This expense has already been reversed.");
        }

        expense.markReversed(null);
        expenseRepository.save(expense);
        return groupService.toExpenseDto(expense);
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> listExpenses(Long currentUserId, Long groupId) {
        if (groupId != null) {
            groupService.getGroupAndAssertActiveMember(currentUserId, groupId);
            return expenseRepository.findAllByGroupIdWithDetails(groupId).stream()
                    .map(groupService::toExpenseDto)
                    .toList();
        }
        return expenseRepository.findAllAccessibleByUser(currentUserId).stream()
                .map(groupService::toExpenseDto)
                .toList();
    }

    private Expense createAndPersistExpense(
            ExpenseGroup group,
            User actor,
            Long paidByUserId,
            String description,
            ExpenseCategory category,
            BigDecimal totalAmount,
            com.splitora.entity.enums.SplitMethod splitMethod,
            Instant expenseDate,
            List<ExpenseParticipantInput> participantInputs,
            String idempotencyKey
    ) {
        if (!memberRepository.existsByGroupIdAndUserIdAndActiveTrue(group.getId(), paidByUserId)) {
            throw new InvalidFinancialOperationException("Payer must be an active member of the group.");
        }
        User paidByUser = userRepository.findById(paidByUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Payer user not found."));

        BigDecimal normalizedTotal = Wallet.validateAndNormalizeAmount(totalAmount);

        List<GroupMember> activeMembers = memberRepository.findActiveByGroupIdWithUser(group.getId());
        Map<Long, User> activeMemberUsers = new HashMap<>();
        activeMembers.forEach(gm -> activeMemberUsers.put(gm.getUser().getId(), gm.getUser()));

        List<SplitStrategy.SplitInput> strategyInputs = new ArrayList<>(participantInputs.size());
        for (ExpenseParticipantInput input : participantInputs) {
            if (!activeMemberUsers.containsKey(input.userId())) {
                throw new InvalidFinancialOperationException(
                        "All participants must be active members of \"" + group.getName() + "\".");
            }
            strategyInputs.add(new SplitStrategy.SplitInput(
                    input.userId(), input.exactAmount(), input.percentage()));
        }

        SplitStrategy strategy = splitStrategyFactory.getStrategy(splitMethod);
        List<SplitStrategy.CalculatedShare> shares = strategy.calculateShares(normalizedTotal, strategyInputs);

        Expense expense = new Expense(
                group,
                paidByUser,
                actor,
                description.trim(),
                category,
                normalizedTotal,
                splitMethod,
                expenseDate,
                idempotencyKey
        );

        for (SplitStrategy.CalculatedShare share : shares) {
            User participantUser = activeMemberUsers.get(share.userId());
            expense.addParticipant(new ExpenseParticipant(
                    expense,
                    participantUser,
                    share.shareAmount(),
                    share.sharePercentage()
            ));
        }

        expense = expenseRepository.save(expense);

        SharedExpenseOperation ledgerOp = new SharedExpenseOperation(
                normalizedTotal,
                description.trim(),
                idempotencyKey != null ? idempotencyKey + "-ledger" : null
        );
        WalletTransaction tx = ledgerOp.createLedgerEntry(
                null,
                paidByUser,
                null,
                group,
                expense,
                null,
                null,
                null
        );
        transactionRepository.save(tx);

        for (SplitStrategy.CalculatedShare share : shares) {
            User participant = activeMemberUsers.get(share.userId());
            if (!participant.getId().equals(actor.getId())) {
                notificationService.createNotification(
                        participant,
                        "New Shared Expense",
                        paidByUser.getFullName() + " paid ₹" + normalizedTotal.toPlainString()
                                + " for \"" + expense.getDescription() + "\" in " + group.getName()
                                + ". Your share: ₹" + share.shareAmount().toPlainString(),
                        NotificationType.EXPENSE,
                        expense.getId()
                );
            }
        }

        return expense;
    }

    private String normalizeKey(String key) {
        return (key == null || key.isBlank()) ? null : key.trim();
    }
}

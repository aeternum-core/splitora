package com.splitora.service;

import com.splitora.domain.AbstractLedgerOperation;
import com.splitora.domain.SettlementPaymentOperation;
import com.splitora.dto.DebtAndSettlementDtos.*;
import com.splitora.entity.*;
import com.splitora.entity.enums.NotificationType;
import com.splitora.entity.enums.PaymentMethod;
import com.splitora.entity.enums.SettlementStatus;
import com.splitora.exception.InvalidFinancialOperationException;
import com.splitora.exception.ResourceNotFoundException;
import com.splitora.exception.UnauthorizedAccessException;
import com.splitora.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;
    private final GroupService groupService;
    private final NotificationService notificationService;

    public SettlementService(
            SettlementRepository settlementRepository,
            GroupMemberRepository memberRepository,
            UserRepository userRepository,
            WalletRepository walletRepository,
            WalletTransactionRepository transactionRepository,
            GroupService groupService,
            NotificationService notificationService
    ) {
        this.settlementRepository = settlementRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.groupService = groupService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> listSettlements(Long currentUserId, Long groupId) {
        if (groupId != null) {
            groupService.getGroupAndAssertActiveMember(currentUserId, groupId);
            return settlementRepository.findByGroupIdWithUsers(groupId).stream()
                    .map(groupService::toSettlementDto)
                    .toList();
        }
        return settlementRepository.findAllAccessibleByUser(currentUserId).stream()
                .map(groupService::toSettlementDto)
                .toList();
    }

    @Transactional
    public SettlementResponse createSettlement(Long currentUserId, CreateSettlementRequest request) {
        String idempotencyKey = normalizeKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<Settlement> existing = settlementRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return groupService.toSettlementDto(existing.get());
            }
        }

        ExpenseGroup group = groupService.getGroupAndAssertActiveMember(currentUserId, request.groupId());

        if (request.payerUserId().equals(request.receiverUserId())) {
            throw new InvalidFinancialOperationException("Self-settlement is not allowed.");
        }

        assertMemberInGroupHistory(group.getId(), request.payerUserId(), "Payer");
        assertMemberInGroupHistory(group.getId(), request.receiverUserId(), "Receiver");

        PaymentMethod method = request.paymentMethod() != null ? request.paymentMethod() : PaymentMethod.WALLET;
        BigDecimal normalizedAmount = Wallet.validateAndNormalizeAmount(request.amount());

        if (!request.markAsPending() && method == PaymentMethod.WALLET && !currentUserId.equals(request.payerUserId())) {
            throw new UnauthorizedAccessException(
                    "Only the payer can authorize an immediate wallet settlement from their wallet.");
        }

        validateOutstandingObligation(currentUserId, group.getId(), request.payerUserId(), request.receiverUserId(), normalizedAmount);

        User payer = userRepository.findById(request.payerUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Payer not found."));
        User receiver = userRepository.findById(request.receiverUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found."));
        User creator = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String referenceCode = AbstractLedgerOperation.generateReferenceCode();
        SettlementStatus status = request.markAsPending() ? SettlementStatus.PENDING : SettlementStatus.COMPLETED;

        Settlement settlement = new Settlement(
                group,
                payer,
                receiver,
                normalizedAmount,
                method,
                status,
                request.note() != null ? request.note().trim() : null,
                referenceCode,
                idempotencyKey,
                creator,
                request.markAsPending() ? null : Instant.now()
        );
        settlement = settlementRepository.save(settlement);

        if (!request.markAsPending()) {
            executeCompletedSettlementAccounting(settlement, group, payer, receiver, method, idempotencyKey);
        } else {
            notificationService.createNotification(
                    payer,
                    "Pending Settlement Request",
                    "A settlement of ₹" + normalizedAmount.toPlainString() + " to " + receiver.getFullName()
                            + " in " + group.getName() + " is pending your payment.",
                    NotificationType.SETTLEMENT,
                    settlement.getId()
            );
        }

        return groupService.toSettlementDto(settlement);
    }

    @Transactional
    public SettlementResponse completePendingSettlement(Long currentUserId, Long settlementId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement not found."));
        ExpenseGroup group = groupService.getGroupAndAssertActiveMember(currentUserId, settlement.getGroup().getId());

        if (settlement.getStatus() != SettlementStatus.PENDING) {
            throw new InvalidFinancialOperationException("Only pending settlements can be completed.");
        }

        User payer = settlement.getPayer();
        User receiver = settlement.getReceiver();

        if (settlement.getPaymentMethod() == PaymentMethod.WALLET && !currentUserId.equals(payer.getId())) {
            throw new UnauthorizedAccessException(
                    "Only the payer (@" + payer.getUsername() + ") can complete a wallet-backed settlement.");
        }
        if (settlement.getPaymentMethod() == PaymentMethod.EXTERNAL
                && !currentUserId.equals(payer.getId())
                && !currentUserId.equals(receiver.getId())) {
            throw new UnauthorizedAccessException("Only the payer or receiver can confirm this settlement.");
        }

        validateOutstandingObligation(
                currentUserId,
                group.getId(),
                payer.getId(),
                receiver.getId(),
                settlement.getAmount()
        );

        settlement.markCompleted();
        settlement = settlementRepository.save(settlement);

        executeCompletedSettlementAccounting(
                settlement,
                group,
                payer,
                receiver,
                settlement.getPaymentMethod(),
                settlement.getIdempotencyKey()
        );

        return groupService.toSettlementDto(settlement);
    }

    @Transactional
    public SettlementResponse cancelPendingSettlement(Long currentUserId, Long settlementId) {
        Settlement settlement = settlementRepository.findById(settlementId)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement not found."));
        groupService.getGroupAndAssertActiveMember(currentUserId, settlement.getGroup().getId());

        if (settlement.getStatus() != SettlementStatus.PENDING) {
            throw new InvalidFinancialOperationException("Only pending settlements can be cancelled.");
        }
        if (!currentUserId.equals(settlement.getPayer().getId())
                && !currentUserId.equals(settlement.getReceiver().getId())
                && !currentUserId.equals(settlement.getCreatedBy().getId())) {
            throw new UnauthorizedAccessException("You cannot cancel this settlement.");
        }

        settlement.markCancelled();
        settlement = settlementRepository.save(settlement);
        return groupService.toSettlementDto(settlement);
    }

    private void executeCompletedSettlementAccounting(
            Settlement settlement,
            ExpenseGroup group,
            User payer,
            User receiver,
            PaymentMethod method,
            String idempotencyKey
    ) {
        BigDecimal payerBalanceAfter = null;
        BigDecimal receiverBalanceAfter = null;
        Wallet payerWallet = null;

        if (method == PaymentMethod.WALLET) {
            Wallet firstLock = walletRepository.findByUserIdForUpdate(Math.min(payer.getId(), receiver.getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
            Wallet secondLock = walletRepository.findByUserIdForUpdate(Math.max(payer.getId(), receiver.getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));

            payerWallet = firstLock.getUser().getId().equals(payer.getId()) ? firstLock : secondLock;
            Wallet receiverWallet = firstLock.getUser().getId().equals(receiver.getId()) ? firstLock : secondLock;

            payerBalanceAfter = payerWallet.debit(settlement.getAmount());
            receiverBalanceAfter = receiverWallet.credit(settlement.getAmount());

            walletRepository.save(payerWallet);
            walletRepository.save(receiverWallet);
        }

        SettlementPaymentOperation operation = new SettlementPaymentOperation(
                settlement.getAmount(),
                settlement.getNote(),
                idempotencyKey != null ? idempotencyKey + "-ledger" : null
        );
        WalletTransaction tx = operation.createLedgerEntry(
                payerWallet,
                payer,
                receiver,
                group,
                null,
                settlement,
                payerBalanceAfter,
                receiverBalanceAfter
        );
        transactionRepository.save(tx);

        notificationService.createNotification(
                receiver,
                "Settlement Received",
                payer.getFullName() + " settled ₹" + settlement.getAmount().toPlainString()
                        + " in \"" + group.getName() + "\" (" + method.name() + ").",
                NotificationType.SETTLEMENT,
                settlement.getId()
        );
        notificationService.createNotification(
                payer,
                "Settlement Completed",
                "You settled ₹" + settlement.getAmount().toPlainString() + " with "
                        + receiver.getFullName() + " in \"" + group.getName() + "\".",
                NotificationType.SETTLEMENT,
                settlement.getId()
        );
    }

    private void validateOutstandingObligation(
            Long currentUserId,
            Long groupId,
            Long payerId,
            Long receiverId,
            BigDecimal amount
    ) {
        GroupDebtSummaryResponse debtSummary = groupService.getGroupDebtSummary(currentUserId, groupId);

        BigDecimal payerBalance = debtSummary.memberBalances().stream()
                .filter(b -> b.userId().equals(payerId))
                .map(MemberBalanceDto::netBalance)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        BigDecimal receiverBalance = debtSummary.memberBalances().stream()
                .filter(b -> b.userId().equals(receiverId))
                .map(MemberBalanceDto::netBalance)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        if (payerBalance.compareTo(BigDecimal.ZERO) >= 0) {
            throw new InvalidFinancialOperationException("Selected payer does not currently owe anything in this group.");
        }
        if (receiverBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialOperationException("Selected receiver is not currently owed anything in this group.");
        }

        BigDecimal payerOwes = payerBalance.abs();
        BigDecimal maxSettleable = payerOwes.min(receiverBalance);
        if (amount.compareTo(maxSettleable) > 0) {
            throw new InvalidFinancialOperationException(
                    "Settlement amount ₹" + amount.toPlainString()
                            + " exceeds the settleable obligation of ₹" + maxSettleable.toPlainString() + ".");
        }
    }

    private void assertMemberInGroupHistory(Long groupId, Long userId, String roleLabel) {
        if (memberRepository.findByGroupIdAndUserId(groupId, userId).isEmpty()) {
            throw new InvalidFinancialOperationException(roleLabel + " is not a member of this group.");
        }
    }

    private String normalizeKey(String key) {
        return (key == null || key.isBlank()) ? null : key.trim();
    }
}

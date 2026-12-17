package com.splitora.dto;

import com.splitora.entity.enums.PaymentMethod;
import com.splitora.entity.enums.SettlementStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class DebtAndSettlementDtos {

    private DebtAndSettlementDtos() {
    }

    public record MemberBalanceDto(
            Long userId,
            String fullName,
            String username,
            String avatarColor,
            boolean activeMember,
            BigDecimal netBalance,
            String position // CREDITOR, DEBTOR, SETTLED
    ) {
    }

    public record SuggestedTransferDto(
            Long fromUserId,
            String fromFullName,
            String fromUsername,
            Long toUserId,
            String toFullName,
            String toUsername,
            BigDecimal amount
    ) {
    }

    public record GroupDebtSummaryResponse(
            Long groupId,
            String groupName,
            BigDecimal totalOwed,
            BigDecimal totalReceivable,
            BigDecimal balanceChecksum,
            int suggestedTransferCount,
            boolean allSettled,
            String algorithmName,
            boolean guaranteedMinimumTransfers,
            String algorithmDescription,
            List<MemberBalanceDto> memberBalances,
            List<SuggestedTransferDto> suggestedTransfers
    ) {
    }

    public record CreateSettlementRequest(
            @NotNull(message = "Group ID is required.")
            Long groupId,

            @NotNull(message = "Payer user ID is required.")
            Long payerUserId,

            @NotNull(message = "Receiver user ID is required.")
            Long receiverUserId,

            @NotNull(message = "Settlement amount is required.")
            @DecimalMin(value = "0.01", message = "Settlement amount must be at least ₹0.01.")
            @DecimalMax(value = "1000000.00", message = "Maximum settlement amount is ₹10,00,000.00.")
            @Digits(integer = 10, fraction = 2, message = "Amount may have at most 2 decimal places.")
            BigDecimal amount,

            PaymentMethod paymentMethod,

            boolean markAsPending,

            @Size(max = 255, message = "Note must be at most 255 characters.")
            String note,

            @Size(max = 100)
            String idempotencyKey
    ) {
    }

    public record SettlementResponse(
            Long id,
            Long groupId,
            String groupName,
            Long payerUserId,
            String payerFullName,
            String payerUsername,
            Long receiverUserId,
            String receiverFullName,
            String receiverUsername,
            BigDecimal amount,
            PaymentMethod paymentMethod,
            SettlementStatus status,
            String referenceCode,
            String note,
            Instant settledAt,
            Instant createdAt
    ) {
    }
}

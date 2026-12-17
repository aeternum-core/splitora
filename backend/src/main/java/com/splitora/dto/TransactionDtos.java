package com.splitora.dto;

import com.splitora.entity.enums.TransactionStatus;
import com.splitora.entity.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class TransactionDtos {

    private TransactionDtos() {
    }

    public record TransactionResponse(
            Long id,
            String referenceCode,
            TransactionType rawType,
            String displayCategory, // WALLET_FUNDING, MONEY_SENT, MONEY_RECEIVED, SHARED_EXPENSE, SETTLEMENT_PAYMENT
            String direction,       // CREDIT, DEBIT, NEUTRAL
            BigDecimal amount,
            BigDecimal balanceAfterForCurrentUser,
            Long senderUserId,
            String senderFullName,
            String senderUsername,
            Long receiverUserId,
            String receiverFullName,
            String receiverUsername,
            Long groupId,
            String groupName,
            Long expenseId,
            Long settlementId,
            String description,
            TransactionStatus status,
            Instant createdAt
    ) {
    }

    public record PagedTransactionsResponse(
            List<TransactionResponse> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}

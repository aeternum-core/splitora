package com.splitora.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class WalletDtos {

    private WalletDtos() {
    }

    public record AddFundsRequest(
            @NotNull(message = "Amount is required.")
            @DecimalMin(value = "0.01", message = "Amount must be at least ₹0.01.")
            @DecimalMax(value = "1000000.00", message = "Maximum single funding amount is ₹10,00,000.00.")
            @Digits(integer = 10, fraction = 2, message = "Amount may have at most 2 decimal places.")
            BigDecimal amount,

            @Size(max = 200, message = "Note must be at most 200 characters.")
            String note,

            @Size(max = 100)
            String idempotencyKey
    ) {
    }

    public record TransferRequest(
            @NotBlank(message = "Recipient username or email is required.")
            String recipientIdentifier,

            @NotNull(message = "Amount is required.")
            @DecimalMin(value = "0.01", message = "Transfer amount must be at least ₹0.01.")
            @DecimalMax(value = "1000000.00", message = "Maximum single transfer is ₹10,00,000.00.")
            @Digits(integer = 10, fraction = 2, message = "Amount may have at most 2 decimal places.")
            BigDecimal amount,

            @Size(max = 200, message = "Note must be at most 200 characters.")
            String note,

            @Size(max = 100)
            String idempotencyKey
    ) {
    }

    public record WalletResponse(
            Long walletId,
            Long userId,
            BigDecimal balance,
            String currency,
            BigDecimal totalFunded,
            BigDecimal totalIncoming,
            BigDecimal totalOutgoing,
            Instant updatedAt,
            List<TransactionDtos.TransactionResponse> recentActivity
    ) {
    }
}

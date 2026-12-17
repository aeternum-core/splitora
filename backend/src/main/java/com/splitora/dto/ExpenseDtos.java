package com.splitora.dto;

import com.splitora.entity.enums.ExpenseCategory;
import com.splitora.entity.enums.ExpenseStatus;
import com.splitora.entity.enums.SplitMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    public record ExpenseParticipantInput(
            @NotNull(message = "Participant user ID is required.")
            Long userId,

            @Digits(integer = 10, fraction = 2, message = "Exact share may have at most 2 decimal places.")
            BigDecimal exactAmount,

            @Digits(integer = 3, fraction = 4, message = "Percentage may have at most 4 decimal places.")
            BigDecimal percentage
    ) {
    }

    public record CreateExpenseRequest(
            @NotNull(message = "Group ID is required.")
            Long groupId,

            @NotNull(message = "Payer user ID is required.")
            Long paidByUserId,

            @NotBlank(message = "Expense description is required.")
            @Size(min = 2, max = 255, message = "Description must be between 2 and 255 characters.")
            String description,

            ExpenseCategory category,

            @NotNull(message = "Total amount is required.")
            @DecimalMin(value = "0.01", message = "Expense amount must be at least ₹0.01.")
            @DecimalMax(value = "1000000.00", message = "Expense amount cannot exceed ₹10,00,000.00.")
            @Digits(integer = 10, fraction = 2, message = "Amount may have at most 2 decimal places.")
            BigDecimal totalAmount,

            @NotNull(message = "Split method is required.")
            SplitMethod splitMethod,

            Instant expenseDate,

            @NotEmpty(message = "At least one participant must be selected.")
            @Valid
            List<ExpenseParticipantInput> participants,

            @Size(max = 100)
            String idempotencyKey
    ) {
    }

    public record UpdateExpenseRequest(
            @NotNull(message = "Payer user ID is required.")
            Long paidByUserId,

            @NotBlank(message = "Expense description is required.")
            @Size(min = 2, max = 255, message = "Description must be between 2 and 255 characters.")
            String description,

            ExpenseCategory category,

            @NotNull(message = "Total amount is required.")
            @DecimalMin(value = "0.01", message = "Expense amount must be at least ₹0.01.")
            @DecimalMax(value = "1000000.00", message = "Expense amount cannot exceed ₹10,00,000.00.")
            @Digits(integer = 10, fraction = 2, message = "Amount may have at most 2 decimal places.")
            BigDecimal totalAmount,

            @NotNull(message = "Split method is required.")
            SplitMethod splitMethod,

            Instant expenseDate,

            @NotEmpty(message = "At least one participant must be selected.")
            @Valid
            List<ExpenseParticipantInput> participants
    ) {
    }

    public record ExpenseParticipantDto(
            Long userId,
            String fullName,
            String username,
            String avatarColor,
            BigDecimal shareAmount,
            BigDecimal sharePercentage
    ) {
    }

    public record ExpenseResponse(
            Long id,
            Long groupId,
            String groupName,
            Long paidByUserId,
            String paidByFullName,
            String paidByUsername,
            Long createdByUserId,
            String description,
            ExpenseCategory category,
            BigDecimal totalAmount,
            SplitMethod splitMethod,
            ExpenseStatus status,
            Long reversedByExpenseId,
            Instant expenseDate,
            Instant createdAt,
            List<ExpenseParticipantDto> participants
    ) {
    }
}

package com.splitora.domain;

import com.splitora.entity.ExpenseGroup;
import com.splitora.entity.User;
import com.splitora.entity.enums.TransactionType;
import com.splitora.exception.InvalidFinancialOperationException;

import java.math.BigDecimal;

public class SharedExpenseOperation extends AbstractLedgerOperation {

    public SharedExpenseOperation(BigDecimal amount, String note, String idempotencyKey) {
        super(amount, note, idempotencyKey);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.SHARED_EXPENSE;
    }

    @Override
    protected void validateOperationRules(User sender, User receiver, ExpenseGroup group) {
        if (sender == null || group == null) {
            throw new InvalidFinancialOperationException("Payer and group are required for a shared expense.");
        }
    }

    @Override
    protected String buildDescription(User sender, User receiver, ExpenseGroup group) {
        String base = (note != null && !note.isBlank()) ? note.trim() : "Shared expense";
        return base + " (" + group.getName() + ")";
    }
}

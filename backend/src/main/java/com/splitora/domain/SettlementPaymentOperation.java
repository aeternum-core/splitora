package com.splitora.domain;

import com.splitora.entity.ExpenseGroup;
import com.splitora.entity.User;
import com.splitora.entity.enums.TransactionType;
import com.splitora.exception.InvalidFinancialOperationException;

import java.math.BigDecimal;

public class SettlementPaymentOperation extends AbstractLedgerOperation {

    public SettlementPaymentOperation(BigDecimal amount, String note, String idempotencyKey) {
        super(amount, note, idempotencyKey);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.SETTLEMENT_PAYMENT;
    }

    @Override
    protected void validateOperationRules(User sender, User receiver, ExpenseGroup group) {
        if (sender == null || receiver == null || group == null) {
            throw new InvalidFinancialOperationException("Payer, receiver, and group are required for settlement.");
        }
        if (sender.getId().equals(receiver.getId())) {
            throw new InvalidFinancialOperationException("Self-settlement is not allowed.");
        }
    }

    @Override
    protected String buildDescription(User sender, User receiver, ExpenseGroup group) {
        String prefix = "Settlement in " + group.getName() + ": @" + sender.getUsername() + " -> @" + receiver.getUsername();
        if (note != null && !note.isBlank()) {
            return prefix + " (" + note.trim() + ")";
        }
        return prefix;
    }
}

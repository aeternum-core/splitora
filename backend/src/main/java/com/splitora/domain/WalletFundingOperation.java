package com.splitora.domain;

import com.splitora.entity.ExpenseGroup;
import com.splitora.entity.User;
import com.splitora.entity.enums.TransactionType;
import com.splitora.exception.InvalidFinancialOperationException;

import java.math.BigDecimal;

public class WalletFundingOperation extends AbstractLedgerOperation {

    public WalletFundingOperation(BigDecimal amount, String note, String idempotencyKey) {
        super(amount, note, idempotencyKey);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.WALLET_FUNDING;
    }

    @Override
    protected void validateOperationRules(User sender, User receiver, ExpenseGroup group) {
        if (receiver == null) {
            throw new InvalidFinancialOperationException("Wallet owner is required for funding.");
        }
    }

    @Override
    protected String buildDescription(User sender, User receiver, ExpenseGroup group) {
        if (note != null && !note.isBlank()) {
            return note.trim();
        }
        return "Simulated wallet top-up";
    }
}

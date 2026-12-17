package com.splitora.domain;

import com.splitora.entity.ExpenseGroup;
import com.splitora.entity.User;
import com.splitora.entity.enums.TransactionType;
import com.splitora.exception.InvalidFinancialOperationException;

import java.math.BigDecimal;

public class PeerTransferOperation extends AbstractLedgerOperation {

    public PeerTransferOperation(BigDecimal amount, String note, String idempotencyKey) {
        super(amount, note, idempotencyKey);
    }

    @Override
    public TransactionType getTransactionType() {
        return TransactionType.PEER_TRANSFER;
    }

    @Override
    protected void validateOperationRules(User sender, User receiver, ExpenseGroup group) {
        if (sender == null || receiver == null) {
            throw new InvalidFinancialOperationException("Both sender and receiver are required.");
        }
        if (sender.getId().equals(receiver.getId())) {
            throw new InvalidFinancialOperationException("Self-transfers are not allowed.");
        }
    }

    @Override
    protected String buildDescription(User sender, User receiver, ExpenseGroup group) {
        if (note != null && !note.isBlank()) {
            return note.trim();
        }
        return "Transfer from @" + sender.getUsername() + " to @" + receiver.getUsername();
    }
}

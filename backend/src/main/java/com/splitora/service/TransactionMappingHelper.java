package com.splitora.service;

import com.splitora.dto.TransactionDtos.TransactionResponse;
import com.splitora.entity.WalletTransaction;
import com.splitora.entity.enums.TransactionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class TransactionMappingHelper {

    public TransactionResponse toDto(WalletTransaction tx, Long currentUserId) {
        Long senderId = tx.getSender() != null ? tx.getSender().getId() : null;
        Long receiverId = tx.getReceiver() != null ? tx.getReceiver().getId() : null;

        String displayCategory;
        String direction;
        BigDecimal balanceAfterForUser = null;

        switch (tx.getTransactionType()) {
            case WALLET_FUNDING -> {
                displayCategory = "WALLET_FUNDING";
                direction = "CREDIT";
                balanceAfterForUser = tx.getReceiverBalanceAfter();
            }
            case PEER_TRANSFER -> {
                if (senderId != null && senderId.equals(currentUserId)) {
                    displayCategory = "MONEY_SENT";
                    direction = "DEBIT";
                    balanceAfterForUser = tx.getBalanceAfter();
                } else {
                    displayCategory = "MONEY_RECEIVED";
                    direction = "CREDIT";
                    balanceAfterForUser = tx.getReceiverBalanceAfter();
                }
            }
            case SETTLEMENT_PAYMENT -> {
                displayCategory = "SETTLEMENT_PAYMENT";
                if (senderId != null && senderId.equals(currentUserId)) {
                    direction = "DEBIT";
                    balanceAfterForUser = tx.getBalanceAfter();
                } else if (receiverId != null && receiverId.equals(currentUserId)) {
                    direction = "CREDIT";
                    balanceAfterForUser = tx.getReceiverBalanceAfter();
                } else {
                    direction = "NEUTRAL";
                }
            }
            case SHARED_EXPENSE -> {
                displayCategory = "SHARED_EXPENSE";
                direction = (senderId != null && senderId.equals(currentUserId)) ? "DEBIT" : "NEUTRAL";
            }
            default -> {
                displayCategory = tx.getTransactionType().name();
                direction = "NEUTRAL";
            }
        }

        return new TransactionResponse(
                tx.getId(),
                tx.getReferenceCode(),
                tx.getTransactionType(),
                displayCategory,
                direction,
                tx.getAmount(),
                balanceAfterForUser,
                senderId,
                tx.getSender() != null ? tx.getSender().getFullName() : null,
                tx.getSender() != null ? tx.getSender().getUsername() : null,
                receiverId,
                tx.getReceiver() != null ? tx.getReceiver().getFullName() : null,
                tx.getReceiver() != null ? tx.getReceiver().getUsername() : null,
                tx.getGroup() != null ? tx.getGroup().getId() : null,
                tx.getGroup() != null ? tx.getGroup().getName() : null,
                tx.getExpense() != null ? tx.getExpense().getId() : null,
                tx.getSettlement() != null ? tx.getSettlement().getId() : null,
                tx.getDescription(),
                tx.getStatus(),
                tx.getCreatedAt()
        );
    }
}

package com.splitora.domain;

import com.splitora.entity.Expense;
import com.splitora.entity.ExpenseGroup;
import com.splitora.entity.Settlement;
import com.splitora.entity.User;
import com.splitora.entity.Wallet;
import com.splitora.entity.WalletTransaction;
import com.splitora.entity.enums.TransactionStatus;
import com.splitora.entity.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Abstract base class representing a financial ledger operation.
 * Demonstrates Abstraction, Inheritance, Template Method pattern, and Method Overriding.
 */
public abstract class AbstractLedgerOperation {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    protected final BigDecimal amount;
    protected final String note;
    protected final String idempotencyKey;

    protected AbstractLedgerOperation(BigDecimal amount, String note, String idempotencyKey) {
        this.amount = Wallet.validateAndNormalizeAmount(amount);
        this.note = note;
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * Template method coordinating validation, reference generation, and ledger entry creation.
     */
    public final WalletTransaction createLedgerEntry(
            Wallet primaryWallet,
            User sender,
            User receiver,
            ExpenseGroup group,
            Expense expense,
            Settlement settlement,
            BigDecimal senderBalanceAfter,
            BigDecimal receiverBalanceAfter
    ) {
        validateOperationRules(sender, receiver, group);
        String referenceCode = generateReferenceCode();
        String description = buildDescription(sender, receiver, group);
        return new WalletTransaction(
                referenceCode,
                getTransactionType(),
                primaryWallet,
                sender,
                receiver,
                group,
                expense,
                settlement,
                amount,
                senderBalanceAfter,
                receiverBalanceAfter,
                description,
                TransactionStatus.COMPLETED,
                idempotencyKey
        );
    }

    public abstract TransactionType getTransactionType();

    protected abstract void validateOperationRules(User sender, User receiver, ExpenseGroup group);

    protected abstract String buildDescription(User sender, User receiver, ExpenseGroup group);

    public static String generateReferenceCode() {
        String datePart = LocalDate.now().format(DATE_FORMAT);
        String randomPart = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "TXN-" + datePart + "-" + randomPart;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}

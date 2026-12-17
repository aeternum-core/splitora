package com.splitora.entity;

import com.splitora.entity.enums.TransactionStatus;
import com.splitora.entity.enums.TransactionType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "wallet_transactions")
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference_code", nullable = false, unique = true, length = 64)
    private String referenceCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 30)
    private TransactionType transactionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id")
    private Wallet wallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_user_id")
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_user_id")
    private User receiver;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private ExpenseGroup group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "expense_id")
    private Expense expense;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_id")
    private Settlement settlement;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_after", precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "receiver_balance_after", precision = 19, scale = 2)
    private BigDecimal receiverBalanceAfter;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TransactionStatus status = TransactionStatus.COMPLETED;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected WalletTransaction() {
    }

    public WalletTransaction(
            String referenceCode,
            TransactionType transactionType,
            Wallet wallet,
            User sender,
            User receiver,
            ExpenseGroup group,
            Expense expense,
            Settlement settlement,
            BigDecimal amount,
            BigDecimal balanceAfter,
            BigDecimal receiverBalanceAfter,
            String description,
            TransactionStatus status,
            String idempotencyKey
    ) {
        this.referenceCode = referenceCode;
        this.transactionType = transactionType;
        this.wallet = wallet;
        this.sender = sender;
        this.receiver = receiver;
        this.group = group;
        this.expense = expense;
        this.settlement = settlement;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.receiverBalanceAfter = receiverBalanceAfter;
        this.description = description;
        this.status = status != null ? status : TransactionStatus.COMPLETED;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public Wallet getWallet() {
        return wallet;
    }

    public User getSender() {
        return sender;
    }

    public User getReceiver() {
        return receiver;
    }

    public ExpenseGroup getGroup() {
        return group;
    }

    public Expense getExpense() {
        return expense;
    }

    public Settlement getSettlement() {
        return settlement;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public BigDecimal getReceiverBalanceAfter() {
        return receiverBalanceAfter;
    }

    public String getDescription() {
        return description;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

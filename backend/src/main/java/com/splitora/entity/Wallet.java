package com.splitora.entity;

import com.splitora.exception.InsufficientBalanceException;
import com.splitora.exception.InvalidFinancialOperationException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Encapsulates a user's digital wallet and enforces domain invariants on every balance change.
 * Balance can never become negative and is always stored at exact 2-decimal INR scale.
 */
@Entity
@Table(name = "wallets")
public class Wallet extends BaseAuditEntity {

    public static final BigDecimal MAX_SINGLE_OPERATION = new BigDecimal("1000000.00");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "currency", nullable = false, length = 10)
    private String currency = "INR";

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    protected Wallet() {
    }

    public Wallet(User user) {
        this.user = user;
        this.balance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.currency = "INR";
    }

    /**
     * Credits a validated positive amount into this wallet.
     */
    public BigDecimal credit(BigDecimal amount) {
        BigDecimal normalized = validateAndNormalizeAmount(amount);
        this.balance = this.balance.add(normalized).setScale(2, RoundingMode.HALF_UP);
        return this.balance;
    }

    /**
     * Debits a validated positive amount from this wallet after checking available balance.
     */
    public BigDecimal debit(BigDecimal amount) {
        BigDecimal normalized = validateAndNormalizeAmount(amount);
        if (this.balance.compareTo(normalized) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient wallet balance. Available: ₹" + this.balance.toPlainString()
                            + ", required: ₹" + normalized.toPlainString());
        }
        this.balance = this.balance.subtract(normalized).setScale(2, RoundingMode.HALF_UP);
        return this.balance;
    }

    public static BigDecimal validateAndNormalizeAmount(BigDecimal amount) {
        if (amount == null) {
            throw new InvalidFinancialOperationException("Amount is required.");
        }
        if (amount.scale() > 2 && amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidFinancialOperationException("Amount cannot have more than 2 decimal places.");
        }
        BigDecimal normalized = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFinancialOperationException("Amount must be greater than zero.");
        }
        if (normalized.compareTo(MAX_SINGLE_OPERATION) > 0) {
            throw new InvalidFinancialOperationException(
                    "Amount exceeds the single operation limit of ₹" + MAX_SINGLE_OPERATION.toPlainString());
        }
        return normalized;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public BigDecimal getBalance() {
        return balance.setScale(2, RoundingMode.HALF_UP);
    }

    public String getCurrency() {
        return currency;
    }

    public Long getVersion() {
        return version;
    }
}

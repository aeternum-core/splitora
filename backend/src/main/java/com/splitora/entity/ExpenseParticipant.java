package com.splitora.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "expense_participants",
        uniqueConstraints = @UniqueConstraint(name = "uq_expense_participant", columnNames = {"expense_id", "user_id"})
)
public class ExpenseParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false)
    private Expense expense;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "share_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shareAmount;

    @Column(name = "share_percentage", precision = 7, scale = 4)
    private BigDecimal sharePercentage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ExpenseParticipant() {
    }

    public ExpenseParticipant(Expense expense, User user, BigDecimal shareAmount, BigDecimal sharePercentage) {
        this.expense = expense;
        this.user = user;
        this.shareAmount = shareAmount;
        this.sharePercentage = sharePercentage;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Expense getExpense() {
        return expense;
    }

    public User getUser() {
        return user;
    }

    public BigDecimal getShareAmount() {
        return shareAmount;
    }

    public BigDecimal getSharePercentage() {
        return sharePercentage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

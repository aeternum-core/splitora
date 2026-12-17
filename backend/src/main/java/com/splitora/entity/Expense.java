package com.splitora.entity;

import com.splitora.entity.enums.ExpenseCategory;
import com.splitora.entity.enums.ExpenseStatus;
import com.splitora.entity.enums.SplitMethod;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "expenses")
public class Expense extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private ExpenseGroup group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paid_by_user_id", nullable = false)
    private User paidByUser;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdByUser;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private ExpenseCategory category = ExpenseCategory.GENERAL;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "split_method", nullable = false, length = 20)
    private SplitMethod splitMethod;

    @Column(name = "expense_date", nullable = false)
    private Instant expenseDate = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ExpenseStatus status = ExpenseStatus.ACTIVE;

    @Column(name = "reversed_by_expense_id")
    private Long reversedByExpenseId;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ExpenseParticipant> participants = new ArrayList<>();

    protected Expense() {
    }

    public Expense(
            ExpenseGroup group,
            User paidByUser,
            User createdByUser,
            String description,
            ExpenseCategory category,
            BigDecimal totalAmount,
            SplitMethod splitMethod,
            Instant expenseDate,
            String idempotencyKey
    ) {
        this.group = group;
        this.paidByUser = paidByUser;
        this.createdByUser = createdByUser;
        this.description = description;
        this.category = category != null ? category : ExpenseCategory.GENERAL;
        this.totalAmount = totalAmount;
        this.splitMethod = splitMethod;
        this.expenseDate = expenseDate != null ? expenseDate : Instant.now();
        this.status = ExpenseStatus.ACTIVE;
        this.idempotencyKey = idempotencyKey;
    }

    public void addParticipant(ExpenseParticipant participant) {
        this.participants.add(participant);
    }

    public void markReversed(Long replacementExpenseId) {
        this.status = ExpenseStatus.REVERSED;
        this.reversedByExpenseId = replacementExpenseId;
    }

    public Long getId() {
        return id;
    }

    public ExpenseGroup getGroup() {
        return group;
    }

    public User getPaidByUser() {
        return paidByUser;
    }

    public User getCreatedByUser() {
        return createdByUser;
    }

    public String getDescription() {
        return description;
    }

    public ExpenseCategory getCategory() {
        return category;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public SplitMethod getSplitMethod() {
        return splitMethod;
    }

    public Instant getExpenseDate() {
        return expenseDate;
    }

    public ExpenseStatus getStatus() {
        return status;
    }

    public Long getReversedByExpenseId() {
        return reversedByExpenseId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public List<ExpenseParticipant> getParticipants() {
        return participants;
    }
}

package com.splitora.entity;

import com.splitora.entity.enums.PaymentMethod;
import com.splitora.entity.enums.SettlementStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "settlements")
public class Settlement extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private ExpenseGroup group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payer_user_id", nullable = false)
    private User payer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_user_id", nullable = false)
    private User receiver;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod = PaymentMethod.WALLET;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SettlementStatus status = SettlementStatus.COMPLETED;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "reference_code", nullable = false, unique = true, length = 64)
    private String referenceCode;

    @Column(name = "idempotency_key", unique = true, length = 100)
    private String idempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @Column(name = "settled_at")
    private Instant settledAt;

    protected Settlement() {
    }

    public Settlement(
            ExpenseGroup group,
            User payer,
            User receiver,
            BigDecimal amount,
            PaymentMethod paymentMethod,
            SettlementStatus status,
            String note,
            String referenceCode,
            String idempotencyKey,
            User createdBy,
            Instant settledAt
    ) {
        this.group = group;
        this.payer = payer;
        this.receiver = receiver;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.status = status;
        this.note = note;
        this.referenceCode = referenceCode;
        this.idempotencyKey = idempotencyKey;
        this.createdBy = createdBy;
        this.settledAt = settledAt;
    }

    public void markCompleted() {
        this.status = SettlementStatus.COMPLETED;
        this.settledAt = Instant.now();
    }

    public void markCancelled() {
        this.status = SettlementStatus.CANCELLED;
    }

    public Long getId() {
        return id;
    }

    public ExpenseGroup getGroup() {
        return group;
    }

    public User getPayer() {
        return payer;
    }

    public User getReceiver() {
        return receiver;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public SettlementStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public Instant getSettledAt() {
        return settledAt;
    }
}

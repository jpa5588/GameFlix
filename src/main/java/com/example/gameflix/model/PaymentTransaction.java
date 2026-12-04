package com.example.gameflix.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Records the outcome of one simulated charge against a subscription. The amount,
 * processing time, method, and unique provider reference capture what happened on the
 * original attempt so retries can return the same result.
 */
@Entity
@Table(
        name = "payment_transactions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_payment_transactions_provider_transaction_id",
                columnNames = "provider_transaction_id"
        )
)
public class PaymentTransaction {

    /**
     * Outcome of one simulated payment. Only APPROVED activates a pending subscription.
     * DECLINED and FAILED are retained as recorded attempts.
     */
    public enum Status {
        APPROVED, DECLINED, FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_transaction_id")
    private Integer paymentTransactionId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false, updatable = false)
    private Subscription subscription;

    // Keep the method used for this attempt if the subscription changes methods.
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_method_id", nullable = false, updatable = false)
    private PaymentMethod paymentMethod;

    /**
     * Snapshot of the amount attempted for this transaction, stored with two decimal
     * places.
     */
    @Column(name = "amount", nullable = false, precision = 10, scale = 2, updatable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30, updatable = false)
    private Status status;

    /**
     * Unique reference used by the payment service to recognize an already processed
     * attempt.
     */
    @JsonIgnore
    @Column(name = "provider_transaction_id", nullable = false, length = 255, updatable = false)
    private String providerTransactionId;

    /**
     * UTC processing time supplied by the payment service. For an approved initial charge,
     * its date starts the membership.
     */
    @Column(
            name = "processed_time",
            nullable = false,
            updatable = false,
            columnDefinition = "TIMESTAMP(6)"
    )
    private LocalDateTime processedTime;

    protected PaymentTransaction() {
    }

    public PaymentTransaction(
            Subscription subscription,
            PaymentMethod paymentMethod,
            BigDecimal amount,
            Status status,
            String providerTransactionId,
            LocalDateTime processedTime) {
        this.subscription = subscription;
        this.paymentMethod = paymentMethod;
        this.amount = amount;
        this.status = status;
        this.providerTransactionId = providerTransactionId;
        this.processedTime = processedTime;
    }

    public Integer getPaymentTransactionId() {
        return paymentTransactionId;
    }

    public Subscription getSubscription() {
        return subscription;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Status getStatus() {
        return status;
    }

    public String getProviderTransactionId() {
        return providerTransactionId;
    }

    public LocalDateTime getProcessedTime() {
        return processedTime;
    }
}
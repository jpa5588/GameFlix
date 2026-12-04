// [AI-Assisted] Paid-period cancellation date calculation from the subscription update.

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
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A membership linking one account, plan, and payment method. It records the agreed billing
 * price and the dates for the customer's paid period independently of later changes to the
 * plan's advertised price.
 */
@Entity
@Table(name = "subscriptions")
public class Subscription {

    /**
     * Checkout intervals stored by name. The period chooses the plan price and determines
     * whether a successful initial charge advances the billing date by one month or one
     * year.
     */
    public enum BillingPeriod {
        MONTHLY, YEARLY
    }

    /**
     * A new membership is PENDING until its initial charge is approved. ACTIVE memberships
     * can be canceled, and CANCELED memberships remain current through the day before their
     * end date.
     */
    public enum Status {
        PENDING, ACTIVE, CANCELED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subscription_id")
    private Integer subscriptionId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private User account;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_plan_id", nullable = false)
    private SubscriptionPlan subscriptionPlan;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_method_id", nullable = false)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "billing_period", nullable = false, length = 10)
    private BillingPeriod billingPeriod;

    /**
     * Price agreed for the selected billing period at checkout. The simulated charge and
     * account view use this stored amount.
     */
    @Column(name = "billing_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal billingPrice;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 30)
    private Status status = Status.PENDING;

    @Column(name = "start_date")
    private LocalDate startDate;

    /**
     * Start of the recorded billing period, used as a fallback when an older record has no
     * next billing date.
     */
    @Column(name = "current_period_start_date")
    private LocalDate currentPeriodStartDate;

    @Column(name = "next_billing_date")
    private LocalDate nextBillingDate;

    /**
     * Exclusive boundary for a canceled membership. The current-membership query stops
     * returning it on this date.
     */
    @Column(name = "end_date")
    private LocalDate endDate;

    /** JPA optimistic-lock version for detecting a conflicting write to the same membership. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected Subscription() {
    }

    public Subscription(User account, SubscriptionPlan subscriptionPlan,
                        PaymentMethod paymentMethod, BillingPeriod billingPeriod,
                        BigDecimal billingPrice) {
        this.account = account;
        this.subscriptionPlan = subscriptionPlan;
        this.paymentMethod = paymentMethod;
        this.billingPeriod = billingPeriod;
        this.billingPrice = billingPrice;
    }

    public Integer getSubscriptionId() {
        return subscriptionId;
    }

    public User getAccount() {
        return account;
    }

    public SubscriptionPlan getSubscriptionPlan() {
        return subscriptionPlan;
    }

    public void setSubscriptionPlan(SubscriptionPlan subscriptionPlan) {
        this.subscriptionPlan = subscriptionPlan;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public BillingPeriod getBillingPeriod() {
        return billingPeriod;
    }

    public void setBillingPeriod(BillingPeriod billingPeriod) {
        this.billingPeriod = billingPeriod;
    }

    public BigDecimal getBillingPrice() {
        return billingPrice;
    }

    public void setBillingPrice(BigDecimal billingPrice) {
        this.billingPrice = billingPrice;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getCurrentPeriodStartDate() {
        return currentPeriodStartDate;
    }

    public void setCurrentPeriodStartDate(LocalDate currentPeriodStartDate) {
        this.currentPeriodStartDate = currentPeriodStartDate;
    }

    public LocalDate getNextBillingDate() {
        return nextBillingDate;
    }

    public void setNextBillingDate(LocalDate nextBillingDate) {
        this.nextBillingDate = nextBillingDate;
    }

    /**
     * Uses the next billing date when available. For older rows it derives the boundary
     * from the period start (or start date) and billing period. An earlier stored end date
     * is preserved. The caller supplies today's UTC date so preview and cancellation use
     * the same rule.
     */
    public LocalDate cancellationEffectiveDate(LocalDate today) {
        LocalDate boundary = nextBillingDate;
        if (boundary == null) {
            LocalDate periodStart = currentPeriodStartDate != null ? currentPeriodStartDate : startDate;
            if (periodStart != null && billingPeriod != null) {
                boundary = billingPeriod == BillingPeriod.YEARLY
                        ? periodStart.plusYears(1) : periodStart.plusMonths(1);
            }
        }
        LocalDate effectiveDate = boundary != null && boundary.isAfter(today) ? boundary : today;
        if (endDate != null && (boundary == null || endDate.isBefore(effectiveDate))) {
            return endDate;
        }
        return effectiveDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}

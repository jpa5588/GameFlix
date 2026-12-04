package com.example.gameflix.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

/**
 * Represents a customer's simulated payment method. It keeps a brand, last four digits,
 * expiration, and internal token. Retiring a method preserves existing subscription and
 * payment references.
 */
@Entity
@Table(
        name = "payment_methods",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_payment_methods_provider_token",
                columnNames = "provider_token"
        )
)
public class PaymentMethod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_method_id")
    private Integer paymentMethodId;

    /**
     * Owning account used in all customer-facing method lookups. The internal association
     * is excluded from JSON.
     */
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private User account;

    /**
     * Unique simulated provider reference written when the record is first persisted.
     * Customer responses only expose the display details.
     */
    @JsonIgnore
    @Column(name = "provider_token", nullable = false, length = 255, updatable = false)
    private String providerToken;

    @Column(name = "card_brand", nullable = false, length = 50)
    private String cardBrand;

    // A string preserves leading zeros in values such as "0042".
    @Column(name = "last_four", nullable = false, length = 4)
    private String lastFour;

    @Column(name = "exp_month", nullable = false)
    private Integer expMonth;

    @Column(name = "exp_year", nullable = false)
    private Integer expYear;

    /**
     * Only ACTIVE methods appear in checkout. Replacement or removal retires the previous
     * record.
     */
    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    public PaymentMethod() {
    }

    /**
     * Generates the internal UUID before insertion. This is a local simulation and makes no
     * request to a payment provider.
     */
    @PrePersist
    private void generateProviderToken() {
        providerToken = UUID.randomUUID().toString();
    }

    public Integer getPaymentMethodId() {
        return paymentMethodId;
    }

    public User getAccount() {
        return account;
    }

    public void setAccount(User account) {
        this.account = account;
    }

    public String getProviderToken() {
        return providerToken;
    }

    public String getCardBrand() {
        return cardBrand;
    }

    public void setCardBrand(String cardBrand) {
        this.cardBrand = cardBrand;
    }

    public String getLastFour() {
        return lastFour;
    }

    public void setLastFour(String lastFour) {
        this.lastFour = lastFour;
    }

    public Integer getExpMonth() {
        return expMonth;
    }

    public void setExpMonth(Integer expMonth) {
        this.expMonth = expMonth;
    }

    public Integer getExpYear() {
        return expYear;
    }

    public void setExpYear(Integer expYear) {
        this.expYear = expYear;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
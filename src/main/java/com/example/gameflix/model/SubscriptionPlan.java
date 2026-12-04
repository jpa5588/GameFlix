package com.example.gameflix.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * An offer in the plan catalog, with independent monthly and yearly prices and a list of
 * included features. The admin service can deactivate an offer while existing memberships
 * keep their plan reference.
 */
@Entity
@Table(
        name = "subscription_plans",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_subscription_plans_name",
                columnNames = "name"
        )
)
public class SubscriptionPlan {

    // Let MySQL generate the primary key for each plan.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subscription_plan_id")
    private Integer subscriptionPlanId;

    // Give each plan a unique name, such as Standard or Premium.
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    // Explain what the plan offers when customers compare their options.
    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    // Use BigDecimal to store prices with two decimal places.
    @Column(name = "monthly_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyPrice;

    @Column(name = "yearly_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal yearlyPrice;

    // Published plans start as active. Inactive plans can be hidden
    // from new sign-ups while existing subscriptions retain their reference.
    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    /**
     * Child records owned by the plan. Cascade and orphan removal persist the replacement
     * feature list when the plan is saved.
     */
    @OneToMany(
            mappedBy = "subscriptionPlan",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<SubscriptionPlanFeature> features = new ArrayList<>();

    public List<SubscriptionPlanFeature> getFeatures() {
        return features;
    }

    /**
     * Copies the input before changing the managed list, so passing the current list is
     * safe. It detaches the old features and sets the parent on every replacement to keep
     * both sides of the association consistent.
     */
    public void setFeatures(List<SubscriptionPlanFeature> features) {

        // Copy the incoming list before clearing the existing collection.
        List<SubscriptionPlanFeature> replacement =
                features == null ? List.of() : List.copyOf(features);

        for (SubscriptionPlanFeature feature : this.features) {
            feature.setSubscriptionPlan(null);
        }

        this.features.clear();

        for (SubscriptionPlanFeature feature : replacement) {
            feature.setSubscriptionPlan(this);
            this.features.add(feature);
        }
    }

    // JPA uses this constructor when loading a plan.
    public SubscriptionPlan() {
    }

    public Integer getSubscriptionPlanId() {
        return subscriptionPlanId;
    }

    public void setSubscriptionPlanId(Integer subscriptionPlanId) {
        this.subscriptionPlanId = subscriptionPlanId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getMonthlyPrice() {
        return monthlyPrice;
    }

    public void setMonthlyPrice(BigDecimal monthlyPrice) {
        this.monthlyPrice = monthlyPrice;
    }

    public BigDecimal getYearlyPrice() {
        return yearlyPrice;
    }

    public void setYearlyPrice(BigDecimal yearlyPrice) {
        this.yearlyPrice = yearlyPrice;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
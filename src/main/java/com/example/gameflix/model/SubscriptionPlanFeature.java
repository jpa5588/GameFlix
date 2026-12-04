package com.example.gameflix.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

/**
 * One named benefit displayed under a subscription plan. Its parent owns the collection and
 * handles insertions and removals when the admin saves a new feature list.
 */
@Entity
@Table(name = "subscription_plan_features")
public class SubscriptionPlanFeature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feature_id")
    private Integer featureId;

    // Store the text customers see when comparing plans.
    @Column(name = "feature_name", nullable = false, length = 200)
    private String featureName;

    /**
     * Required foreign key to the owning plan. JSON serialization skips the back-reference
     * so returning a plan's features does not traverse back into the plan.
     */
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_plan_id", nullable = false)
    private SubscriptionPlan subscriptionPlan;

    public SubscriptionPlanFeature() {
    }

    public Integer getFeatureId() {
        return featureId;
    }

    public void setFeatureId(Integer featureId) {
        this.featureId = featureId;
    }

    public String getFeatureName() {
        return featureName;
    }

    public void setFeatureName(String featureName) {
        this.featureName = featureName;
    }

    public SubscriptionPlan getSubscriptionPlan() {
        return subscriptionPlan;
    }

    public void setSubscriptionPlan(SubscriptionPlan subscriptionPlan) {
        this.subscriptionPlan = subscriptionPlan;
    }
}
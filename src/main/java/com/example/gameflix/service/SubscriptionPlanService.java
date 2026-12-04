package com.example.gameflix.service;

import com.example.gameflix.model.SubscriptionPlan;

import java.util.List;
import java.util.Map;

/**
 * Defines the customer plan catalog and administrative plan operations. Each plan owns its
 * feature list and separate monthly and yearly prices. Deactivation withdraws the offer
 * while preserving its row.
 */
public interface SubscriptionPlanService {

    /** Lists active offers by name, including the benefits shown at checkout. */
    List<SubscriptionPlan> getActivePlans();

    /** Returns a plan only if it is available to customers. */
    SubscriptionPlan getActivePlan(Integer planId);

    /** Lists offers of all statuses for plan management. */
    List<SubscriptionPlan> getAdminPlans();

    /** Loads an active or inactive plan by ID for editing. */
    SubscriptionPlan getAdminPlan(Integer planId);

    /**
     * Validates both billing prices, the proposed name, description, and feature list
     * before creating an active plan.
     */
    SubscriptionPlan createPlan(SubscriptionPlan request);

    /**
     * Applies the submitted plan fields. Supplying a feature list replaces the complete
     * list.
     */
    SubscriptionPlan updatePlan(Integer planId, Map<String, Object> changes);

    /** Marks the plan inactive so new customers can no longer select it. */
    void deactivatePlan(Integer planId);
}
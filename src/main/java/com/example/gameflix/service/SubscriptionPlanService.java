package com.example.gameflix.service;

import com.example.gameflix.model.SubscriptionPlan;

import java.util.List;
import java.util.Map;

public interface SubscriptionPlanService {

    List<SubscriptionPlan> getActivePlans();

    SubscriptionPlan getActivePlan(Integer planId);

    List<SubscriptionPlan> getAdminPlans();

    SubscriptionPlan getAdminPlan(Integer planId);

    SubscriptionPlan createPlan(SubscriptionPlan request);

    SubscriptionPlan updatePlan(Integer planId, Map<String, Object> changes);

    void deactivatePlan(Integer planId);
}
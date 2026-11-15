package com.example.gameflix.repository;

import com.example.gameflix.model.SubscriptionPlan;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionPlanRepository
        extends JpaRepository<SubscriptionPlan, Integer> {

    // The customer service will pass ACTIVE to list plans available for sign-up.
    @EntityGraph(attributePaths = "features")
    List<SubscriptionPlan> findByStatusOrderByNameAsc(String status);

    // Administrators can view active and inactive plans.
    @EntityGraph(attributePaths = "features")
    List<SubscriptionPlan> findAllByOrderByNameAsc();

    // Load one plan with the features shown on its detail page.
    @Override
    @EntityGraph(attributePaths = "features")
    Optional<SubscriptionPlan> findById(Integer subscriptionPlanId);

    // Check for a duplicate name before creating a plan.
    boolean existsByNameIgnoreCase(String name);

    // Check other plans so the current plan can keep its name during an edit.
    boolean existsByNameIgnoreCaseAndSubscriptionPlanIdNot(
            String name,
            Integer subscriptionPlanId
    );
}
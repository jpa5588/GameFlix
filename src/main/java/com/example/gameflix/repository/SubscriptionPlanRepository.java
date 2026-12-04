package com.example.gameflix.repository;

import com.example.gameflix.model.SubscriptionPlan;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Supplies the active plan catalog and the full admin list. Fetching features alongside
 * each plan makes them available when the controller returns the plan. Name checks support
 * create and rename validation.
 */
@Repository
public interface SubscriptionPlanRepository
        extends JpaRepository<SubscriptionPlan, Integer> {

    /**
     * Loads plans of the requested status in name order, including the features shown in
     * the catalog.
     */
    @EntityGraph(attributePaths = "features")
    List<SubscriptionPlan> findByStatusOrderByNameAsc(String status);

    /** Loads active and inactive plans with features for the admin list. */
    @EntityGraph(attributePaths = "features")
    List<SubscriptionPlan> findAllByOrderByNameAsc();

    /**
     * Loads a plan with its feature list. The catalog service applies the active-status
     * check separately.
     */
    @Override
    @EntityGraph(attributePaths = "features")
    Optional<SubscriptionPlan> findById(Integer subscriptionPlanId);

    /** Checks whether another plan already uses a proposed name, ignoring case. */
    boolean existsByNameIgnoreCase(String name);

    /**
     * Checks a proposed rename against other plans while allowing the current row to retain
     * its own name.
     */
    boolean existsByNameIgnoreCaseAndSubscriptionPlanIdNot(
            String name,
            Integer subscriptionPlanId
    );
}
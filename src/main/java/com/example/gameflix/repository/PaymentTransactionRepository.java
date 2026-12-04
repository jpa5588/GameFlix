package com.example.gameflix.repository;

import com.example.gameflix.model.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.Optional;

/**
 * Stores simulated charge results and looks them up by the same provider reference on a
 * retry. The entity graph loads the subscription and plan used to build the checkout
 * response.
 */
@Repository
public interface PaymentTransactionRepository
        extends JpaRepository<PaymentTransaction, Integer> {

    /**
     * Finds the previously recorded outcome for this unique attempt reference, including
     * the membership and plan attached to it.
     */
    @EntityGraph(attributePaths = {"subscription", "subscription.subscriptionPlan"})
    Optional<PaymentTransaction> findByProviderTransactionId(String providerTransactionId);




}
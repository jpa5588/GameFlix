package com.example.gameflix.service;

import com.example.gameflix.model.PaymentTransaction;

import java.util.UUID;

/**
 * Defines the internal simulated charge operation for a subscription. Both entry points
 * identify retries so a repeated attempt can return its previously recorded outcome.
 */
public interface PaymentService {

    /**
     * Builds a stable reference from the subscription and attempt UUID, then processes or
     * retrieves that charge.
     */
    PaymentTransaction chargeSubscription(Integer subscriptionId, UUID attemptId);

    /**
     * Processes a caller-supplied reference for a subscription. Returns the existing
     * transaction on a matching retry and reports a conflict if the reference belongs to a
     * different subscription.
     */
    PaymentTransaction chargeWithReference(Integer subscriptionId, String providerTransactionId);
}
// [AI-Assisted] Quoted-price enrollment, current membership, and cancellation contracts from the
// subscription update.

package com.example.gameflix.service;

import com.example.gameflix.model.PaymentTransaction;
import com.example.gameflix.model.Subscription;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Defines enrollment, lookup, and cancellation for the account identified by a JWT subject.
 * Checkout returns its recorded payment attempt, and a canceled membership can remain
 * current through the unused portion of its paid term.
 */
public interface SubscriptionService {

    /**
     * Activates using the current catalog price. This overload supports clients that send
     * no price quote. A retry with the same attempt ID returns the recorded charge.
     */
    PaymentTransaction activateSubscription(
            String subject, Integer planId, Integer paymentMethodId,
            Subscription.BillingPeriod billingPeriod, UUID attemptId);

    /**
     * Optionally compares the client's quoted price with the plan price before the first
     * charge. If the quote is stale, the client must review the new price.
     */
    PaymentTransaction activateSubscription(
            String subject, Integer planId, Integer paymentMethodId,
            Subscription.BillingPeriod billingPeriod, UUID attemptId, BigDecimal expectedPrice);

    /**
     * Returns an active membership or a canceled membership whose paid end date is still in
     * the future.
     */
    Optional<Subscription> getCurrentSubscription(String subject);

    /**
     * Gets one membership by ID for its owning account, including records outside the
     * current paid period.
     */
    Subscription getSubscription(String subject, Integer subscriptionId);

    /**
     * Stops renewal for an owned active membership while preserving the exclusive paid end
     * date. Repeating cancellation on the same canceled membership is a no-op.
     */
    void cancelSubscription(String subject, Integer subscriptionId);
}

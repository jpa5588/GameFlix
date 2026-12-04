// [AI-Assisted] Current paid-period and owner-scoped cancellation queries from the subscription
// update.

package com.example.gameflix.repository;

import com.example.gameflix.model.Subscription;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Retrieves memberships in the context of their owning account. Current-membership lookups
 * load the plan and method, while write paths acquire row locks during cancellation and
 * charging.
 */
@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Integer> {

    /**
     * Returns the highest-ID membership for this account and status. The service uses it to
     * look for an active membership first.
     */
    @EntityGraph(attributePaths = {"subscriptionPlan", "paymentMethod"})
    Optional<Subscription> findFirstByAccount_AccountIdAndStatusOrderBySubscriptionIdDesc(
            Integer accountId, Subscription.Status status);

    /**
     * Finds the newest matching membership with a paid end date strictly after the supplied
     * day. This keeps a canceled plan visible only during its remaining paid period.
     */
    @EntityGraph(attributePaths = {"subscriptionPlan", "paymentMethod"})
    Optional<Subscription> findFirstByAccount_AccountIdAndStatusAndEndDateAfterOrderBySubscriptionIdDesc(
            Integer accountId, Subscription.Status status, LocalDate today);

    /**
     * Locks a membership only when the supplied account owns it. Cancellation holds this
     * lock through the status and date updates.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Subscription> findForUpdateBySubscriptionIdAndAccount_AccountId(
            Integer subscriptionId, Integer accountId);

    /**
     * Loads one membership for its owner with the plan and payment method needed by the
     * service.
     */
    @EntityGraph(attributePaths = {"subscriptionPlan", "paymentMethod"})
    Optional<Subscription> findBySubscriptionIdAndAccount_AccountId(
            Integer subscriptionId, Integer accountId);

    /**
     * Locks the subscription by ID while the internal payment service checks eligibility
     * and records a charge.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Subscription> findForUpdateBySubscriptionId(Integer subscriptionId);
}

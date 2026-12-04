// [AI-Assisted] Quoted-price enrollment, current paid-period lookup, and cancellation from the
// subscription update.

package com.example.gameflix.service;

import com.example.gameflix.model.PaymentMethod;
import com.example.gameflix.model.PaymentTransaction;
import com.example.gameflix.model.Subscription;
import com.example.gameflix.model.SubscriptionPlan;
import com.example.gameflix.model.User;
import com.example.gameflix.repository.PaymentMethodRepository;
import com.example.gameflix.repository.PaymentTransactionRepository;
import com.example.gameflix.repository.SubscriptionRepository;
import com.example.gameflix.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates membership changes, stored prices, and simulated payment outcomes. Activation
 * and cancellation both lock the account first so simultaneous requests cannot create
 * overlapping current memberships.
 */
@Service
public class SubscriptionServiceImpl implements SubscriptionService {

    private final UserService userService;
    private final UserRepository userRepository;
    private final SubscriptionPlanService subscriptionPlanService;
    private final PaymentMethodRepository paymentMethodRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PaymentService paymentService;

    public SubscriptionServiceImpl(
            UserService userService,
            UserRepository userRepository,
            SubscriptionPlanService subscriptionPlanService,
            PaymentMethodRepository paymentMethodRepository,
            SubscriptionRepository subscriptionRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            PaymentService paymentService) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.subscriptionPlanService = subscriptionPlanService;
        this.paymentMethodRepository = paymentMethodRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.paymentService = paymentService;
    }

    /**
     * Looks up the ID together with the authenticated account. A missing or differently
     * owned membership yields 404.
     */
    @Override
    @Transactional(readOnly = true)
    public Subscription getSubscription(String subject, Integer subscriptionId) {
        Integer accountId = userService.getCurrentUser(subject).getAccountId();
        return subscriptionRepository.findBySubscriptionIdAndAccount_AccountId(subscriptionId, accountId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Subscription is unavailable."));
    }

    /**
     * Uses the authenticated account and today's UTC date to determine what the account
     * page should show.
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<Subscription> getCurrentSubscription(String subject) {
        return currentForAccount(userService.getCurrentUser(subject).getAccountId());
    }

    /**
     * Locks the account, then its membership. For an active membership it stores the paid
     * end date, clears the next billing date, and marks it canceled. Repeating the
     * operation on that row is safe.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelSubscription(String subject, Integer subscriptionId) {
        Integer accountId = lockAccount(subject).getAccountId();
        Subscription subscription = subscriptionRepository
                .findForUpdateBySubscriptionIdAndAccount_AccountId(subscriptionId, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription is unavailable."));
        if (subscription.getStatus() == Subscription.Status.CANCELED) {
            return;
        }
        if (subscription.getStatus() != Subscription.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an active subscription can be canceled.");
        }
        subscription.setEndDate(subscription.cancellationEffectiveDate(LocalDate.now(ZoneOffset.UTC)));
        subscription.setNextBillingDate(null);
        subscription.setStatus(Subscription.Status.CANCELED);
    }

    /**
     * Prefers a current active membership and falls back to the newest canceled one whose
     * end date is after today. The end date itself is available for a new enrollment.
     */
    private Optional<Subscription> currentForAccount(Integer accountId) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return subscriptionRepository.findFirstByAccount_AccountIdAndStatusOrderBySubscriptionIdDesc(
                        accountId, Subscription.Status.ACTIVE)
                .filter(subscription -> subscription.getEndDate() == null
                        || subscription.getEndDate().isAfter(today))
                .or(() -> subscriptionRepository.findFirstByAccount_AccountIdAndStatusAndEndDateAfterOrderBySubscriptionIdDesc(
                        accountId, Subscription.Status.CANCELED, today));
    }

    /**
     * Resolves the token subject and locks the active account row before checking prior
     * attempts or changing a membership.
     */
    private User lockAccount(String subject) {
        Integer accountId = userService.getCurrentUser(subject).getAccountId();
        return userRepository.findForUpdateByAccountIdAndStatus(accountId, "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authentication is required."));
    }

    /**
     * Delegates to the same enrollment transaction with no expected-price condition for
     * older clients.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentTransaction activateSubscription(
            String subject, Integer planId, Integer paymentMethodId,
            Subscription.BillingPeriod billingPeriod, UUID attemptId) {
        return activateSubscription(subject, planId, paymentMethodId, billingPeriod, attemptId, null);
    }

    /**
     * After locking the account, returns any recorded attempt before checking for an
     * existing paid period. Verifies the active plan, owned payment method, and optional
     * price quote. Only an approved charge activates the membership and schedules the next
     * billing date.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentTransaction activateSubscription(
            String subject, Integer planId, Integer paymentMethodId,
            Subscription.BillingPeriod billingPeriod, UUID attemptId, BigDecimal expectedPrice) {
        if (planId == null || planId <= 0 || paymentMethodId == null || paymentMethodId <= 0
                || billingPeriod == null || attemptId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide a plan ID, payment method ID, billing period, and attempt UUID.");
        }

        User account = lockAccount(subject);
        Integer accountId = account.getAccountId();

        // Lock the account before checking for a retry or an active subscription.
        String reference = "sim-activation-" + accountId + "-" + attemptId;
        Optional<PaymentTransaction> previous =
                paymentTransactionRepository.findByProviderTransactionId(reference);
        if (previous.isPresent()) {
            PaymentTransaction recorded = previous.get();
            if (!accountId.equals(recorded.getSubscription().getAccount().getAccountId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Charge reference is already in use.");
            }
            return recorded;
        }

        if (currentForAccount(accountId).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This account already has a subscription for the current period.");
        }

        SubscriptionPlan plan = subscriptionPlanService.getActivePlan(planId);
        PaymentMethod method = paymentMethodRepository
                .findForUpdateByPaymentMethodIdAndAccount_AccountIdAndStatus(
                        paymentMethodId, accountId, "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Payment method is unavailable."));

        BigDecimal price = switch (billingPeriod) {
            case MONTHLY -> plan.getMonthlyPrice();
            case YEARLY -> plan.getYearlyPrice();
        };
        if (expectedPrice != null && price.compareTo(expectedPrice) != 0) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED,
                    "The plan price changed. Reload checkout to review the new price.");
        }

        Subscription subscription = subscriptionRepository.save(
                new Subscription(account, plan, method, billingPeriod, price));
        PaymentTransaction charge = paymentService.chargeWithReference(
                subscription.getSubscriptionId(), reference);

        if (charge.getStatus() == PaymentTransaction.Status.APPROVED) {
            LocalDate startDate = charge.getProcessedTime().toLocalDate();
            subscription.setStartDate(startDate);
            subscription.setCurrentPeriodStartDate(startDate);
            subscription.setNextBillingDate(switch (billingPeriod) {
                case MONTHLY -> startDate.plusMonths(1);
                case YEARLY -> startDate.plusYears(1);
            });
            subscription.setStatus(Subscription.Status.ACTIVE);
        }

        // Return declines and failures so their transaction rows can commit.
        return charge;
    }
}

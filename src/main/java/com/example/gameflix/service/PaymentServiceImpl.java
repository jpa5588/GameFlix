package com.example.gameflix.service;

import com.example.gameflix.model.PaymentMethod;
import com.example.gameflix.model.PaymentTransaction;
import com.example.gameflix.model.Subscription;
import com.example.gameflix.repository.PaymentTransactionRepository;
import com.example.gameflix.repository.SubscriptionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Records repeatable simulated charges without contacting an external provider. The
 * membership row is locked while the service checks prior attempts, verifies billing
 * eligibility, and writes the result.
 */
@Service
public class PaymentServiceImpl implements PaymentService {

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;

    public PaymentServiceImpl(
            SubscriptionRepository subscriptionRepository,
            PaymentTransactionRepository paymentTransactionRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
    }

    /**
     * Validates the subscription and attempt ID, then derives the reference used for
     * retries of this charge.
     */
    @Override
    @Transactional
    public PaymentTransaction chargeSubscription(Integer subscriptionId, UUID attemptId) {
        if (subscriptionId == null || subscriptionId <= 0 || attemptId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A valid subscription ID and charge attempt ID are required.");
        }
        return chargeWithReference(subscriptionId, "sim-" + subscriptionId + "-" + attemptId);
    }

    /**
     * Returns a previously recorded result before evaluating a new charge. For a new
     * attempt it verifies the membership, method ownership, and stored price, then persists
     * the approved, declined, or failed outcome.
     */
    @Override
    @Transactional
    public PaymentTransaction chargeWithReference(Integer subscriptionId, String providerTransactionId) {
        if (subscriptionId == null || subscriptionId <= 0
                || providerTransactionId == null || providerTransactionId.isBlank()
                || providerTransactionId.length() > 255) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "A valid subscription ID and charge reference are required.");
        }

        Subscription subscription = subscriptionRepository
                .findForUpdateBySubscriptionId(subscriptionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Subscription is unavailable."));

        Optional<PaymentTransaction> recorded =
                paymentTransactionRepository.findByProviderTransactionId(providerTransactionId);
        if (recorded.isPresent()) {
            PaymentTransaction charge = recorded.get();
            if (!subscriptionId.equals(charge.getSubscription().getSubscriptionId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Charge reference is already in use.");
            }
            return charge;
        }

        LocalDateTime processedTime = LocalDateTime.now(ZoneOffset.UTC);
        LocalDate endDate = subscription.getEndDate();
        if (subscription.getStatus() == Subscription.Status.CANCELED
                || (endDate != null && !processedTime.toLocalDate().isBefore(endDate))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This subscription has ended.");
        }

        PaymentMethod paymentMethod = subscription.getPaymentMethod();
        if (!subscription.getAccount().getAccountId().equals(paymentMethod.getAccount().getAccountId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "The payment method must belong to the subscription account.");
        }

        BigDecimal amount = subscription.getBillingPrice();
        if (amount.signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "The subscription must have a positive billing price.");
        }

        PaymentTransaction.Status outcome = simulateOutcome(paymentMethod, YearMonth.from(processedTime));
        return paymentTransactionRepository.save(new PaymentTransaction(
                subscription, paymentMethod, amount, outcome, providerTransactionId, processedTime));
    }

    /**
     * Checks whether the method is active and valid for the charge month. The simulator
     * then uses designated last-four values to exercise decline and failure handling
     * consistently.
     */
    private PaymentTransaction.Status simulateOutcome(PaymentMethod paymentMethod, YearMonth chargeMonth) {
        String lastFour = paymentMethod.getLastFour();
        int month = paymentMethod.getExpMonth();
        int year = paymentMethod.getExpYear();

        if (!"ACTIVE".equals(paymentMethod.getStatus())
                || !lastFour.matches("[0-9]{4}")
                || month < 1 || month > 12
                || year < 1000 || year > 9999
                || YearMonth.of(year, month).isBefore(chargeMonth)) {
            return PaymentTransaction.Status.DECLINED;
        }

        // Use fixed last-four values to make the simulated results repeatable.
        return switch (lastFour) {
            case "0002" -> PaymentTransaction.Status.DECLINED;
            case "0003" -> PaymentTransaction.Status.FAILED;
            default -> PaymentTransaction.Status.APPROVED;
        };
    }
}
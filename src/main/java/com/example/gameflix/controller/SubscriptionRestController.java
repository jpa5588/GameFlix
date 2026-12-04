// [AI-Assisted] Checkout price confirmation, current-membership lookup, and cancellation from the
// subscription update.

package com.example.gameflix.controller;

import com.example.gameflix.model.PaymentTransaction;
import com.example.gameflix.model.Subscription;
import com.example.gameflix.model.SubscriptionPlan;
import com.example.gameflix.service.SubscriptionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Handles customer enrollment, membership lookup, and cancellation. It takes the account
 * identity from the authenticated JWT and translates simulated charge outcomes into
 * distinct HTTP responses.
 */
@RestController
@RequestMapping("/api/subscriptions")
public class SubscriptionRestController {

    private static final Set<String> ACTIVATION_FIELDS =
            Set.of("planId", "paymentMethodId", "billingPeriod", "attemptId");
    private static final Set<String> QUOTED_ACTIVATION_FIELDS =
            Set.of("planId", "paymentMethodId", "billingPeriod", "attemptId", "expectedPrice");
    private static final Pattern UUID_PATTERN =
            Pattern.compile("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private final SubscriptionService subscriptionService;

    public SubscriptionRestController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    /**
     * Validates the plan, method, period, and attempt UUID. Clients can also send their
     * quoted price. An approved charge returns 201, a decline returns 422, and a simulated
     * processing failure returns 503.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> activateSubscription(
            @AuthenticationPrincipal Jwt jwt, @RequestBody Map<String, Object> request) {
        if (request == null || !(request.keySet().equals(ACTIVATION_FIELDS)
                || request.keySet().equals(QUOTED_ACTIVATION_FIELDS))) {
            throw badRequest("Send planId, paymentMethodId, billingPeriod, and attemptId. expectedPrice is optional.");
        }

        PaymentTransaction charge = subscriptionService.activateSubscription(
                jwt.getSubject(),
                readId(request, "planId"),
                readId(request, "paymentMethodId"),
                readBillingPeriod(request.get("billingPeriod")),
                readAttemptId(request.get("attemptId")),
                request.containsKey("expectedPrice") ? readExpectedPrice(request.get("expectedPrice")) : null);

        Subscription subscription = charge.getSubscription();
        Map<String, Object> response = subscriptionResponse(subscription);
        response.put("paymentTransactionId", charge.getPaymentTransactionId());
        response.put("paymentStatus", charge.getStatus());
        response.put("attemptedAmount", charge.getAmount());

        return switch (charge.getStatus()) {
            case APPROVED -> {
                URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                        .path("/{subscriptionId}")
                        .buildAndExpand(subscription.getSubscriptionId())
                        .toUri();
                yield ResponseEntity.created(location).body(response);
            }
            case DECLINED -> {
                response.put("message", "The simulated payment was declined.");
                yield ResponseEntity.status(422).body(response);
            }
            case FAILED -> {
                response.put("message", "The simulated payment service is unavailable.");
                yield ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
            }
        };
    }

    /**
     * Cancels renewal for a subscription belonging to the current account and returns HTTP
     * 204. The service preserves the end of the paid period.
     */
    @PostMapping("/{subscriptionId}/cancel")
    public ResponseEntity<Void> cancelSubscription(@AuthenticationPrincipal Jwt jwt,
            @PathVariable("subscriptionId") Integer subscriptionId) {
        subscriptionService.cancelSubscription(jwt.getSubject(), subscriptionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Returns the customer's active or still-paid canceled membership, or HTTP 204 when no
     * current membership exists.
     */
    @GetMapping("/current")
    public ResponseEntity<Map<String, Object>> currentSubscription(@AuthenticationPrincipal Jwt jwt) {
        return subscriptionService.getCurrentSubscription(jwt.getSubject())
                .map(subscription -> ResponseEntity.ok(subscriptionResponse(subscription)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /**
     * Returns one of the current customer's subscriptions by ID, including its plan and
     * billing dates.
     */
    @GetMapping("/{subscriptionId}")
    public Map<String, Object> getSubscription(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("subscriptionId") Integer subscriptionId) {
        Subscription subscription = subscriptionService.getSubscription(jwt.getSubject(), subscriptionId);
        return subscriptionResponse(subscription);
    }

    /**
     * Projects the stored price, plan name, billing dates, and status into the account-page
     * response. Active memberships also include a cancellation-date preview calculated for
     * today in UTC.
     */
    private Map<String, Object> subscriptionResponse(Subscription subscription) {
        SubscriptionPlan plan = subscription.getSubscriptionPlan();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("subscriptionId", subscription.getSubscriptionId());
        response.put("planId", plan.getSubscriptionPlanId());
        response.put("planName", plan.getName());
        response.put("billingPeriod", subscription.getBillingPeriod());
        response.put("billingPrice", subscription.getBillingPrice());
        response.put("status", subscription.getStatus());
        response.put("startDate", subscription.getStartDate());
        response.put("nextBillingDate", subscription.getNextBillingDate());
        response.put("endDate", subscription.getEndDate());
        if (subscription.getStatus() == Subscription.Status.ACTIVE) {
            response.put("cancelEffectiveDate", subscription.cancellationEffectiveDate(LocalDate.now(ZoneOffset.UTC)));
        }
        return response;
    }

    /** Accepts a positive JSON integer for a plan or payment method ID. */
    private Integer readId(Map<String, Object> request, String field) {
        if (!(request.get(field) instanceof Integer id) || id <= 0) {
            throw badRequest(field + " must be a positive integer.");
        }
        return id;
    }

    /** Accepts the two billing-period names used by checkout, MONTHLY and YEARLY. */
    private Subscription.BillingPeriod readBillingPeriod(Object value) {
        if ("MONTHLY".equals(value)) {
            return Subscription.BillingPeriod.MONTHLY;
        }
        if ("YEARLY".equals(value)) {
            return Subscription.BillingPeriod.YEARLY;
        }
        throw badRequest("billingPeriod must be MONTHLY or YEARLY.");
    }

    /**
     * Converts a finite, positive JSON number into the customer's quoted price for
     * comparison at checkout.
     */
    private BigDecimal readExpectedPrice(Object value) {
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
            throw badRequest("expectedPrice must be a positive number.");
        }
        BigDecimal price = new BigDecimal(number.toString());
        if (price.signum() <= 0) throw badRequest("expectedPrice must be a positive number.");
        return price;
    }

    /**
     * Requires the hyphenated UUID format used to identify repeated attempts at the same
     * checkout.
     */
    private UUID readAttemptId(Object value) {
        if (!(value instanceof String text) || !UUID_PATTERN.matcher(text).matches()) {
            throw badRequest("attemptId must be a valid UUID.");
        }
        return UUID.fromString(text);
    }

    /** Creates the HTTP 400 exception shared by the request-field validators. */
    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * Returns the service's status, headers, and a message suitable for the checkout or
     * account page.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleSubscriptionError(ResponseStatusException exception) {
        String message = exception.getReason();
        return ResponseEntity.status(exception.getStatusCode())
                .headers(exception.getHeaders())
                .body(Map.of("message", message == null ? "Subscription request failed." : message));
    }
}

package com.example.gameflix.controller;

import com.example.gameflix.model.PaymentMethod;
import com.example.gameflix.service.PaymentMethodService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import java.util.List;
import java.util.Map;

/**
 * Exposes the signed-in customer's simulated payment methods. Every operation passes the
 * token subject to the service. Responses include display details while keeping the
 * internal provider token private.
 */
@RestController
@RequestMapping("/api/payment-methods")
public class PaymentMethodRestController {

    private final PaymentMethodService paymentMethodService;

    public PaymentMethodRestController(PaymentMethodService paymentMethodService) {
        this.paymentMethodService = paymentMethodService;
    }

    /** Lists the customer's active methods as display-safe summaries, newest ID first. */
    @GetMapping
    public List<Map<String, Object>> getPaymentMethods(@AuthenticationPrincipal Jwt jwt) {
        return paymentMethodService.getPaymentMethods(jwt.getSubject()).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Looks up one active method for the current account and returns the same summary used
     * in the list.
     */
    @GetMapping("/{paymentMethodId}")
    public Map<String, Object> getPaymentMethod(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("paymentMethodId") Integer paymentMethodId) {
        return toResponse(paymentMethodService.getPaymentMethod(jwt.getSubject(), paymentMethodId));
    }

    /**
     * Creates a simulated method from display details and returns HTTP 201 with a link to
     * the new record.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> addPaymentMethod(
            @AuthenticationPrincipal Jwt jwt, @RequestBody Map<String, Object> details) {
        PaymentMethod saved = paymentMethodService.addPaymentMethod(jwt.getSubject(), details);
        return createdResponse(saved);
    }

    /**
     * Creates a replacement and retires the previous method in one service transaction. The
     * response identifies the new record.
     */
    @PostMapping(value = "/{paymentMethodId}/replacements", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> replacePaymentMethod(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("paymentMethodId") Integer paymentMethodId,
            @RequestBody Map<String, Object> details) {
        PaymentMethod saved = paymentMethodService.replacePaymentMethod(
                jwt.getSubject(), paymentMethodId, details);
        return createdResponse(saved);
    }

    /**
     * Retires the specified active method owned by the signed-in customer and returns HTTP
     * 204.
     */
    @DeleteMapping("/{paymentMethodId}")
    public ResponseEntity<Void> removePaymentMethod(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable("paymentMethodId") Integer paymentMethodId) {
        paymentMethodService.removePaymentMethod(jwt.getSubject(), paymentMethodId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Builds the method's resource URL from the application context and includes the
     * display summary in the response.
     */
    private ResponseEntity<Map<String, Object>> createdResponse(PaymentMethod method) {
        // A replacement uses the new method's ID in the Location header.
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/payment-methods/{id}")
                .buildAndExpand(method.getPaymentMethodId())
                .toUri();

        return ResponseEntity.created(location).body(toResponse(method));
    }

    /**
     * Exposes only the method ID, brand, last four digits, and expiration. The internal
     * token and owning account stay on the server.
     */
    private Map<String, Object> toResponse(PaymentMethod method) {
        // Return only the fields the customer needs to view and manage this method.
        return Map.of(
                "paymentMethodId", method.getPaymentMethodId(),
                "cardBrand", method.getCardBrand(),
                "lastFour", method.getLastFour(),
                "expMonth", method.getExpMonth(),
                "expYear", method.getExpYear());
    }

    /**
     * Preserves the service's HTTP status and headers and sends a message the checkout page
     * can display.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handlePaymentMethodError(
            ResponseStatusException exception) {
        String message = exception.getReason();
        return ResponseEntity.status(exception.getStatusCode())
                .headers(exception.getHeaders())
                .body(Map.of("message", message == null ? "Payment method request failed." : message));
    }
}
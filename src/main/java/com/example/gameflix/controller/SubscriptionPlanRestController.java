package com.example.gameflix.controller;

import com.example.gameflix.model.SubscriptionPlan;
import com.example.gameflix.service.SubscriptionPlanService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
 * Publishes customer-facing plan reads and administrative plan management. The service
 * distinguishes active offers from the full admin list. PATCH uses a dedicated Jackson
 * reader to preserve decimal prices.
 */
@RestController
@RequestMapping("/api")
public class SubscriptionPlanRestController {

    private final SubscriptionPlanService planService;
    private final ObjectReader patchReader;

    public SubscriptionPlanRestController(
            SubscriptionPlanService planService, ObjectMapper objectMapper) {
        this.planService = planService;
        this.patchReader = objectMapper.readerFor(new TypeReference<Map<String, Object>>() {})
                .with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    /** Lists the active offers a customer can see, with their features. */
    @GetMapping("/plans")
    public List<SubscriptionPlan> getActivePlans() {
        return planService.getActivePlans();
    }

    /**
     * Resolves an offer for display or checkout and reports 404 when the plan is inactive
     * or absent.
     */
    @GetMapping("/plans/{planId}")
    public SubscriptionPlan getActivePlan(@PathVariable("planId") Integer planId) {
        return planService.getActivePlan(planId);
    }

    /** Includes inactive plans so administrators can review or reactivate them. */
    @GetMapping("/admin/plans")
    public List<SubscriptionPlan> getAdminPlans() {
        return planService.getAdminPlans();
    }

    /** Loads a plan by ID for the admin editor regardless of status. */
    @GetMapping("/admin/plans/{planId}")
    public SubscriptionPlan getAdminPlan(@PathVariable("planId") Integer planId) {
        return planService.getAdminPlan(planId);
    }

    /**
     * Saves the validated plan and its features and returns HTTP 201 with the new resource
     * URL.
     */
    @PostMapping(value = "/plans", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SubscriptionPlan> createPlan(@RequestBody SubscriptionPlan request) {
        SubscriptionPlan plan = planService.createPlan(request);

        // Tell the client where it can retrieve the new plan.
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{planId}")
                .buildAndExpand(plan.getSubscriptionPlanId())
                .toUri();

        return ResponseEntity.created(location).body(plan);
    }

    /**
     * Reads a single JSON object, preserving decimal values and rejecting trailing content.
     * The service validates only the supported changes before saving.
     */
    @PatchMapping(value = "/plans/{planId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SubscriptionPlan updatePlan(
            @PathVariable("planId") Integer planId, @RequestBody String body) {
        Map<String, Object> changes;
        try {
            changes = patchReader.readValue(body);
        } catch (JsonProcessingException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Send a JSON object with the plan fields to update.",
                    exception);
        }

        return planService.updatePlan(planId, changes);
    }

    /**
     * Removes an offer from the customer catalog by changing its status. Existing records
     * that reference the plan keep their link.
     */
    @DeleteMapping("/plans/{planId}")
    public ResponseEntity<Void> deactivatePlan(@PathVariable("planId") Integer planId) {
        planService.deactivatePlan(planId);
        return ResponseEntity.noContent().build();
    }

    /** Passes the service's status and message to clients in a JSON error response. */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handlePlanError(ResponseStatusException exception) {
        String message = exception.getReason();
        return ResponseEntity.status(exception.getStatusCode())
                .headers(exception.getHeaders())
                .body(Map.of("message", message == null ? "Plan request failed." : message));
    }
}
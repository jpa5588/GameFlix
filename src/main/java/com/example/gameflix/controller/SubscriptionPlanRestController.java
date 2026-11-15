package com.example.gameflix.controller;

import com.example.gameflix.model.SubscriptionPlan;
import com.example.gameflix.service.SubscriptionPlanService;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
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

    @GetMapping("/plans")
    public List<SubscriptionPlan> getActivePlans() {
        return planService.getActivePlans();
    }

    @GetMapping("/plans/{planId}")
    public SubscriptionPlan getActivePlan(@PathVariable("planId") Integer planId) {
        return planService.getActivePlan(planId);
    }

    @GetMapping("/admin/plans")
    public List<SubscriptionPlan> getAdminPlans() {
        return planService.getAdminPlans();
    }

    @GetMapping("/admin/plans/{planId}")
    public SubscriptionPlan getAdminPlan(@PathVariable("planId") Integer planId) {
        return planService.getAdminPlan(planId);
    }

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

    @PatchMapping(value = "/plans/{planId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SubscriptionPlan updatePlan(
            @PathVariable("planId") Integer planId, @RequestBody String body) {
        Map<String, Object> changes;
        try {
            changes = patchReader.readValue(body);
        } catch (JacksonException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Send a JSON object with the plan fields to update.",
                    exception);
        }

        return planService.updatePlan(planId, changes);
    }

    @DeleteMapping("/plans/{planId}")
    public ResponseEntity<Void> deactivatePlan(@PathVariable("planId") Integer planId) {
        planService.deactivatePlan(planId);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handlePlanError(ResponseStatusException exception) {
        String message = exception.getReason();
        return ResponseEntity.status(exception.getStatusCode())
                .headers(exception.getHeaders())
                .body(Map.of("message", message == null ? "Plan request failed." : message));
    }
}
package com.example.gameflix.service;

import com.example.gameflix.model.SubscriptionPlan;
import com.example.gameflix.model.SubscriptionPlanFeature;
import com.example.gameflix.repository.SubscriptionPlanRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Validates catalog offers and applies administrative edits transactionally. Prices must
 * fit the stored decimal precision, names must be unique, and a plan's feature list is
 * saved with the parent.
 */
@Service
@Transactional(readOnly = true)
public class SubscriptionPlanServiceImpl implements SubscriptionPlanService {

    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";
    private static final int PLAN_NAME_LENGTH = 100;
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final SubscriptionPlanRepository planRepository;

    public SubscriptionPlanServiceImpl(SubscriptionPlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    /** Uses an active-status query that fetches features in the same plan lookup. */
    @Override
    public List<SubscriptionPlan> getActivePlans() {
        return planRepository.findByStatusOrderByNameAsc(ACTIVE);
    }

    /**
     * Requires an existing active row and reports the same 404 for missing or inactive
     * offers.
     */
    @Override
    public SubscriptionPlan getActivePlan(Integer planId) {
        return planRepository.findById(planId)
                .filter(plan -> ACTIVE.equals(plan.getStatus()))
                .orElseThrow(() -> planNotFound(planId));
    }

    /** Retrieves the complete plan list in name order, including inactive entries. */
    @Override
    public List<SubscriptionPlan> getAdminPlans() {
        return planRepository.findAllByOrderByNameAsc();
    }

    /** Retrieves a plan for maintenance without applying the customer visibility filter. */
    @Override
    public SubscriptionPlan getAdminPlan(Integer planId) {
        return planRepository.findById(planId)
                .orElseThrow(() -> planNotFound(planId));
    }

    /**
     * Copies validated values into a new active plan and constructs fresh feature rows
     * before checking name uniqueness and saving.
     */
    @Override
    @Transactional
    public SubscriptionPlan createPlan(SubscriptionPlan request) {
        if (request == null) {
            throw badRequest("A subscription plan is required.");
        }

        // Build a fresh plan so the database assigns the plan and feature IDs.
        SubscriptionPlan plan = new SubscriptionPlan();
        plan.setName(shortText(request.getName(), "name", PLAN_NAME_LENGTH));
        plan.setDescription(description(request.getDescription()));
        plan.setMonthlyPrice(price(request.getMonthlyPrice(), "monthlyPrice"));
        plan.setYearlyPrice(price(request.getYearlyPrice(), "yearlyPrice"));
        plan.setStatus(ACTIVE);

        List<SubscriptionPlanFeature> features = new ArrayList<>();
        for (SubscriptionPlanFeature feature : request.getFeatures()) {
            if (feature == null) {
                throw badRequest("Each feature must include a featureName.");
            }
            features.add(newFeature(feature.getFeatureName()));
        }
        plan.setFeatures(features);

        if (planRepository.existsByNameIgnoreCase(plan.getName())) {
            throw duplicateName();
        }

        return savePlan(plan);
    }

    /**
     * Validates the requested keys and replaces features only when explicitly supplied. If
     * the resulting plan is active, all required offer data is checked again before saving.
     */
    @Override
    @Transactional
    public SubscriptionPlan updatePlan(Integer planId, Map<String, Object> changes) {
        if (changes == null || changes.isEmpty()) {
            throw badRequest("Provide at least one field to update.");
        }

        SubscriptionPlan plan = getAdminPlan(planId);

        String newName = null;
        if (changes.containsKey("name")) {
            newName = shortText(changes.get("name"), "name", PLAN_NAME_LENGTH);
            if (planRepository.existsByNameIgnoreCaseAndSubscriptionPlanIdNot(newName, planId)) {
                throw duplicateName();
            }
        }

        // Apply the fields in the PATCH body in one transaction.
        for (Map.Entry<String, Object> change : changes.entrySet()) {
            Object value = change.getValue();

            switch (change.getKey()) {
                case "name" -> plan.setName(newName);
                case "description" -> plan.setDescription(description(value));
                case "monthlyPrice" -> plan.setMonthlyPrice(price(value, "monthlyPrice"));
                case "yearlyPrice" -> plan.setYearlyPrice(price(value, "yearlyPrice"));
                case "status" -> plan.setStatus(status(value));
                case "features" -> plan.setFeatures(readFeatures(value));
                default -> throw badRequest("Unknown plan field: " + change.getKey());
            }
        }

        // Check the full plan before saving it as ACTIVE, including after reactivation.
        if (ACTIVE.equals(plan.getStatus())) {
            shortText(plan.getName(), "name", PLAN_NAME_LENGTH);
            description(plan.getDescription());
            price(plan.getMonthlyPrice(), "monthlyPrice");
            price(plan.getYearlyPrice(), "yearlyPrice");
        }

        return savePlan(plan);
    }

    /**
     * Sets the managed entity to INACTIVE inside a write transaction. Existing memberships
     * still reference the plan.
     */
    @Override
    @Transactional
    public void deactivatePlan(Integer planId) {
        // The transaction saves the status change and keeps the plan row available
        // to subscriptions that reference it.
        getAdminPlan(planId).setStatus(INACTIVE);
    }

    /**
     * Requires an array of objects with featureName values, validating each name before
     * replacing the plan's list.
     */
    private List<SubscriptionPlanFeature> readFeatures(Object value) {
        if (!(value instanceof List<?> items)) {
            throw badRequest("features must be an array.");
        }

        List<SubscriptionPlanFeature> features = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> fields)) {
                throw badRequest("Each feature must be an object with a featureName.");
            }
            features.add(newFeature(fields.get("featureName")));
        }
        return features;
    }

    /** Creates a new feature row with a nonblank name of at most 200 Unicode code points. */
    private SubscriptionPlanFeature newFeature(Object name) {
        SubscriptionPlanFeature feature = new SubscriptionPlanFeature();
        feature.setFeatureName(shortText(name, "featureName", 200));
        return feature;
    }

    /** Requires a nonblank string and strips its surrounding whitespace. */
    private String requiredText(Object value, String field) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw badRequest(field + " must be nonblank text.");
        }
        return text.strip();
    }

    /**
     * Applies the field limit in Unicode code points after trimming, including names with
     * supplementary characters.
     */
    private String shortText(Object value, String field, int maxLength) {
        String text = requiredText(value, field);
        if (text.codePointCount(0, text.length()) > maxLength) {
            throw badRequest(field + " must be at most " + maxLength + " characters.");
        }
        return text;
    }

    /** Checks the description's UTF-8 byte length against the database TEXT column's limit. */
    private String description(Object value) {
        String text = requiredText(value, "description");
        if (text.getBytes(StandardCharsets.UTF_8).length > 65_535) {
            throw badRequest("description exceeds the database TEXT limit.");
        }
        return text;
    }

    /**
     * Converts the supplied number to a positive price within the column's range. Scaling
     * to two decimal places must be exact so data entry never silently rounds a price.
     */
    private BigDecimal price(Object value, String field) {
        if (!(value instanceof Number number)) {
            throw badRequest(field + " must be a number.");
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(number.toString());
        } catch (NumberFormatException exception) {
            throw badRequest(field + " must be a valid decimal amount.");
        }

        if (amount.compareTo(MIN_PRICE) < 0 || amount.compareTo(MAX_PRICE) > 0) {
            throw badRequest(field + " must be between 0.01 and 99999999.99.");
        }

        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw badRequest(field + " must be an exact number of cents.");
        }
    }

    /** Normalizes case and accepts only the two supported offer states. */
    private String status(Object value) {
        String status = requiredText(value, "status").toUpperCase(Locale.ROOT);
        if (!ACTIVE.equals(status) && !INACTIVE.equals(status)) {
            throw badRequest("status must be ACTIVE or INACTIVE.");
        }
        return status;
    }

    /**
     * Flushes inside the service so a racing insert or rename can be identified by the
     * plan-name constraint. Other integrity failures propagate.
     */
    private SubscriptionPlan savePlan(SubscriptionPlan plan) {
        try {
            // Flush here so the database can report a duplicate from a concurrent save.
            return planRepository.saveAndFlush(plan);
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && violation.getConstraintName() != null) {
                    String key = violation.getConstraintName().replace("`", "");
                    String indexName = key.substring(key.lastIndexOf('.') + 1);

                    if ("uk_subscription_plans_name".equalsIgnoreCase(indexName)) {
                        throw duplicateName();
                    }
                }
            }
            throw exception;
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException planNotFound(Integer planId) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Subscription plan " + planId + " is unavailable.");
    }

    private ResponseStatusException duplicateName() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "A subscription plan with this name already exists.");
    }
}
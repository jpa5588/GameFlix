package com.example.gameflix;

import com.example.gameflix.model.Subscription;
import com.example.gameflix.model.SubscriptionPlan;
import com.example.gameflix.model.User;
import com.example.gameflix.repository.SubscriptionRepository;
import com.example.gameflix.service.PaymentService;
import com.example.gameflix.service.SubscriptionPlanService;
import com.example.gameflix.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional(isolation = Isolation.READ_COMMITTED)
class CustomerSubscriptionTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserService users;
    @Autowired private SubscriptionPlanService plans;
    @Autowired private SubscriptionRepository subscriptions;
    @Autowired private PaymentService payments;
    private int customerId;
    private SubscriptionPlan plan;

    @BeforeEach
    void setUp() {
        customerId = newCustomer();
        plan = new SubscriptionPlan();
        plan.setName("Enrollment-" + UUID.randomUUID());
        plan.setDescription("Test subscription plan.");
        plan.setMonthlyPrice(new BigDecimal("9.99"));
        plan.setYearlyPrice(new BigDecimal("99.99"));
        plan = plans.createPlan(plan);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MONTHLY", "YEARLY"})
    void activatesAtTheSelectedPriceAndReturnsTheSameChargeOnRetry(String period) throws Exception {
        boolean yearly = period.equals("YEARLY");
        double price = yearly ? 99.99 : 9.99;
        Map<String, Object> request = activation(savedMethod(customerId, "4242"), period);
        request.put("expectedPrice", price);
        String response = subscribe(request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentStatus").value("APPROVED"))
                .andReturn().getResponse().getContentAsString();
        JsonNode receipt = json.readTree(response);
        int id = receipt.get("subscriptionId").intValue();
        subscribe(request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.subscriptionId").value(id))
                .andExpect(jsonPath("$.paymentTransactionId").value(receipt.get("paymentTransactionId").intValue()));
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.planName").value(plan.getName()))
                .andExpect(jsonPath("$.status").value("ACTIVE")).andExpect(jsonPath("$.billingPrice").value(price))
                .andExpect(jsonPath("$.billingPeriod").value(period))
                .andExpect(jsonPath("$.startDate").isNotEmpty());
        request.put("attemptId", UUID.randomUUID().toString());
        subscribe(request).andExpect(status().isConflict());
        int other = newCustomer();
        mvc.perform(get("/api/subscriptions/current").param("accountId", String.valueOf(customerId)).with(customer(other)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/subscriptions/{id}", id).with(customer(other))).andExpect(status().isNotFound());
    }

    @Test
    void changedPriceRequiresNewConfirmationAndTheOriginalApiRemainsUsable() throws Exception {
        Map<String, Object> request = activation(savedMethod(customerId, "4242"), "MONTHLY");
        request.put("expectedPrice", 8.99);
        subscribe(request).andExpect(status().isPreconditionFailed());
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId))).andExpect(status().isNoContent());
        request.remove("expectedPrice");
        subscribe(request).andExpect(status().isCreated()).andExpect(jsonPath("$.billingPrice").value(9.99));
    }

    @Test
    void rejectsAnotherCustomersMethodAndLeavesFailedPaymentsInactive() throws Exception {
        subscribe(activation(savedMethod(newCustomer(), "4242"), "MONTHLY")).andExpect(status().isNotFound());
        String declined = subscribe(activation(savedMethod(customerId, "0002"), "MONTHLY"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.paymentStatus").value("DECLINED"))
                .andReturn().getResponse().getContentAsString();
        cancel(customerId, json.readTree(declined).get("subscriptionId").asInt()).andExpect(status().isConflict());
        subscribe(activation(savedMethod(customerId, "0003"), "YEARLY")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.paymentStatus").value("FAILED"));
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId))).andExpect(status().isNoContent());
    }

    @Test
    void limitsSubscriptionActionsToSignedInCustomers() throws Exception {
        RequestPostProcessor admin = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        for (var request : java.util.List.of(get("/api/subscriptions/current"), post("/api/subscriptions"),
                post("/api/subscriptions/1/cancel"))) {
            mvc.perform(request).andExpect(status().isUnauthorized());
            mvc.perform(request.with(admin)).andExpect(status().isForbidden());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"MONTHLY", "YEARLY"})
    void cancellationStopsNewChargesAndPreservesThePaidPeriod(String period) throws Exception {
        int method = savedMethod(customerId, "4242");
        Map<String, Object> request = activation(method, period);
        JsonNode receipt = json.readTree(subscribe(request).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        int id = receipt.get("subscriptionId").intValue();
        String expectedEnd = receipt.get("nextBillingDate").asText();
        assertEquals(expectedEnd, receipt.get("cancelEffectiveDate").asText());

        cancel(newCustomer(), id).andExpect(status().isNotFound());
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId)))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        cancel(customerId, id).andExpect(status().isNoContent());
        cancel(customerId, id).andExpect(status().isNoContent());
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.endDate").value(expectedEnd)).andExpect(jsonPath("$.nextBillingDate").isEmpty());
        subscribe(request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentTransactionId").value(receipt.get("paymentTransactionId").intValue()));
        subscribe(activation(method, period)).andExpect(status().isConflict());
        ResponseStatusException rejected = assertThrows(ResponseStatusException.class,
                () -> payments.chargeSubscription(id, UUID.randomUUID()));
        assertEquals(409, rejected.getStatusCode().value());
    }

    @Test
    void canSubscribeOnTheEndDateAndRetryingAnOldCancellationLeavesTheNewPlanActive() throws Exception {
        int method = savedMethod(customerId, "4242");
        JsonNode first = json.readTree(subscribe(activation(method, "MONTHLY")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        int originalId = first.get("subscriptionId").intValue();
        Subscription original = subscriptions.findById(originalId).orElseThrow();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        original.setNextBillingDate(today);
        subscriptions.saveAndFlush(original);
        cancel(customerId, originalId).andExpect(status().isNoContent());
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId))).andExpect(status().isNoContent());
        mvc.perform(get("/api/subscriptions/{id}", originalId).with(customer(customerId)))
                .andExpect(jsonPath("$.endDate").value(today.toString()));

        JsonNode next = json.readTree(subscribe(activation(method, "YEARLY")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        cancel(customerId, originalId).andExpect(status().isNoContent());
        mvc.perform(get("/api/subscriptions/current").with(customer(customerId)))
                .andExpect(jsonPath("$.subscriptionId").value(next.get("subscriptionId").intValue()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    private ResultActions cancel(int owner, int id) throws Exception {
        return mvc.perform(post("/api/subscriptions/{id}/cancel", id).with(customer(owner)));
    }

    private Map<String, Object> activation(int paymentMethodId, String period) {
        return new HashMap<>(Map.of("planId", plan.getSubscriptionPlanId(), "paymentMethodId", paymentMethodId,
                "billingPeriod", period, "attemptId", UUID.randomUUID().toString()));
    }

    private ResultActions subscribe(Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/subscriptions").with(customer(customerId))
                .contentType(APPLICATION_JSON).content(json.writeValueAsBytes(body)));
    }

    private int savedMethod(int owner, String lastFour) throws Exception {
        Map<String, Object> method = Map.of("cardBrand", "Visa", "lastFour", lastFour, "expMonth", 12,
                "expYear", LocalDate.now(ZoneOffset.UTC).getYear() + 2);
        String response = mvc.perform(post("/api/payment-methods").with(customer(owner))
                        .contentType(APPLICATION_JSON).content(json.writeValueAsBytes(method)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("paymentMethodId").intValue();
    }

    private int newCustomer() {
        User user = new User();
        user.setEmail("subscription-" + UUID.randomUUID() + "@example.test");
        user.setDisplayName("Enrollment test");
        user.setPassword(UUID.randomUUID().toString());
        return users.register(user).getAccountId();
    }

    private RequestPostProcessor customer(int id) {
        return jwt().jwt(token -> token.subject(Integer.toString(id))).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}

package com.example.gameflix.service;

import com.example.gameflix.model.PaymentMethod;

import java.util.List;
import java.util.Map;

/**
 * Manages simulated payment methods owned by the account identified by the JWT subject.
 * Replacement and removal retire the old method while preserving references from previous
 * transactions.
 */
public interface PaymentMethodService {

    /** Lists the signed-in account's active methods with the newest ID first. */
    List<PaymentMethod> getPaymentMethods(String subject);

    /** Loads an active method only when the subject's account owns it. */
    PaymentMethod getPaymentMethod(String subject, Integer paymentMethodId);

    /** Validates masked card details and creates an active method for this account. */
    PaymentMethod addPaymentMethod(String subject, Map<String, Object> details);

    /**
     * Creates a new method and retires the previous one atomically. The new method has its
     * own ID and provider token.
     */
    PaymentMethod replacePaymentMethod(
            String subject, Integer paymentMethodId, Map<String, Object> details);

    /** Marks the owned active method INACTIVE, keeping its row for historical references. */
    void removePaymentMethod(String subject, Integer paymentMethodId);
}
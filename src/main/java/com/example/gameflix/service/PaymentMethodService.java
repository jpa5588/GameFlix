package com.example.gameflix.service;

import com.example.gameflix.model.PaymentMethod;

import java.util.List;
import java.util.Map;

public interface PaymentMethodService {

    List<PaymentMethod> getPaymentMethods(String subject);

    PaymentMethod getPaymentMethod(String subject, Integer paymentMethodId);

    PaymentMethod addPaymentMethod(String subject, Map<String, Object> details);

    PaymentMethod replacePaymentMethod(
            String subject, Integer paymentMethodId, Map<String, Object> details);

    void removePaymentMethod(String subject, Integer paymentMethodId);
}
package com.example.gameflix.repository;

import com.example.gameflix.model.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Integer> {

    // List the customer's saved methods in descending ID order.
    List<PaymentMethod> findAllByAccount_AccountIdAndStatusOrderByPaymentMethodIdDesc(
            Integer accountId, String status);

    // Find one method by ID while checking its owner and status.
    Optional<PaymentMethod> findByPaymentMethodIdAndAccount_AccountIdAndStatus(
            Integer paymentMethodId, Integer accountId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PaymentMethod> findForUpdateByPaymentMethodIdAndAccount_AccountIdAndStatus(
            Integer paymentMethodId, Integer accountId, String status);
}
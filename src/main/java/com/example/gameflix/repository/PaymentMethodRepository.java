package com.example.gameflix.repository;

import com.example.gameflix.model.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

/**
 * Scopes customer-facing payment-method reads to both the owning account and status. A
 * locking form of the lookup serializes changes to a method with operations that need it to
 * stay active.
 */
@Repository
public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Integer> {

    /** Lists a customer's methods of the requested status, newest generated ID first. */
    List<PaymentMethod> findAllByAccount_AccountIdAndStatusOrderByPaymentMethodIdDesc(
            Integer accountId, String status);

    /** Returns the method only when its ID, owner, and status all match. */
    Optional<PaymentMethod> findByPaymentMethodIdAndAccount_AccountIdAndStatus(
            Integer paymentMethodId, Integer accountId, String status);

    /**
     * Holds a write lock on the matching method during checkout, replacement, or removal
     * inside the caller's transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PaymentMethod> findForUpdateByPaymentMethodIdAndAccount_AccountIdAndStatus(
            Integer paymentMethodId, Integer accountId, String status);
}
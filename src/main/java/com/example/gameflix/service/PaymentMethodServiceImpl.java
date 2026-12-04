package com.example.gameflix.service;

import com.example.gameflix.model.PaymentMethod;
import com.example.gameflix.model.User;
import com.example.gameflix.repository.PaymentMethodRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resolves the JWT subject to an active account before accessing the method repository.
 * Writes run within a transaction and use row locks when retiring or replacing an existing
 * method.
 */
@Service
@Transactional(readOnly = true)
public class PaymentMethodServiceImpl implements PaymentMethodService {

    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";
    private static final Set<String> PAYMENT_FIELDS =
            Set.of("cardBrand", "lastFour", "expMonth", "expYear");

    private final PaymentMethodRepository paymentMethodRepository;
    private final UserService userService;

    public PaymentMethodServiceImpl(
            PaymentMethodRepository paymentMethodRepository, UserService userService) {
        this.paymentMethodRepository = paymentMethodRepository;
        this.userService = userService;
    }

    /** Limits the list to active records owned by the resolved account. */
    @Override
    public List<PaymentMethod> getPaymentMethods(String subject) {
        User account = userService.getCurrentUser(subject);
        return paymentMethodRepository
                .findAllByAccount_AccountIdAndStatusOrderByPaymentMethodIdDesc(
                        account.getAccountId(), ACTIVE);
    }

    /**
     * Checks owner, ID, and active status in one lookup. An unavailable or differently
     * owned method gives the same 404.
     */
    @Override
    public PaymentMethod getPaymentMethod(String subject, Integer paymentMethodId) {
        User account = userService.getCurrentUser(subject);
        return paymentMethodRepository
                .findByPaymentMethodIdAndAccount_AccountIdAndStatus(
                        paymentMethodId, account.getAccountId(), ACTIVE)
                .orElseThrow(this::paymentMethodNotFound);
    }

    /**
     * Builds a new method exclusively from the validated display fields and the
     * authenticated owner.
     */
    @Override
    @Transactional
    public PaymentMethod addPaymentMethod(String subject, Map<String, Object> details) {
        User account = userService.getCurrentUser(subject);
        return paymentMethodRepository.save(newPaymentMethod(account, details));
    }

    /**
     * Locks the old method, saves the new one, and retires the old row in the same
     * transaction.
     */
    @Override
    @Transactional
    public PaymentMethod replacePaymentMethod(
            String subject, Integer paymentMethodId, Map<String, Object> details) {
        User account = userService.getCurrentUser(subject);
        PaymentMethod existing = findForUpdate(paymentMethodId, account.getAccountId());

        // Validate the replacement before changing the old method.
        PaymentMethod replacement = newPaymentMethod(account, details);
        PaymentMethod saved = paymentMethodRepository.save(replacement);
        existing.setStatus(INACTIVE);
        return saved;
    }

    /** Locks the owned row and records its inactive status through JPA's managed entity. */
    @Override
    @Transactional
    public void removePaymentMethod(String subject, Integer paymentMethodId) {
        User account = userService.getCurrentUser(subject);
        PaymentMethod method = findForUpdate(paymentMethodId, account.getAccountId());

        // Keep the row available for payment transaction history.
        method.setStatus(INACTIVE);
    }

    /**
     * Fetches an active method for the specified owner under a write lock, or reports it as
     * unavailable.
     */
    private PaymentMethod findForUpdate(Integer paymentMethodId, Integer accountId) {
        return paymentMethodRepository
                .findForUpdateByPaymentMethodIdAndAccount_AccountIdAndStatus(
                        paymentMethodId, accountId, ACTIVE)
                .orElseThrow(this::paymentMethodNotFound);
    }

    /**
     * Accepts exactly the brand, four display digits, expiration month, and expiration
     * year. Validates the month in UTC, then attaches the method to its server-resolved
     * owner.
     */
    private PaymentMethod newPaymentMethod(User account, Map<String, Object> details) {
        if (details == null || !details.keySet().equals(PAYMENT_FIELDS)) {
            throw badRequest("Send cardBrand, lastFour, expMonth, and expYear only.");
        }

        if (!(details.get("cardBrand") instanceof String cardBrand) || cardBrand.isBlank()) {
            throw badRequest("cardBrand is required.");
        }
        cardBrand = cardBrand.strip();
        if (cardBrand.codePointCount(0, cardBrand.length()) > 50) {
            throw badRequest("cardBrand must be 50 characters or fewer.");
        }

        if (!(details.get("lastFour") instanceof String lastFour)
                || !lastFour.matches("[0-9]{4}")) {
            throw badRequest("lastFour must be a string of exactly four digits.");
        }

        if (!(details.get("expMonth") instanceof Integer expMonth)
                || expMonth < 1 || expMonth > 12) {
            throw badRequest("expMonth must be a whole number from 1 to 12.");
        }

        if (!(details.get("expYear") instanceof Integer expYear)
                || expYear < 1000 || expYear > 9999) {
            throw badRequest("expYear must be a four-digit year.");
        }

        // A method is valid through the end of its expiration month in UTC.
        YearMonth expiration = YearMonth.of(expYear, expMonth);
        if (expiration.isBefore(YearMonth.now(ZoneOffset.UTC))) {
            throw badRequest("The payment method has expired.");
        }

        PaymentMethod method = new PaymentMethod();
        method.setAccount(account);
        method.setCardBrand(cardBrand);
        method.setLastFour(lastFour);
        method.setExpMonth(expMonth);
        method.setExpYear(expYear);
        method.setStatus(ACTIVE);
        return method;
    }

    private ResponseStatusException paymentMethodNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment method is unavailable.");
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
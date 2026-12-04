package com.example.gameflix.repository;

import com.example.gameflix.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

/**
 * Loads accounts during authentication and supplies the account-level lock used by
 * subscription checkout and cancellation. UserService normalizes the email before invoking
 * the email queries.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Integer> {

    /** Retrieves the account for a normalized email during credential verification. */
    Optional<User> findByEmail(String email);

    /**
     * Checks for a registered email before creating an account and when diagnosing an
     * insert conflict.
     */
    boolean existsByEmail(String email);

    /**
     * Locks the active account row inside the caller's transaction so concurrent membership
     * changes for that account run in order.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findForUpdateByAccountIdAndStatus(Integer accountId, String status);
}

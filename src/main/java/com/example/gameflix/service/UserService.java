// [AI-Assisted] Current-user lookup contract, documented in the README AI Usage and Change Log.

package com.example.gameflix.service;

import com.example.gameflix.model.User;

/**
 * Provides registration, credential verification, and resolution of the account behind a
 * verified token. Token signing is the separate responsibility of JwtService.
 */
public interface UserService {
    /**
     * Creates an active CUSTOMER account from validated registration data, normalizing the
     * email and persisting the password hash.
     */
    User register(User request);

    /**
     * Verifies the supplied credentials and active status, returning the account that can
     * receive a token.
     */
    User login(User request);

    /**
     * Interprets the JWT subject as an account ID and requires the account to still exist
     * and be active.
     */
    User getCurrentUser(String subject);

}

// [AI-Assisted] Token-issuance contract, documented in the README AI Usage and Change Log.

package com.example.gameflix.service;

import com.example.gameflix.model.User;

/**
 * Defines token issuance for a successfully authenticated GameFlix account.
 * AuthRestController calls this service after UserService has verified the credentials.
 */
public interface JwtService {

    /**
     * Issues a signed bearer token for a persisted user with an assigned role. The account
     * ID becomes the JWT subject.
     */
    String generateToken(User user);
}

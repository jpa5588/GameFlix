// [AI-Assisted] JWT login response and JSON error handling, documented in the README AI Usage and
// Change Log.

package com.example.gameflix.controller;

import com.example.gameflix.model.User;
import com.example.gameflix.service.JwtService;
import com.example.gameflix.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Provides GameFlix registration and sign-in. UserService validates account information and
 * credentials. JwtService issues the access token after a successful login.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    // Use the service to carry out the registration work.
    @Autowired
    private UserService userService;

    // Use the JWT service to create a token after verifying the login.
    @Autowired
    private JwtService jwtService;

    /**
     * Accepts account details, delegates validation and persistence, and returns the new
     * account with HTTP 201. The User model prevents password fields from appearing in the
     * JSON response.
     */
    @RequestMapping(value = "/register", method = RequestMethod.POST)
    public ResponseEntity<User> register(@RequestBody User request) {

        // RequestBody puts the incoming JSON into a User object.
        // The service validates the information and saves the account.
        User user = userService.register(request);

        // Return the saved account with HTTP 201 Created.
        // User's JSON annotations keep both password fields out of the response.
        return new ResponseEntity<User>(user, HttpStatus.CREATED);
    }

    /**
     * Verifies the credentials before returning the signed token under the
     * {@code accessToken} key used by the browser.
     */
    @RequestMapping(value = "/login", method = RequestMethod.POST)
    public ResponseEntity<Map<String, String>> login(@RequestBody User request) {

        // Send the login information to the service for verification.
        User user = userService.login(request);

        // Create the JWT after the service verifies the user.
        String token = jwtService.generateToken(user);

        // Put the token  into the response.
        Map<String, String> response = Map.of("accessToken", token);

        // Return the response with HTTP 200
        return new ResponseEntity<Map<String, String>>(
                response, HttpStatus.OK);
    }

    /**
     * Preserves the service's HTTP status and exposes its reason in the JSON message read
     * by the sign-in and registration forms.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleRequestError(
            ResponseStatusException exception) {

        // Get the message explaining what went wrong with the request.
        String message = exception.getReason();

        // If there isn't a message, use this one instead.
        if (message == null) {
            message = "Unable to process the request.";
        }

        return ResponseEntity
                // Return the status from the exception, like 400 or 409.
                .status(exception.getStatusCode())
                // Send the message back as JSON, using "message" as the key.
                .body(Map.of("message", message));
    }
}

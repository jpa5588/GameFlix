package com.example.gameflix.controller;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Exposes the GET /api/admin/check endpoint as a simple way for API clients to confirm
 * administrator access. Spring Security authorizes the request before MVC invokes the
 * handler.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminRestController {

    /**
     * Returns a confirmation message for an authorized request. The handler does not need
     * to look up or change any application records.
     */
    @RequestMapping(value = "/check", method = RequestMethod.GET)
    public ResponseEntity<Map<String, String>> check() {

        // Return confirmation that the request passed the permission check.
        return new ResponseEntity<>(
                Map.of("message", "Administrator access confirmed."),
                HttpStatus.OK
        );
    }
}

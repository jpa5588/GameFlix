package com.example.gameflix.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Maps the site's root URL to the GameFlix sign-in template. GameFlixPagesController
 * handles subsequent navigation to the catalog, account, plans, and checkout.
 */
@Controller
public class PageController {

    /**
     * Renders {@code templates/index.html} for GET /. Authentication is submitted
     * separately to the login API.
     */
    @GetMapping("/")
    public String home() {
        return "index";
    }
}
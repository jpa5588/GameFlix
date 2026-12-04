// [AI-Assisted] MVC page mappings from the multi-page UI and subscription updates.

package com.example.gameflix.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Maps registration, catalog, account, checkout, and plan-management navigation to
 * Thymeleaf templates. Detail and edit routes expose an ID for the browser to use in its
 * subsequent API request.
 */
@Controller
public class GameFlixPagesController {

    /** Displays the registration form. Form submission is handled by the authentication API. */
    @GetMapping("/register")
    public String register() {
        return "gameflix/register";
    }

    /**
     * Displays the catalog page used after sign-in. The browser populates the cards and
     * filters from the games and genres APIs.
     */
    @GetMapping("/games")
    public String games() {
        return "gameflix/games";
    }

    /**
     * Passes the numeric game ID to the details template so its script can load the
     * selected title.
     */
    @GetMapping("/games/{gameId:[0-9]+}")
    public String game(@PathVariable("gameId") long gameId, Model model) {
        model.addAttribute("gameId", gameId);
        return "gameflix/game";
    }

    /**
     * Displays the account page. Its script requests the signed-in user's profile and, for
     * customers, current membership.
     */
    @GetMapping("/account")
    public String account() {
        return "gameflix/account";
    }

    /** Displays the plan catalog where customers can compare available plans. */
    @GetMapping("/plans")
    public String plans() {
        return "gameflix/plans";
    }

    /**
     * Carries the selected plan ID into the checkout page. Confirmation is a separate
     * authenticated API request.
     */
    @GetMapping("/plans/{planId:[0-9]+}/subscribe")
    public String subscribe(@PathVariable("planId") long planId, Model model) {
        model.addAttribute("planId", planId);
        return "gameflix/subscribe";
    }

    /** Displays the admin plan-management page. Its data is fetched through the admin API. */
    @GetMapping("/admin/plans")
    public String managePlans() {
        return "gameflix/admin-plans";
    }

    /** Selects create mode for the shared plan editor. */
    @GetMapping("/admin/plans/new")
    public String newPlan(Model model) {
        model.addAttribute("editing", false);
        return "gameflix/plan-form";
    }

    /** Selects edit mode and supplies the ID needed to load and update the existing plan. */
    @GetMapping("/admin/plans/{planId:[0-9]+}/edit")
    public String editPlan(@PathVariable("planId") long planId, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("planId", planId);
        return "gameflix/plan-form";
    }
}

// [AI-Assisted] Admin game pages and protected Thymeleaf controls from the game management update.

package com.example.gameflix.controller;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Serves the admin game list and editor as Thymeleaf pages. The first response is a shell.
 * The browser then requests the management controls as HTML from an admin-protected API
 * route.
 */
@Controller
public class AdminGamePageController {

    /**
     * Opens the management shell in list mode. The browser fetches the controls and the
     * list, including inactive games.
     */
    @GetMapping("/admin/games")
    public String manageGames(Model model) {
        return page(model, "list", "Manage games");
    }

    /** Opens an empty editor in create mode. Saving the form later calls the game API. */
    @GetMapping("/admin/games/new")
    public String addGame(Model model) {
        return page(model, "new", "Add a game");
    }

    /**
     * Places the numeric game ID in the shell so the browser can load the admin view of
     * that record.
     */
    @GetMapping("/admin/games/{gameId:[0-9]+}/edit")
    public String editGame(@PathVariable("gameId") long gameId, Model model) {
        model.addAttribute("gameId", gameId);
        return page(model, "edit", "Edit game");
    }

    /** Renders just the list controls for the authenticated admin request. */
    @GetMapping(value = "/api/admin/game-management/views/list", produces = MediaType.TEXT_HTML_VALUE)
    public String listControls() {
        return "gameflix/game-management-controls :: list";
    }

    /**
     * Renders one editor fragment for both new and existing games. The route restricts the
     * view argument to those two modes.
     */
    @GetMapping(value = "/api/admin/game-management/views/{view:new|edit}", produces = MediaType.TEXT_HTML_VALUE)
    public String editorControls(@PathVariable("view") String view, Model model) {
        model.addAttribute("editing", view.equals("edit"));
        return "gameflix/game-management-controls :: editor";
    }

    /** Supplies the view mode and heading expected by the shared management template. */
    private String page(Model model, String view, String title) {
        model.addAttribute("gameView", view);
        model.addAttribute("pageTitle", title);
        return "gameflix/manage-games";
    }
}

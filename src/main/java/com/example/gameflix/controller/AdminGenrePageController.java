// [AI-Assisted] Admin genre pages and protected Thymeleaf controls from the genre management update.

package com.example.gameflix.controller;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Serves the genre management shell and its admin-only Thymeleaf fragments. The browser
 * uses the selected view and genre ID to choose between listing, creating, and editing.
 */
@Controller
public class AdminGenrePageController {

    /** Opens the genre management page in list mode. */
    @GetMapping("/admin/genres")
    public String list(Model model) {
        return page(model, "list", "Manage genres");
    }

    /** Opens the genre editor without a selected record so the browser can create a genre. */
    @GetMapping("/admin/genres/new")
    public String create(Model model) {
        return page(model, "new", "Add a genre");
    }

    /**
     * Exposes the ID in the model so the browser can populate the editor with the selected
     * genre.
     */
    @GetMapping("/admin/genres/{genreId:[0-9]+}/edit")
    public String edit(@PathVariable("genreId") long genreId, Model model) {
        model.addAttribute("genreId", genreId);
        return page(model, "edit", "Edit genre");
    }

    /**
     * Returns the list fragment after the API security chain checks the caller's admin
     * role.
     */
    @GetMapping(value = "/api/admin/genre-management/views/list", produces = MediaType.TEXT_HTML_VALUE)
    public String listControls() {
        return "gameflix/genre-controls :: list";
    }

    /** Selects the editor's create or edit state for the protected HTML fragment. */
    @GetMapping(value = "/api/admin/genre-management/views/{view:new|edit}", produces = MediaType.TEXT_HTML_VALUE)
    public String editorControls(@PathVariable("view") String view, Model model) {
        model.addAttribute("editing", view.equals("edit"));
        return "gameflix/genre-controls :: editor";
    }

    /** Sets the genre view and page title consumed by the shared template. */
    private String page(Model model, String view, String title) {
        model.addAttribute("genreView", view);
        model.addAttribute("pageTitle", title);
        return "gameflix/manage-genres";
    }
}

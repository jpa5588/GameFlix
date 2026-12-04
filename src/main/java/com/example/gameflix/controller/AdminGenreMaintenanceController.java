// [AI-Assisted] Admin genre rename and delete endpoints from the genre management update.

package com.example.gameflix.controller;

import com.example.gameflix.service.GenreMaintenanceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Handles administrator requests to rename or permanently delete a genre. Listing and
 * creating genres are handled by GenreRestController. The maintenance service enforces
 * uniqueness and protects genres already assigned to games.
 */
@RestController
@RequestMapping("/api/admin/genres")
public class AdminGenreMaintenanceController {
    private final GenreMaintenanceService service;

    public AdminGenreMaintenanceController(GenreMaintenanceService service) {
        this.service = service;
    }

    /**
     * Body of the PATCH request. The service trims and validates the proposed genre name
     * before updating the existing row.
     */
    public record RenameRequest(String genreName) {}

    /**
     * Passes the supplied name to the transactional rename operation and returns HTTP 204
     * on success.
     */
    @PatchMapping(value = "/{genreId:[0-9]+}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rename(@PathVariable("genreId") long genreId, @RequestBody RenameRequest request) {
        service.rename(genreId, request.genreName());
    }

    /**
     * Returns HTTP 204 after removal. The service reports a conflict if a game or another
     * record still references the genre.
     */
    @DeleteMapping("/{genreId:[0-9]+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("genreId") long genreId) {
        service.delete(genreId);
    }

    /**
     * Converts service exceptions into a problem response while retaining the original HTTP
     * status and reason.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail genreError(ResponseStatusException ex) {
        return ProblemDetail.forStatusAndDetail(ex.getStatusCode(), ex.getReason());
    }
}

package com.example.gameflix.service;

import com.example.gameflix.model.Genre;

import java.util.List;

/**
 * Defines the read and creation operations shared by the catalog picker and admin create
 * form. Administrator rename and deletion are handled by GenreMaintenanceService.
 */
public interface GenreService {

    /** Lists every available genre in name order. */
    List<Genre> getAllGenres();

    /** Validates a positive genre ID and returns the matching category. */
    Genre getGenreById(Integer genreId);

    /**
     * Creates a trimmed, nonblank category with a unique name and returns its generated ID
     * as part of the saved entity.
     */
    Genre createGenre(Genre request);
}
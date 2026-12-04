// [AI-Assisted] Transactional admin genre rename and deletion from the genre management update.

package com.example.gameflix.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Performs administrative rename and deletion with JDBC against the same genre and
 * game-genre tables that JPA maps. Each operation locks the genre inside a transaction
 * before changing it.
 */
@Service
public class GenreMaintenanceService {
    private final JdbcTemplate jdbc;

    public GenreMaintenanceService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Trims and validates the proposed name, then locks the current row. Repeating its
     * exact name is a no-op. A conflicting unique name returns HTTP 409.
     */
    @Transactional
    public void rename(long genreId, String requestedName) {
        String name = requestedName == null ? "" : requestedName.strip();
        if (name.isBlank() || name.codePointCount(0, name.length()) > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a genre name between 1 and 100 characters.");
        }
        if (name.equals(lockGenre(genreId))) return;
        try {
            jdbc.update("UPDATE genres SET genre_name = ? WHERE genre_id = ?", name, genreId);
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A genre with that name already exists.", ex);
        }
    }

    /**
     * Checks for game links while holding the genre lock. Linked genres stay in place,
     * including those linked to inactive games. Foreign-key conflicts are also reported as
     * 409.
     */
    @Transactional
    public void delete(long genreId) {
        // Lock the parent before checking its links. A concurrent FK insert must wait.
        lockGenre(genreId);
        var links = jdbc.queryForList(
                "SELECT genre_id FROM game_genres WHERE genre_id = ? LIMIT 1 FOR UPDATE", Long.class, genreId);
        if (!links.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This genre is assigned to a game and cannot be deleted.");
        }
        try {
            jdbc.update("DELETE FROM genres WHERE genre_id = ?", genreId);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another record still uses this genre.", ex);
        }
    }

    /**
     * Locks the row with SELECT FOR UPDATE and returns its current name. A missing ID is
     * reported as 404.
     */
    private String lockGenre(long genreId) {
        try {
            return jdbc.queryForObject("SELECT genre_name FROM genres WHERE genre_id = ? FOR UPDATE",
                    String.class, genreId);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This genre no longer exists.", ex);
        }
    }
}

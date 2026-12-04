package com.example.gameflix.service;

import com.example.gameflix.model.Game;

import java.util.List;
import java.util.Map;

/**
 * Defines the catalog queries used by customers and the wider set of reads and writes used
 * by administrators. Catalog lookups hide inactive games, while admin lookups can retrieve
 * them for editing.
 */
public interface GameService {

    /**
     * Returns active titles matching the supplied filters, ordered by title then ID. Title
     * is a case-insensitive substring. Platform and rating are case-insensitive exact
     * matches. A missing filter places no restriction on that field.
     */
    List<Game> searchGames(
            String search,
            Integer genreId,
            String platform,
            String rating
    );

    /**
     * Returns one active title by ID. An inactive or missing title is reported as
     * unavailable in the customer catalog.
     */
    Game getGameById(Integer gameId);

    /** Returns titles across all statuses in a stable order for the management list. */
    List<Game> getAllGamesForAdmin();

    /** Retrieves a game by ID for editing across both active and inactive records. */
    Game getGameByIdForAdmin(Integer gameId);

    /**
     * Validates the catalog fields and at least one existing genre, then saves a new active
     * title.
     */
    Game createGame(Game request);

    /**
     * Updates only supplied fields. When genres are supplied, their complete set replaces
     * the previous associations.
     */
    Game updateGame(Integer gameId, Map<String, Object> changes);

    /**
     * Marks the game INACTIVE so it disappears from normal catalog queries while remaining
     * available for management.
     */
    Game deactivateGame(Integer gameId);
}
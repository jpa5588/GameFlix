package com.example.gameflix.controller;

import com.example.gameflix.model.Game;
import com.example.gameflix.service.GameService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Publishes the game catalog and management API. Catalog reads expose active games, while
 * admin reads include inactive records. Writes delegate validation and genre membership
 * changes to GameService.
 */
@RestController
@RequestMapping("/api")
public class GameRestController {

    @Autowired
    private GameService gameService;

    /**
     * Passes the optional title, genre ID, platform, and rating filters to the service.
     * Returns an array, including an empty array when there are no matches.
     */
    @RequestMapping(value = "/games", method = RequestMethod.GET)
    public ResponseEntity<List<Game>> searchGames(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "genreId", required = false) Integer genreId,
            @RequestParam(name = "platform", required = false) String platform,
            @RequestParam(name = "rating", required = false) String rating) {

        return ResponseEntity.ok(
                gameService.searchGames(search, genreId, platform, rating)
        );
    }

    /**
     * Returns a single active game with its genres. Unknown and inactive games both produce
     * a catalog-level 404.
     */
    @RequestMapping(value = "/games/{gameId}", method = RequestMethod.GET)
    public ResponseEntity<Game> getGameById(
            @PathVariable("gameId") Integer gameId) {

        return ResponseEntity.ok(gameService.getGameById(gameId));
    }

    /** Lists records from every status so administrators can manage deactivated titles. */
    @RequestMapping(value = "/admin/games", method = RequestMethod.GET)
    public ResponseEntity<List<Game>> getAllGamesForAdmin() {

        return ResponseEntity.ok(gameService.getAllGamesForAdmin());
    }

    /** Loads a record for editing even when it has been removed from the active catalog. */
    @RequestMapping(value = "/admin/games/{gameId}", method = RequestMethod.GET)
    public ResponseEntity<Game> getGameByIdForAdmin(
            @PathVariable("gameId") Integer gameId) {

        return ResponseEntity.ok(gameService.getGameByIdForAdmin(gameId));
    }

    /**
     * Returns the saved game and a Location header containing its new catalog URL. The
     * service resolves the submitted genre IDs to existing records.
     */
    @RequestMapping(value = "/games", method = RequestMethod.POST)
    public ResponseEntity<Game> createGame(@RequestBody Game request) {

        Game game = gameService.createGame(request);
        URI location = URI.create("/api/games/" + game.getGameId());

        return ResponseEntity.created(location).body(game);
    }

    /**
     * Passes only the fields in the PATCH body to the service. Supplying genres replaces
     * the game's complete set of associations.
     */
    @RequestMapping(value = "/games/{gameId}", method = RequestMethod.PATCH)
    public ResponseEntity<Game> updateGame(
            @PathVariable("gameId") Integer gameId,
            @RequestBody Map<String, Object> changes) {

        return ResponseEntity.ok(gameService.updateGame(gameId, changes));
    }

    /**
     * Implements DELETE by marking the record INACTIVE. The API returns 204 and the game
     * remains available to the admin editor.
     */
    @RequestMapping(value = "/games/{gameId}", method = RequestMethod.DELETE)
    public ResponseEntity<Void> deactivateGame(
            @PathVariable("gameId") Integer gameId) {

        gameService.deactivateGame(gameId);

        // Return 204 after the status change succeeds.
        return ResponseEntity.noContent().build();
    }

    /**
     * Returns validation and lookup failures using the JSON message format consumed by the
     * catalog and admin pages.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleRequestError(
            ResponseStatusException exception) {

        String message = exception.getReason();

        if (message == null) {
            message = "Unable to process the game request.";
        }

        return ResponseEntity
                .status(exception.getStatusCode())
                .body(Map.of("message", message));
    }
}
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

// Handle API requests for the game catalog.
@RestController
@RequestMapping("/api")
public class GameRestController {

    @Autowired
    private GameService gameService;

    // Return active games that match the filters supplied by the caller.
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

    // Return the details of one active game.
    @RequestMapping(value = "/games/{gameId}", method = RequestMethod.GET)
    public ResponseEntity<Game> getGameById(
            @PathVariable("gameId") Integer gameId) {

        return ResponseEntity.ok(gameService.getGameById(gameId));
    }

    // Include inactive games in the administrator's list.
    @RequestMapping(value = "/admin/games", method = RequestMethod.GET)
    public ResponseEntity<List<Game>> getAllGamesForAdmin() {

        return ResponseEntity.ok(gameService.getAllGamesForAdmin());
    }

    // Let an administrator open a game even after it was deactivated.
    @RequestMapping(value = "/admin/games/{gameId}", method = RequestMethod.GET)
    public ResponseEntity<Game> getGameByIdForAdmin(
            @PathVariable("gameId") Integer gameId) {

        return ResponseEntity.ok(gameService.getGameByIdForAdmin(gameId));
    }

    // Create a game and return the URL where it can be retrieved.
    @RequestMapping(value = "/games", method = RequestMethod.POST)
    public ResponseEntity<Game> createGame(@RequestBody Game request) {

        Game game = gameService.createGame(request);
        URI location = URI.create("/api/games/" + game.getGameId());

        return ResponseEntity.created(location).body(game);
    }

    // Pass only the submitted fields to the service for validation.
    @RequestMapping(value = "/games/{gameId}", method = RequestMethod.PATCH)
    public ResponseEntity<Game> updateGame(
            @PathVariable("gameId") Integer gameId,
            @RequestBody Map<String, Object> changes) {

        return ResponseEntity.ok(gameService.updateGame(gameId, changes));
    }

    // Remove the game from the active catalog by setting it to INACTIVE.
    @RequestMapping(value = "/games/{gameId}", method = RequestMethod.DELETE)
    public ResponseEntity<Void> deactivateGame(
            @PathVariable("gameId") Integer gameId) {

        gameService.deactivateGame(gameId);

        // Return 204 after the status change succeeds.
        return ResponseEntity.noContent().build();
    }

    // Use the same error response format as the genre controller.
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
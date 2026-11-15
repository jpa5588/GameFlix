package com.example.gameflix;

import com.example.gameflix.service.GameService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class GameServiceTest {

    @Autowired
    private GameService gameService;

    @RegisterExtension
    static final TestWatcher testLogger = new TestWatcher() {

        @Override
        public void testSuccessful(ExtensionContext context) {
            System.out.println("PASSED - " + context.getDisplayName());
        }

        @Override
        public void testFailed(ExtensionContext context, Throwable cause) {
            System.out.println("FAILED - " + context.getDisplayName());
            System.out.println("Reason - " + cause.getMessage());
        }
    };

    @Test
    void searchGames_ShouldReturnList() {
        var games = gameService.searchGames(null, null, null, null);
        Assertions.assertFalse(games.isEmpty());
    }

    @Test
    void getGameById_ShouldReturnMatchingGame() {
        var games = gameService.searchGames(null, null, null, null);
        Assertions.assertFalse(games.isEmpty(), "The test database needs at least one active game.");

        var expectedGame = games.get(0);
        var actualGame = gameService.getGameById(expectedGame.getGameId());

        Assertions.assertEquals(expectedGame.getGameId(), actualGame.getGameId());
        Assertions.assertEquals(expectedGame.getTitle(), actualGame.getTitle());
    }

    @Test
    void getGameById_ShouldReturnNotFoundForMissingGame() {
        int missingGameId = Integer.MAX_VALUE;

        var exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> gameService.getGameById(missingGameId)
        );

        Assertions.assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
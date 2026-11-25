package com.playtestmanager.controller;

import com.playtestmanager.dto.BuildRequest;
import com.playtestmanager.dto.BuildResponse;
import com.playtestmanager.dto.GameRequest;
import com.playtestmanager.dto.GameResponse;
import com.playtestmanager.service.GameService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameResponse createGame(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                   @Valid @RequestBody GameRequest request) {
        return gameService.createGame(userId, request);
    }

    @GetMapping
    public List<GameResponse> listGames() {
        return gameService.listGames();
    }

    @GetMapping("/{gameId}")
    public GameResponse getGame(@PathVariable Long gameId) {
        return gameService.getGame(gameId);
    }

    @PutMapping("/{gameId}")
    public GameResponse updateGame(@RequestHeader(ApiHeaders.USER_ID) Long userId, @PathVariable Long gameId,
                                   @Valid @RequestBody GameRequest request) {
        return gameService.updateGame(userId, gameId, request);
    }

    @PostMapping("/{gameId}/builds")
    @ResponseStatus(HttpStatus.CREATED)
    public BuildResponse addBuild(@RequestHeader(ApiHeaders.USER_ID) Long userId, @PathVariable Long gameId,
                                  @Valid @RequestBody BuildRequest request) {
        return gameService.addBuild(userId, gameId, request);
    }

    @GetMapping("/{gameId}/builds")
    public List<BuildResponse> listBuilds(@PathVariable Long gameId) {
        return gameService.listBuilds(gameId);
    }
}

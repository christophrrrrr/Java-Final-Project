package com.playtestmanager.service;

import com.playtestmanager.dto.BuildRequest;
import com.playtestmanager.dto.BuildResponse;
import com.playtestmanager.dto.GameRequest;
import com.playtestmanager.dto.GameResponse;
import com.playtestmanager.exception.DuplicateBuildVersionException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.GameRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Games and their builds.
 *
 * <p>Rules:
 * <ul>
 *   <li>only developers can create games</li>
 *   <li>only the developer who owns a game can change it or add builds to it</li>
 *   <li>a version number can only be used once per game</li>
 * </ul>
 */
@Service
@Transactional
public class GameService {

    private final GameRepository gameRepository;
    private final BuildRepository buildRepository;
    private final UserService userService;
    private final Clock clock;

    public GameService(GameRepository gameRepository, BuildRepository buildRepository, UserService userService,
                       Clock clock) {
        this.gameRepository = gameRepository;
        this.buildRepository = buildRepository;
        this.userService = userService;
        this.clock = clock;
    }

    public GameResponse createGame(Long userId, GameRequest request) {
        User user = userService.requireUser(userId);
        if (!user.hasRole(Role.DEVELOPER)) {
            throw new UnauthorizedActionException("Only developers can create games");
        }
        Game game = new Game(request.title(), request.description(), request.genre(), user,
                LocalDateTime.now(clock));
        return GameResponse.from(gameRepository.save(game));
    }

    @Transactional(readOnly = true)
    public GameResponse getGame(Long gameId) {
        return GameResponse.from(requireGame(gameId));
    }

    @Transactional(readOnly = true)
    public List<GameResponse> listGames() {
        return gameRepository.findAllByOrderByTitleAsc().stream()
                .map(GameResponse::from)
                .toList();
    }

    public GameResponse updateGame(Long userId, Long gameId, GameRequest request) {
        Game game = requireOwnedGame(userId, gameId);
        game.updateDetails(request.title(), request.description(), request.genre());
        return GameResponse.from(game);
    }

    public BuildResponse addBuild(Long userId, Long gameId, BuildRequest request) {
        Game game = requireOwnedGame(userId, gameId);
        if (buildRepository.existsByGameIdAndVersion(gameId, request.version())) {
            throw new DuplicateBuildVersionException(request.version());
        }
        Build build = new Build(game, request.version(), request.platform(), request.downloadUrl(),
                LocalDateTime.now(clock));
        return BuildResponse.from(buildRepository.save(build));
    }

    @Transactional(readOnly = true)
    public List<BuildResponse> listBuilds(Long gameId) {
        requireGame(gameId);
        return buildRepository.findByGameIdOrderByCreatedAtDesc(gameId).stream()
                .map(BuildResponse::from)
                .toList();
    }

    private Game requireGame(Long gameId) {
        return gameRepository.findById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Game", gameId));
    }

    private Game requireOwnedGame(Long userId, Long gameId) {
        User user = userService.requireUser(userId);
        Game game = requireGame(gameId);
        if (!game.isOwnedBy(user)) {
            throw new UnauthorizedActionException("Only the developer who owns this game can change it");
        }
        return game;
    }
}

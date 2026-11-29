package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.BuildRequest;
import com.playtestmanager.dto.BuildResponse;
import com.playtestmanager.dto.GameRequest;
import com.playtestmanager.dto.GameResponse;
import com.playtestmanager.exception.DuplicateBuildVersionException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.Game;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.GameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock
    GameRepository gameRepository;
    @Mock
    BuildRepository buildRepository;
    @Mock
    UserService userService;

    GameService gameService;

    User developer = TestData.user(1L, Role.DEVELOPER);
    User otherDeveloper = TestData.user(2L, Role.DEVELOPER);
    User tester = TestData.user(3L, Role.TESTER);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        gameService = new GameService(gameRepository, buildRepository, userService, fixedClock);
    }

    @Test
    void createGame_savesGameOwnedByDeveloper() {
        // Arrange
        when(userService.requireUser(1L)).thenReturn(developer);
        when(gameRepository.save(any(Game.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        GameResponse response = gameService.createGame(1L, new GameRequest("Lantern Keeper", "Puzzles", "Puzzle"));

        // Assert
        assertThat(response.title()).isEqualTo("Lantern Keeper");
        assertThat(response.ownerId()).isEqualTo(1L);
        assertThat(response.createdAt()).isEqualTo(TestData.NOW);
    }

    @Test
    void createGame_rejectsUserWhoIsNotDeveloper() {
        when(userService.requireUser(3L)).thenReturn(tester);

        assertThrows(UnauthorizedActionException.class,
                () -> gameService.createGame(3L, new GameRequest("Lantern Keeper", null, null)));
        verify(gameRepository, never()).save(any());
    }

    @Test
    void createGame_unknownUser_throwsNotFound() {
        when(userService.requireUser(99L)).thenThrow(new ResourceNotFoundException("User", 99L));

        assertThrows(ResourceNotFoundException.class,
                () -> gameService.createGame(99L, new GameRequest("Lantern Keeper", null, null)));
    }

    @Test
    void getGame_unknownId_throwsNotFound() {
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () -> gameService.getGame(42L));
        assertThat(ex.getMessage()).isEqualTo("Game 42 not found");
    }

    @Test
    void updateGame_ownerCanChangeDetails() {
        Game game = TestData.game(10L, developer);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));

        GameResponse response = gameService.updateGame(1L, 10L, new GameRequest("Lantern Keeper 2", "New", "Puzzle"));

        assertThat(response.title()).isEqualTo("Lantern Keeper 2");
        assertThat(game.getDescription()).isEqualTo("New");
    }

    @Test
    void updateGame_rejectsDeveloperWhoDoesNotOwnGame() {
        Game game = TestData.game(10L, developer);
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));

        assertThrows(UnauthorizedActionException.class,
                () -> gameService.updateGame(2L, 10L, new GameRequest("Stolen", null, null)));
        assertThat(game.getTitle()).isEqualTo("Lantern Keeper");
    }

    @Test
    void addBuild_savesBuildForOwnedGame() {
        Game game = TestData.game(10L, developer);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
        when(buildRepository.existsByGameIdAndVersion(10L, "0.4.0")).thenReturn(false);
        when(buildRepository.save(any(Build.class))).thenAnswer(call -> call.getArgument(0));

        BuildResponse response = gameService.addBuild(1L, 10L,
                new BuildRequest("0.4.0", Platform.WINDOWS, "https://example.com/0.4.0.zip"));

        ArgumentCaptor<Build> saved = ArgumentCaptor.forClass(Build.class);
        verify(buildRepository).save(saved.capture());
        assertThat(saved.getValue().getGame()).isSameAs(game);
        assertThat(response.version()).isEqualTo("0.4.0");
        assertThat(response.platform()).isEqualTo(Platform.WINDOWS);
    }

    @Test
    void addBuild_rejectsVersionThatAlreadyExistsForGame() {
        Game game = TestData.game(10L, developer);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));
        when(buildRepository.existsByGameIdAndVersion(10L, "0.3.1")).thenReturn(true);

        assertThrows(DuplicateBuildVersionException.class,
                () -> gameService.addBuild(1L, 10L, new BuildRequest("0.3.1", Platform.WINDOWS, null)));
        verify(buildRepository, never()).save(any());
    }

    @Test
    void addBuild_rejectsDeveloperWhoDoesNotOwnGame() {
        Game game = TestData.game(10L, developer);
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(gameRepository.findById(10L)).thenReturn(Optional.of(game));

        assertThrows(UnauthorizedActionException.class,
                () -> gameService.addBuild(2L, 10L, new BuildRequest("9.9.9", Platform.WEB, null)));
        verify(buildRepository, never()).save(any());
    }

    @Test
    void listBuilds_unknownGame_throwsNotFound() {
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> gameService.listBuilds(42L));
    }
}

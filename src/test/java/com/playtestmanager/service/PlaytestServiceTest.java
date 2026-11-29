package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.PlaytestResponse;
import com.playtestmanager.exception.InvalidDateRangeException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestStatus;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.PlaytestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaytestServiceTest {

    @Mock
    PlaytestRepository playtestRepository;
    @Mock
    BuildRepository buildRepository;
    @Mock
    UserService userService;

    @InjectMocks
    PlaytestService playtestService;

    User developer = TestData.user(1L, Role.DEVELOPER);
    User otherDeveloper = TestData.user(2L, Role.DEVELOPER);
    Build build = TestData.build(20L, TestData.game(10L, developer));

    LocalDate start = LocalDate.of(2026, 12, 1);

    private PlaytestRequest request(LocalDate startDate, LocalDate endDate) {
        return new PlaytestRequest("Level 2 playtest", new BigDecimal("150.00"), startDate, endDate);
    }

    @Test
    void createPlaytest_savesOpenPlaytestWithBudget() {
        // Arrange
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));
        when(playtestRepository.save(any(Playtest.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        PlaytestResponse response = playtestService.createPlaytest(1L, 20L, request(start, start.plusDays(14)));

        // Assert
        assertThat(response.status()).isEqualTo(PlaytestStatus.OPEN);
        assertThat(response.budget()).isEqualByComparingTo("150.00");
        assertThat(response.gameId()).isEqualTo(10L);
    }

    @Test
    void createPlaytest_allowsOneDayPlaytest() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));
        when(playtestRepository.save(any(Playtest.class))).thenAnswer(call -> call.getArgument(0));

        PlaytestResponse response = playtestService.createPlaytest(1L, 20L, request(start, start));

        assertThat(response.startDate()).isEqualTo(response.endDate());
    }

    @Test
    void createPlaytest_rejectsEndDateBeforeStartDate() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));

        assertThrows(InvalidDateRangeException.class,
                () -> playtestService.createPlaytest(1L, 20L, request(start, start.minusDays(1))));
        verify(playtestRepository, never()).save(any());
    }

    @Test
    void createPlaytest_rejectsDeveloperWhoDoesNotOwnGame() {
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(buildRepository.findById(20L)).thenReturn(Optional.of(build));

        assertThrows(UnauthorizedActionException.class,
                () -> playtestService.createPlaytest(2L, 20L, request(start, start.plusDays(7))));
        verify(playtestRepository, never()).save(any());
    }

    @Test
    void createPlaytest_unknownBuild_throwsNotFound() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(buildRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> playtestService.createPlaytest(1L, 99L, request(start, start.plusDays(7))));
    }

    @Test
    void closePlaytest_ownerClosesOpenPlaytest() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(playtest));

        PlaytestResponse response = playtestService.closePlaytest(1L, 30L);

        assertThat(response.status()).isEqualTo(PlaytestStatus.CLOSED);
        assertThat(playtest.isOpen()).isFalse();
    }

    @Test
    void closePlaytest_rejectsPlaytestThatIsAlreadyClosed() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(TestData.closedPlaytest(30L, build)));

        assertThrows(PlaytestClosedException.class, () -> playtestService.closePlaytest(1L, 30L));
    }

    @Test
    void closePlaytest_rejectsDeveloperWhoDoesNotOwnGame() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(playtest));

        assertThrows(UnauthorizedActionException.class, () -> playtestService.closePlaytest(2L, 30L));
        assertThat(playtest.isOpen()).isTrue();
    }

    @Test
    void requireOpenPlaytest_returnsOpenPlaytest() {
        Playtest playtest = TestData.openPlaytest(30L, build);
        when(playtestRepository.findById(30L)).thenReturn(Optional.of(playtest));

        assertThat(playtestService.requireOpenPlaytest(30L)).isSameAs(playtest);
    }

    @Test
    void listPlaytests_unknownBuild_throwsNotFound() {
        when(buildRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> playtestService.listPlaytests(99L));
    }
}

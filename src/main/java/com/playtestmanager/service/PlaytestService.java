package com.playtestmanager.service;

import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.PlaytestResponse;
import com.playtestmanager.exception.InvalidDateRangeException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BuildRepository;
import com.playtestmanager.repository.PlaytestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Playtests: a test round for one build, with a reward budget.
 *
 * <p>Rules:
 * <ul>
 *   <li>only the developer who owns the game can create or close its playtests</li>
 *   <li>the end date cannot be before the start date (a one-day playtest is fine)</li>
 *   <li>a closed playtest cannot be closed again or used by other areas</li>
 * </ul>
 * The budget being greater than 0 is checked by validation on {@link PlaytestRequest}.
 */
@Service
@Transactional
public class PlaytestService {

    private final PlaytestRepository playtestRepository;
    private final BuildRepository buildRepository;
    private final UserService userService;

    public PlaytestService(PlaytestRepository playtestRepository, BuildRepository buildRepository,
                           UserService userService) {
        this.playtestRepository = playtestRepository;
        this.buildRepository = buildRepository;
        this.userService = userService;
    }

    public PlaytestResponse createPlaytest(Long userId, Long buildId, PlaytestRequest request) {
        User user = userService.requireUser(userId);
        Build build = buildRepository.findById(buildId)
                .orElseThrow(() -> new ResourceNotFoundException("Build", buildId));
        if (!build.getGame().isOwnedBy(user)) {
            throw new UnauthorizedActionException("Only the developer who owns this game can create playtests");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new InvalidDateRangeException("End date cannot be before start date");
        }
        Playtest playtest = new Playtest(build, request.title(), request.budget(), request.startDate(),
                request.endDate());
        return PlaytestResponse.from(playtestRepository.save(playtest));
    }

    @Transactional(readOnly = true)
    public PlaytestResponse getPlaytest(Long playtestId) {
        return PlaytestResponse.from(requirePlaytest(playtestId));
    }

    @Transactional(readOnly = true)
    public List<PlaytestResponse> listPlaytests(Long buildId) {
        if (!buildRepository.existsById(buildId)) {
            throw new ResourceNotFoundException("Build", buildId);
        }
        return playtestRepository.findByBuildIdOrderByStartDateDesc(buildId).stream()
                .map(PlaytestResponse::from)
                .toList();
    }

    public PlaytestResponse closePlaytest(Long userId, Long playtestId) {
        User user = userService.requireUser(userId);
        Playtest playtest = requireOpenPlaytest(playtestId);
        if (!playtest.getBuild().getGame().isOwnedBy(user)) {
            throw new UnauthorizedActionException("Only the developer who owns this game can close its playtests");
        }
        playtest.close();
        return PlaytestResponse.from(playtest);
    }

    /** For other areas: the playtest, or ResourceNotFoundException. */
    @Transactional(readOnly = true)
    public Playtest requirePlaytest(Long playtestId) {
        return playtestRepository.findById(playtestId)
                .orElseThrow(() -> new ResourceNotFoundException("Playtest", playtestId));
    }

    /** For other areas (sessions, reports): the playtest, but only while it is still open. */
    @Transactional(readOnly = true)
    public Playtest requireOpenPlaytest(Long playtestId) {
        Playtest playtest = requirePlaytest(playtestId);
        if (!playtest.isOpen()) {
            throw new PlaytestClosedException(playtestId);
        }
        return playtest;
    }
}

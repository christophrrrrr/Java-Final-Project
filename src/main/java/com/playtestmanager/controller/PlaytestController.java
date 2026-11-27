package com.playtestmanager.controller;

import com.playtestmanager.dto.FeatureRequest;
import com.playtestmanager.dto.FeatureResponse;
import com.playtestmanager.dto.FeatureTypeResponse;
import com.playtestmanager.dto.PlaytestRequest;
import com.playtestmanager.dto.PlaytestResponse;
import com.playtestmanager.model.FeatureType;
import com.playtestmanager.service.PlaytestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PlaytestController {

    private final PlaytestService playtestService;

    public PlaytestController(PlaytestService playtestService) {
        this.playtestService = playtestService;
    }

    @PostMapping("/builds/{buildId}/playtests")
    @ResponseStatus(HttpStatus.CREATED)
    public PlaytestResponse createPlaytest(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                           @PathVariable Long buildId,
                                           @Valid @RequestBody PlaytestRequest request) {
        return playtestService.createPlaytest(userId, buildId, request);
    }

    @GetMapping("/builds/{buildId}/playtests")
    public List<PlaytestResponse> listPlaytests(@PathVariable Long buildId) {
        return playtestService.listPlaytests(buildId);
    }

    @GetMapping("/playtests/{playtestId}")
    public PlaytestResponse getPlaytest(@PathVariable Long playtestId) {
        return playtestService.getPlaytest(playtestId);
    }

    @PostMapping("/playtests/{playtestId}/features")
    @ResponseStatus(HttpStatus.CREATED)
    public FeatureResponse addFeature(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                      @PathVariable Long playtestId,
                                      @Valid @RequestBody FeatureRequest request) {
        return playtestService.addFeature(userId, playtestId, request);
    }

    @GetMapping("/playtests/{playtestId}/features")
    public List<FeatureResponse> listFeatures(@PathVariable Long playtestId) {
        return playtestService.listFeatures(playtestId);
    }

    @PostMapping("/playtests/{playtestId}/open")
    public PlaytestResponse openPlaytest(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                         @PathVariable Long playtestId) {
        return playtestService.openPlaytest(userId, playtestId);
    }

    @PostMapping("/playtests/{playtestId}/close")
    public PlaytestResponse closePlaytest(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                          @PathVariable Long playtestId) {
        return playtestService.closePlaytest(userId, playtestId);
    }

    /** The price list: what testing each kind of feature costs. */
    @GetMapping("/feature-types")
    public List<FeatureTypeResponse> listFeatureTypes() {
        return Arrays.stream(FeatureType.values()).map(FeatureTypeResponse::from).toList();
    }
}

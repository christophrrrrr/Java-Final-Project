package com.playtestmanager.dto;

import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestStatus;

import java.time.LocalDate;

/** {@code tokenCost} is the sum of the feature costs: what opening the playtest takes from the developer. */
public record PlaytestResponse(
        Long id,
        Long buildId,
        String buildVersion,
        Long gameId,
        String title,
        long tokenCost,
        LocalDate startDate,
        LocalDate endDate,
        PlaytestStatus status) {

    public static PlaytestResponse from(Playtest playtest) {
        return new PlaytestResponse(playtest.getId(), playtest.getBuild().getId(), playtest.getBuild().getVersion(),
                playtest.getBuild().getGame().getId(), playtest.getTitle(), playtest.getTokenCost(),
                playtest.getStartDate(), playtest.getEndDate(), playtest.getStatus());
    }
}

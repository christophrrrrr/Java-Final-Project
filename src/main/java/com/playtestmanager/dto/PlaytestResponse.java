package com.playtestmanager.dto;

import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PlaytestResponse(
        Long id,
        Long buildId,
        String buildVersion,
        Long gameId,
        String title,
        BigDecimal budget,
        LocalDate startDate,
        LocalDate endDate,
        PlaytestStatus status) {

    public static PlaytestResponse from(Playtest playtest) {
        return new PlaytestResponse(playtest.getId(), playtest.getBuild().getId(), playtest.getBuild().getVersion(),
                playtest.getBuild().getGame().getId(), playtest.getTitle(), playtest.getBudget(),
                playtest.getStartDate(), playtest.getEndDate(), playtest.getStatus());
    }
}

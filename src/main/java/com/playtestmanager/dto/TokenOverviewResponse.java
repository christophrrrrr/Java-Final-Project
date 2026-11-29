package com.playtestmanager.dto;

import com.playtestmanager.model.PlaytestStatus;

import java.util.List;

/**
 * Where a playtest's tokens are. {@code funded} is what the developer paid when it opened (0 for a draft).
 * {@code pending} is what pending and approved payouts will take; it is still part of {@code left}.
 */
public record TokenOverviewResponse(
        Long playtestId,
        PlaytestStatus status,
        long funded,
        long paid,
        long pending,
        long refunded,
        long left,
        List<FeatureTokens> features) {

    public record FeatureTokens(
            Long featureId,
            String name,
            long cost,
            long paid,
            long pending,
            long left) {
    }
}

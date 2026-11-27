package com.playtestmanager.dto;

import com.playtestmanager.model.FeatureType;
import com.playtestmanager.model.TestFeature;

public record FeatureResponse(
        Long id,
        Long playtestId,
        String name,
        FeatureType type,
        long tokenCost,
        long tokensPaid,
        long tokensRefunded,
        long tokensLeft) {

    public static FeatureResponse from(TestFeature feature) {
        return new FeatureResponse(feature.getId(), feature.getPlaytest().getId(), feature.getName(),
                feature.getType(), feature.getTokenCost(), feature.getTokensPaid(), feature.getTokensRefunded(),
                feature.getTokensLeft());
    }
}

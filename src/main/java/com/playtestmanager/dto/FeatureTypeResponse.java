package com.playtestmanager.dto;

import com.playtestmanager.model.FeatureType;

/** One row of the price list: what testing this kind of feature costs. */
public record FeatureTypeResponse(FeatureType type, String label, long tokenCost) {

    public static FeatureTypeResponse from(FeatureType type) {
        return new FeatureTypeResponse(type, type.getLabel(), type.getTokenCost());
    }
}

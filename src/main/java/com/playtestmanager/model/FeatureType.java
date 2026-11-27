package com.playtestmanager.model;

/**
 * The kinds of game features a developer can have tested, each with its own price in tokens.
 * Bigger or harder features cost more, because they need more testing and pay bigger bug rewards.
 */
public enum FeatureType {
    UI_AND_MENUS("UI and menus", 200),
    TUTORIAL("Tutorial", 300),
    LEVEL("Level", 500),
    BOSS_FIGHT("Boss fight", 800),
    PERFORMANCE("Performance", 1000),
    MULTIPLAYER("Online multiplayer", 1500);

    private final String label;
    private final long tokenCost;

    FeatureType(String label, long tokenCost) {
        this.label = label;
        this.tokenCost = tokenCost;
    }

    public String getLabel() {
        return label;
    }

    public long getTokenCost() {
        return tokenCost;
    }
}

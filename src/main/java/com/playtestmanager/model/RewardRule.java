package com.playtestmanager.model;

import java.util.List;

/**
 * How many tokens a tester earns for a confirmed bug (Strategy pattern).
 * Each {@link Playtest} uses one rule: {@link FlatRewardRule} or {@link SeverityBountyRule}.
 * Tokens are whole numbers (long); TokenLedgerService converts them to euros.
 */
public interface RewardRule {

    /** Tokens for one confirmed bug with this severity. */
    long rewardFor(Severity severity);

    /** Tokens for several confirmed bugs together. */
    default long totalFor(List<Severity> bugs) {
        long total = 0;
        for (Severity severity : bugs) {
            total += rewardFor(severity);
        }
        return total;
    }
}

package com.playtestmanager.model;

import com.playtestmanager.exception.InvalidRewardRuleException;

/** Pays the same amount for every confirmed bug, whatever its severity. */
public class FlatRewardRule implements RewardRule {

    private final long tokensPerBug;

    public FlatRewardRule(long tokensPerBug) {
        if (tokensPerBug <= 0) {
            throw new InvalidRewardRuleException("The reward per bug must be greater than 0");
        }
        this.tokensPerBug = tokensPerBug;
    }

    @Override
    public long rewardFor(Severity severity) {
        return tokensPerBug;
    }

    public long getTokensPerBug() {
        return tokensPerBug;
    }
}

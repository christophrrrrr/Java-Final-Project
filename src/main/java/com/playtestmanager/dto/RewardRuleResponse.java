package com.playtestmanager.dto;

import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.RewardRule;
import com.playtestmanager.model.RewardRuleType;
import com.playtestmanager.model.Severity;

/** What one bug of each severity earns under the playtest's rule. */
public record RewardRuleResponse(
        Long playtestId,
        RewardRuleType type,
        long criticalReward,
        long majorReward,
        long minorReward) {

    public static RewardRuleResponse from(Playtest playtest) {
        RewardRule rule = playtest.getRewardRule();
        return new RewardRuleResponse(playtest.getId(), playtest.getRewardRuleType(),
                rule.rewardFor(Severity.CRITICAL), rule.rewardFor(Severity.MAJOR), rule.rewardFor(Severity.MINOR));
    }
}

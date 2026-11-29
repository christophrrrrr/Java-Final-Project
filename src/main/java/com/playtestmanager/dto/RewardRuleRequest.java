package com.playtestmanager.dto;

import com.playtestmanager.model.RewardRuleType;
import jakarta.validation.constraints.NotNull;

/**
 * Body for choosing a playtest's reward rule. FLAT needs {@code flatReward};
 * SEVERITY_BOUNTY needs {@code criticalReward}, {@code majorReward} and {@code minorReward}.
 */
public record RewardRuleRequest(
        @NotNull(message = "Type is required")
        RewardRuleType type,

        Long flatReward,
        Long criticalReward,
        Long majorReward,
        Long minorReward) {
}

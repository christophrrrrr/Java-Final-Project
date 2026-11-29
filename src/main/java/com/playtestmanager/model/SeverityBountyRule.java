package com.playtestmanager.model;

import com.playtestmanager.exception.InvalidRewardRuleException;

/**
 * Bigger bugs pay more. The standard bounties are 200 / 80 / 20 tokens (20 / 8 / 2 euros),
 * like the proposal's "20 euros for a crash, 2 euros for a typo".
 */
public class SeverityBountyRule implements RewardRule {

    public static final long STANDARD_CRITICAL = 200;
    public static final long STANDARD_MAJOR = 80;
    public static final long STANDARD_MINOR = 20;

    private final long critical;
    private final long major;
    private final long minor;

    public SeverityBountyRule(long critical, long major, long minor) {
        if (critical <= 0 || major <= 0 || minor <= 0) {
            throw new InvalidRewardRuleException("Every bounty must be greater than 0");
        }
        this.critical = critical;
        this.major = major;
        this.minor = minor;
    }

    public static SeverityBountyRule standard() {
        return new SeverityBountyRule(STANDARD_CRITICAL, STANDARD_MAJOR, STANDARD_MINOR);
    }

    @Override
    public long rewardFor(Severity severity) {
        return switch (severity) {
            case CRITICAL -> critical;
            case MAJOR -> major;
            case MINOR -> minor;
        };
    }

    public long getCritical() {
        return critical;
    }

    public long getMajor() {
        return major;
    }

    public long getMinor() {
        return minor;
    }
}

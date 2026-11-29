package com.playtestmanager.model;

import com.playtestmanager.TestData;
import com.playtestmanager.exception.InvalidRewardRuleException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The two reward rules, checked with numbers worked out by hand. */
class RewardRuleTest {

    User developer = TestData.user(1L, Role.DEVELOPER);

    @Test
    void severityBounty_paysPerSeverity() {
        // Arrange
        RewardRule rule = SeverityBountyRule.standard();

        // Act + Assert
        assertThat(rule.rewardFor(Severity.CRITICAL)).isEqualTo(200);
        assertThat(rule.rewardFor(Severity.MAJOR)).isEqualTo(80);
        assertThat(rule.rewardFor(Severity.MINOR)).isEqualTo(20);
    }

    @Test
    void severityBounty_addsUpSeveralBugs() {
        // 1 critical + 2 major = 200 + 2 x 80 = 360
        RewardRule rule = SeverityBountyRule.standard();

        long total = rule.totalFor(List.of(Severity.CRITICAL, Severity.MAJOR, Severity.MAJOR));

        assertThat(total).isEqualTo(360);
    }

    @Test
    void severityBounty_usesCustomAmounts() {
        // 2 critical + 1 minor = 2 x 150 + 5 = 305
        RewardRule rule = new SeverityBountyRule(150, 50, 5);

        long total = rule.totalFor(List.of(Severity.CRITICAL, Severity.MINOR, Severity.CRITICAL));

        assertThat(total).isEqualTo(305);
    }

    @Test
    void severityBounty_rejectsNegativeAmount() {
        assertThrows(InvalidRewardRuleException.class, () -> new SeverityBountyRule(200, -80, 20));
    }

    @Test
    void severityBounty_rejectsZeroAmount() {
        assertThrows(InvalidRewardRuleException.class, () -> new SeverityBountyRule(200, 80, 0));
    }

    @Test
    void flatReward_paysTheSameForEverySeverity() {
        // 3 bugs x 50 = 150, no matter how serious they are
        RewardRule rule = new FlatRewardRule(50);

        long total = rule.totalFor(List.of(Severity.CRITICAL, Severity.MAJOR, Severity.MINOR));

        assertThat(rule.rewardFor(Severity.CRITICAL)).isEqualTo(50);
        assertThat(total).isEqualTo(150);
    }

    @Test
    void flatReward_rejectsNegativeAmount() {
        assertThrows(InvalidRewardRuleException.class, () -> new FlatRewardRule(-10));
    }

    @Test
    void totalFor_noBugsIsZero() {
        assertThat(SeverityBountyRule.standard().totalFor(List.of())).isZero();
    }

    @Test
    void playtest_startsWithStandardBountyAndCanSwitchToFlat() {
        Playtest playtest = TestData.draftPlaytest(30L, TestData.build(20L, TestData.game(10L, developer)));

        assertThat(playtest.getRewardRule().rewardFor(Severity.CRITICAL)).isEqualTo(200);

        playtest.useFlatReward(40);

        assertThat(playtest.getRewardRuleType()).isEqualTo(RewardRuleType.FLAT);
        assertThat(playtest.getRewardRule().rewardFor(Severity.CRITICAL)).isEqualTo(40);
    }

    @Test
    void playtest_keepsOldRuleWhenNewAmountIsInvalid() {
        Playtest playtest = TestData.draftPlaytest(30L, TestData.build(20L, TestData.game(10L, developer)));

        assertThrows(InvalidRewardRuleException.class, () -> playtest.useSeverityBounty(-1, 80, 20));

        assertThat(playtest.getRewardRuleType()).isEqualTo(RewardRuleType.SEVERITY_BOUNTY);
        assertThat(playtest.getRewardRule().rewardFor(Severity.CRITICAL)).isEqualTo(200);
    }
}

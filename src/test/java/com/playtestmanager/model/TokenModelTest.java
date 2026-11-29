package com.playtestmanager.model;

import com.playtestmanager.TestData;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The safety nets inside the entities, in case a service forgets a check. */
class TokenModelTest {

    User developer = TestData.user(1L, Role.DEVELOPER);
    Playtest playtest = TestData.openPlaytest(30L, TestData.build(20L, TestData.game(10L, developer)));

    @Test
    void wallet_cannotGoBelowZero() {
        Wallet wallet = TestData.wallet(developer, 100);

        assertThrows(IllegalStateException.class, () -> wallet.debit(101));
        assertThat(wallet.getBalance()).isEqualTo(100);
    }

    @Test
    void wallet_rejectsZeroAndNegativeAmounts() {
        Wallet wallet = TestData.wallet(developer, 100);

        assertThrows(IllegalArgumentException.class, () -> wallet.credit(0));
        assertThrows(IllegalArgumentException.class, () -> wallet.debit(-5));
    }

    @Test
    void feature_costDependsOnType() {
        assertThat(new TestFeature(playtest, "Menus", FeatureType.UI_AND_MENUS).getTokenCost()).isEqualTo(200);
        assertThat(new TestFeature(playtest, "Races", FeatureType.MULTIPLAYER).getTokenCost()).isEqualTo(1500);
    }

    @Test
    void feature_cannotPayOutMoreThanIsLeft() {
        TestFeature feature = new TestFeature(playtest, "Menus", FeatureType.UI_AND_MENUS);
        feature.payOut(150);

        assertThrows(IllegalStateException.class, () -> feature.payOut(51));
        assertThat(feature.getTokensLeft()).isEqualTo(50);
    }

    @Test
    void playtest_cannotAddFeaturesOnceOpen() {
        assertThrows(IllegalStateException.class, () -> playtest.addFeatureCost(200));
    }
}

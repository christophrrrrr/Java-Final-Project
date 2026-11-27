package com.playtestmanager.dto;

import com.playtestmanager.model.Platform;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks the @Valid rules on the area A request bodies without starting Spring. */
class RequestValidationTest {

    static ValidatorFactory factory;
    static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static Set<String> invalidFields(Object request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void playtestRequest_validRequestHasNoErrors() {
        PlaytestRequest request = new PlaytestRequest("Level 2", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 14));

        assertThat(invalidFields(request)).isEmpty();
    }

    @Test
    void playtestRequest_rejectsMissingDates() {
        assertThat(invalidFields(new PlaytestRequest("Level 2", null, null)))
                .containsExactlyInAnyOrder("startDate", "endDate");
    }

    @Test
    void tokenAmountRequest_rejectsZeroNegativeAndTooMany() {
        assertThat(invalidFields(new TokenAmountRequest(0L))).containsExactly("tokens");
        assertThat(invalidFields(new TokenAmountRequest(-5L))).containsExactly("tokens");
        assertThat(invalidFields(new TokenAmountRequest(100_001L))).containsExactly("tokens");
        assertThat(invalidFields(new TokenAmountRequest(500L))).isEmpty();
    }

    @Test
    void featureRequest_rejectsMissingType() {
        assertThat(invalidFields(new FeatureRequest("Boss fight", null))).containsExactly("type");
    }

    @Test
    void rewardRequest_rejectsMissingTesterAndZeroTokens() {
        assertThat(invalidFields(new RewardRequest(null, 0L, "Crash")))
                .containsExactlyInAnyOrder("testerId", "tokens");
    }

    @Test
    void gameRequest_rejectsBlankTitle() {
        assertThat(invalidFields(new GameRequest("  ", null, null))).containsExactly("title");
    }

    @Test
    void buildRequest_rejectsMissingPlatformAndBadUrl() {
        assertThat(invalidFields(new BuildRequest("0.4.0", null, "not a url")))
                .containsExactlyInAnyOrder("platform", "downloadUrl");
    }
}

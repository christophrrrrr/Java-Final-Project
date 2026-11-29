package com.playtestmanager.model;

import com.playtestmanager.TestData;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The overlap and booking-state rules on the entities themselves, without Spring or mocks. */
class PlaytestSessionTest {

    Playtest playtest = TestData.openPlaytest(30L,
            TestData.build(20L, TestData.game(10L, TestData.user(1L, Role.DEVELOPER))));
    LocalDateTime ten = LocalDateTime.of(2026, 11, 26, 10, 0);

    private PlaytestSession session(LocalDateTime start, int minutes) {
        return TestData.session(null, playtest, start, minutes, 5);
    }

    @Test
    void endTime_isStartPlusDuration() {
        assertThat(session(ten, 90).endTime()).isEqualTo(ten.plusMinutes(90));
    }

    @Test
    void overlaps_sessionsThatShareTime() {
        PlaytestSession tenToEleven = session(ten, 60);
        PlaytestSession halfPastTen = session(ten.plusMinutes(30), 60);

        assertThat(tenToEleven.overlaps(halfPastTen)).isTrue();
        assertThat(halfPastTen.overlaps(tenToEleven)).isTrue();
    }

    @Test
    void overlaps_sessionInsideAnother() {
        assertThat(session(ten, 120).overlaps(session(ten.plusMinutes(30), 30))).isTrue();
    }

    @Test
    void overlaps_sameTime() {
        assertThat(session(ten, 60).overlaps(session(ten, 60))).isTrue();
    }

    @Test
    void overlaps_falseForSessionsThatTouch() {
        PlaytestSession tenToEleven = session(ten, 60);
        PlaytestSession elevenToTwelve = session(ten.plusHours(1), 60);

        assertThat(tenToEleven.overlaps(elevenToTwelve)).isFalse();
        assertThat(elevenToTwelve.overlaps(tenToEleven)).isFalse();
    }

    @Test
    void overlaps_falseWithAGapInBetween() {
        assertThat(session(ten, 60).overlaps(session(ten.plusHours(3), 60))).isFalse();
    }

    @Test
    void newSession_rejectsZeroCapacity() {
        assertThrows(IllegalArgumentException.class, () -> TestData.session(null, playtest, ten, 60, 0));
    }

    @Test
    void booking_onlyChangesWhileBooked() {
        Booking booking = TestData.booking(1L, session(ten, 60), TestData.tester(3L, Platform.WINDOWS));

        booking.markAttended();

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.ATTENDED);
        assertThrows(IllegalStateException.class, booking::cancel);
    }
}

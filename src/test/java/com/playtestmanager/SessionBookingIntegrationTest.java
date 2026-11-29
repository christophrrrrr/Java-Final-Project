package com.playtestmanager;

import com.playtestmanager.dto.SessionResponse;
import com.playtestmanager.exception.SessionFullException;
import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BookingStatus;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BookingRepository;
import com.playtestmanager.repository.PlaytestRepository;
import com.playtestmanager.repository.UserRepository;
import com.playtestmanager.service.SessionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Runs the booking queries against the real H2 database with the sample data, so the repository methods
 * (capacity count, attendance per playtest) are checked too. Each test is rolled back afterwards.
 */
@SpringBootTest
@Transactional
class SessionBookingIntegrationTest {

    @Autowired
    SessionService sessionService;
    @Autowired
    BookingRepository bookingRepository;
    @Autowired
    PlaytestRepository playtestRepository;
    @Autowired
    UserRepository userRepository;

    private User user(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private Playtest playtest(String title) {
        return playtestRepository.findAll().stream().filter(p -> p.getTitle().equals(title)).findFirst().orElseThrow();
    }

    @Test
    void attendedBookings_listsWhoPlayedInThePlaytest() {
        List<Booking> attended = sessionService.findAttendedBookings(playtest("Closed beta round 1").getId());

        assertThat(sessionService.getAttendance(user("fiona.finance").getId(), playtest("Closed beta round 1").getId()))
                .singleElement().satisfies(row -> assertThat(row.attended()).isEqualTo(1));
        assertThat(attended).extracting(b -> b.getTester().getUsername()).containsExactly("leo.tester");
        assertThat(bookingRepository.countBySessionPlaytestIdAndTesterIdAndStatus(
                playtest("Closed beta round 1").getId(), user("leo.tester").getId(), BookingStatus.ATTENDED))
                .isEqualTo(1);
    }

    @Test
    void lastPlaceCanBeBookedOnceThenTheSessionIsFull() {
        // Arrange: the 11:00 Lantern Keeper session has one place
        Long playtestId = playtest("Level 2 playtest").getId();
        SessionResponse eleven = sessionService.listSessions(playtestId).get(1);
        assertThat(eleven.placesLeft()).isEqualTo(1);

        // Act: Tina takes it (it touches her 10:00 booking)
        sessionService.bookSession(user("tina.tester").getId(), eleven.id());

        // Assert
        assertThat(sessionService.getSession(eleven.id()).placesLeft()).isZero();
        User secondWindowsTester = userRepository.save(new User("wes.tester", "Wes", Role.TESTER, Platform.WINDOWS));
        assertThrows(SessionFullException.class,
                () -> sessionService.bookSession(secondWindowsTester.getId(), eleven.id()));
    }
}

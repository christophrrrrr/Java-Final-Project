package com.playtestmanager.service;

import com.playtestmanager.TestData;
import com.playtestmanager.dto.AttendanceResponse;
import com.playtestmanager.dto.BookingResponse;
import com.playtestmanager.dto.SessionRequest;
import com.playtestmanager.dto.SessionResponse;
import com.playtestmanager.exception.InvalidBookingStateException;
import com.playtestmanager.exception.InvalidDateRangeException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.PlatformMismatchException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.SessionConflictException;
import com.playtestmanager.exception.SessionFullException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BookingStatus;
import com.playtestmanager.model.Build;
import com.playtestmanager.model.Platform;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestSession;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.SessionStatus;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BookingRepository;
import com.playtestmanager.repository.PlaytestSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    PlaytestSessionRepository sessionRepository;
    @Mock
    BookingRepository bookingRepository;
    @Mock
    PlaytestService playtestService;
    @Mock
    UserService userService;
    @Mock
    NotificationService notificationService;

    SessionService sessionService;

    // The clock says 2026-11-25 10:00. The playtest runs from 2026-11-25 to 2026-12-09.
    User developer = TestData.user(1L, Role.DEVELOPER);
    User otherDeveloper = TestData.user(2L, Role.DEVELOPER);
    User tester = TestData.tester(3L, Platform.WINDOWS);
    User otherTester = TestData.tester(4L, Platform.WINDOWS);
    Build build = TestData.build(20L, TestData.game(10L, developer));
    Playtest playtest = TestData.openPlaytest(30L, build);

    LocalDateTime tomorrowTen = LocalDateTime.of(2026, 11, 26, 10, 0);
    PlaytestSession session = TestData.session(40L, playtest, tomorrowTen, 60, 3);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TestData.NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        sessionService = new SessionService(sessionRepository, bookingRepository, playtestService, userService,
                notificationService, fixedClock);
    }

    /** The tester, the session and how many places are taken, for the booking tests. */
    private void arrangeBooking(User caller, PlaytestSession target, List<Booking> alreadyBooked, long placesTaken) {
        when(userService.requireUser(caller.getId())).thenReturn(caller);
        when(sessionRepository.findByIdForUpdate(target.getId())).thenReturn(Optional.of(target));
        when(bookingRepository.findByTesterIdAndStatus(caller.getId(), BookingStatus.BOOKED))
                .thenReturn(alreadyBooked);
        when(bookingRepository.countBySessionIdAndStatusNot(target.getId(), BookingStatus.CANCELLED))
                .thenReturn(placesTaken);
    }

    // --- create session ---

    @Test
    void createSession_savesScheduledSession() {
        // Arrange
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);
        when(sessionRepository.save(any(PlaytestSession.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        SessionResponse response = sessionService.createSession(1L, 30L,
                new SessionRequest(tomorrowTen, 90, 4, Platform.WINDOWS));

        // Assert
        assertThat(response.status()).isEqualTo(SessionStatus.SCHEDULED);
        assertThat(response.endTime()).isEqualTo(tomorrowTen.plusMinutes(90));
        assertThat(response.placesLeft()).isEqualTo(4);
    }

    @Test
    void createSession_rejectsDeveloperWhoDoesNotOwnTheGame() {
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);

        assertThrows(UnauthorizedActionException.class, () -> sessionService.createSession(2L, 30L,
                new SessionRequest(tomorrowTen, 60, 3, Platform.WINDOWS)));
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void createSession_rejectsClosedPlaytest() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(TestData.closedPlaytest(30L, build));

        assertThrows(PlaytestClosedException.class, () -> sessionService.createSession(1L, 30L,
                new SessionRequest(tomorrowTen, 60, 3, Platform.WINDOWS)));
    }

    @Test
    void createSession_rejectsStartInThePast() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);

        assertThrows(InvalidDateRangeException.class, () -> sessionService.createSession(1L, 30L,
                new SessionRequest(TestData.NOW.minusMinutes(1), 60, 3, Platform.WINDOWS)));
    }

    @Test
    void createSession_rejectsDayAfterThePlaytestEnds() {
        when(userService.requireUser(1L)).thenReturn(developer);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);

        assertThrows(InvalidDateRangeException.class, () -> sessionService.createSession(1L, 30L,
                new SessionRequest(LocalDateTime.of(2026, 12, 10, 10, 0), 60, 3, Platform.WINDOWS)));
    }

    // --- book ---

    @Test
    void bookSession_savesBookingAndSendsReminder() {
        // Arrange
        arrangeBooking(tester, session, List.of(), 0);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        BookingResponse response = sessionService.bookSession(3L, 40L);

        // Assert
        assertThat(response.status()).isEqualTo(BookingStatus.BOOKED);
        assertThat(response.testerId()).isEqualTo(3L);
        assertThat(response.bookedAt()).isEqualTo(TestData.NOW);
        verify(notificationService).sendBookingReminder(any(Booking.class));
    }

    @Test
    void bookSession_rejectsSessionThatOverlapsABookedOne() {
        // Arrange: already booked 10:00-11:00, now tries 10:30-11:30
        Booking existing = TestData.booking(50L, session, tester);
        PlaytestSession halfPastTen = TestData.session(41L, playtest, tomorrowTen.plusMinutes(30), 60, 3);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(sessionRepository.findByIdForUpdate(41L)).thenReturn(Optional.of(halfPastTen));
        when(bookingRepository.findByTesterIdAndStatus(3L, BookingStatus.BOOKED)).thenReturn(List.of(existing));

        // Act + Assert
        SessionConflictException ex = assertThrows(SessionConflictException.class,
                () -> sessionService.bookSession(3L, 41L));
        assertThat(ex.getStatus().value()).isEqualTo(409);
        verify(bookingRepository, never()).save(any());
        verify(notificationService, never()).sendBookingReminder(any());
    }

    @Test
    void bookSession_rejectsSameSessionTwice() {
        Booking existing = TestData.booking(50L, session, tester);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(sessionRepository.findByIdForUpdate(40L)).thenReturn(Optional.of(session));
        when(bookingRepository.findByTesterIdAndStatus(3L, BookingStatus.BOOKED)).thenReturn(List.of(existing));

        assertThrows(SessionConflictException.class, () -> sessionService.bookSession(3L, 40L));
    }

    @Test
    void bookSession_allowsSessionThatStartsWhenTheBookedOneEnds() {
        // Arrange: already booked 10:00-11:00, now books 11:00-12:00 (touching, not overlapping)
        Booking existing = TestData.booking(50L, session, tester);
        PlaytestSession eleven = TestData.session(41L, playtest, tomorrowTen.plusHours(1), 60, 3);
        arrangeBooking(tester, eleven, List.of(existing), 0);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(call -> call.getArgument(0));

        // Act
        BookingResponse response = sessionService.bookSession(3L, 41L);

        // Assert
        assertThat(response.sessionId()).isEqualTo(41L);
    }

    @Test
    void bookSession_rejectsFullSession() {
        // capacity 3, 3 places taken
        arrangeBooking(tester, session, List.of(), 3);

        SessionFullException ex = assertThrows(SessionFullException.class,
                () -> sessionService.bookSession(3L, 40L));
        assertThat(ex.getStatus().value()).isEqualTo(409);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void bookSession_allowsTheLastFreePlace() {
        // capacity 3, 2 places taken: this booking makes it exactly full
        arrangeBooking(tester, session, List.of(), 2);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(call -> call.getArgument(0));

        BookingResponse response = sessionService.bookSession(3L, 40L);

        assertThat(response.status()).isEqualTo(BookingStatus.BOOKED);
    }

    @Test
    void bookSession_rejectsTesterOnAnotherPlatform() {
        User macTester = TestData.tester(5L, Platform.MAC);
        when(userService.requireUser(5L)).thenReturn(macTester);
        when(sessionRepository.findByIdForUpdate(40L)).thenReturn(Optional.of(session));

        assertThrows(PlatformMismatchException.class, () -> sessionService.bookSession(5L, 40L));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void bookSession_rejectsTesterWithoutPlatform() {
        User noPlatform = TestData.user(6L, Role.TESTER);
        when(userService.requireUser(6L)).thenReturn(noPlatform);
        when(sessionRepository.findByIdForUpdate(40L)).thenReturn(Optional.of(session));

        assertThrows(PlatformMismatchException.class, () -> sessionService.bookSession(6L, 40L));
    }

    @Test
    void bookSession_rejectsUserWhoIsNotATester() {
        when(userService.requireUser(1L)).thenReturn(developer);

        assertThrows(UnauthorizedActionException.class, () -> sessionService.bookSession(1L, 40L));
    }

    @Test
    void bookSession_rejectsDraftPlaytest() {
        PlaytestSession draftSession = TestData.session(42L, TestData.draftPlaytest(31L, build), tomorrowTen, 60, 3);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(sessionRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(draftSession));

        assertThrows(InvalidPlaytestStateException.class, () -> sessionService.bookSession(3L, 42L));
    }

    @Test
    void bookSession_rejectsSessionThatAlreadyStarted() {
        PlaytestSession started = TestData.session(43L, playtest, TestData.NOW.minusMinutes(30), 60, 3);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(sessionRepository.findByIdForUpdate(43L)).thenReturn(Optional.of(started));

        assertThrows(InvalidBookingStateException.class, () -> sessionService.bookSession(3L, 43L));
    }

    // --- cancel ---

    @Test
    void cancelBooking_cancelsOwnBookingBeforeTheStart() {
        Booking booking = TestData.booking(50L, session, tester);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        BookingResponse response = sessionService.cancelBooking(3L, 50L);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    void cancelBooking_rejectsSomeoneElsesBooking() {
        Booking booking = TestData.booking(50L, session, tester);
        when(userService.requireUser(4L)).thenReturn(otherTester);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        assertThrows(UnauthorizedActionException.class, () -> sessionService.cancelBooking(4L, 50L));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.BOOKED);
    }

    @Test
    void cancelBooking_rejectsAfterTheSessionStarted() {
        PlaytestSession started = TestData.session(43L, playtest, TestData.NOW.minusMinutes(30), 60, 3);
        Booking booking = TestData.booking(50L, started, tester);
        when(userService.requireUser(3L)).thenReturn(tester);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> sessionService.cancelBooking(3L, 50L));
    }

    @Test
    void cancelBooking_rejectsBookingThatIsAlreadyCancelled() {
        Booking booking = TestData.booking(50L, session, tester);
        booking.cancel();
        when(userService.requireUser(3L)).thenReturn(tester);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> sessionService.cancelBooking(3L, 50L));
    }

    // --- attendance ---

    private Booking bookingInStartedSession() {
        PlaytestSession started = TestData.session(43L, playtest, TestData.NOW.minusMinutes(30), 60, 3);
        return TestData.booking(50L, started, tester);
    }

    @Test
    void markAttended_recordsAttendance() {
        Booking booking = bookingInStartedSession();
        when(userService.requireUser(1L)).thenReturn(developer);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        BookingResponse response = sessionService.markAttended(1L, 50L);

        assertThat(response.status()).isEqualTo(BookingStatus.ATTENDED);
    }

    @Test
    void markNoShow_recordsNoShow() {
        Booking booking = bookingInStartedSession();
        when(userService.requireUser(1L)).thenReturn(developer);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        BookingResponse response = sessionService.markNoShow(1L, 50L);

        assertThat(response.status()).isEqualTo(BookingStatus.NO_SHOW);
    }

    @Test
    void markAttended_rejectsSessionThatHasNotStarted() {
        Booking booking = TestData.booking(50L, session, tester);
        when(userService.requireUser(1L)).thenReturn(developer);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> sessionService.markAttended(1L, 50L));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.BOOKED);
    }

    @Test
    void markAttended_rejectsBookingThatIsAlreadyMarked() {
        Booking booking = bookingInStartedSession();
        booking.markNoShow();
        when(userService.requireUser(1L)).thenReturn(developer);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        assertThrows(InvalidBookingStateException.class, () -> sessionService.markAttended(1L, 50L));
    }

    @Test
    void markAttended_rejectsDeveloperWhoDoesNotOwnTheGame() {
        Booking booking = bookingInStartedSession();
        when(userService.requireUser(2L)).thenReturn(otherDeveloper);
        when(bookingRepository.findById(50L)).thenReturn(Optional.of(booking));

        assertThrows(UnauthorizedActionException.class, () -> sessionService.markAttended(2L, 50L));
    }

    @Test
    void findAttendedBookings_asksForAttendedBookingsOfThePlaytest() {
        Booking attended = bookingInStartedSession();
        attended.markAttended();
        when(bookingRepository.findBySessionPlaytestIdAndStatus(30L, BookingStatus.ATTENDED))
                .thenReturn(List.of(attended));

        assertThat(sessionService.findAttendedBookings(30L)).containsExactly(attended);
    }

    // --- attendance summary ---

    @Test
    void getAttendance_countsAttendedAndMissedSessionsPerTester() {
        // Arrange: tester 3 attended twice and missed once, tester 4 attended once
        PlaytestSession earlier = TestData.session(44L, playtest, TestData.NOW.minusDays(1), 60, 3);
        Booking a = bookingInStartedSession();
        a.markAttended();
        Booking b = TestData.booking(51L, earlier, tester);
        b.markAttended();
        Booking c = TestData.booking(52L, earlier, tester);
        c.markNoShow();
        Booking d = TestData.booking(53L, earlier, otherTester);
        d.markAttended();
        User finance = TestData.user(6L, Role.FINANCE);
        when(userService.requireUser(6L)).thenReturn(finance);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);
        when(bookingRepository.findBySessionPlaytestIdAndStatusIn(eq(30L), anyCollection()))
                .thenReturn(List.of(a, b, c, d));

        // Act
        List<AttendanceResponse> attendance = sessionService.getAttendance(6L, 30L);

        // Assert
        assertThat(attendance).containsExactly(
                new AttendanceResponse(3L, "User 3", 2, 1),
                new AttendanceResponse(4L, "User 4", 1, 0));
    }

    @Test
    void getAttendance_rejectsTester() {
        when(userService.requireUser(3L)).thenReturn(tester);
        when(playtestService.requirePlaytest(30L)).thenReturn(playtest);

        assertThrows(UnauthorizedActionException.class, () -> sessionService.getAttendance(3L, 30L));
    }
}

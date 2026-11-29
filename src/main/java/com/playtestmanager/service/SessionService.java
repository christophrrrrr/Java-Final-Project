package com.playtestmanager.service;

import com.playtestmanager.dto.AttendanceResponse;
import com.playtestmanager.dto.BookingResponse;
import com.playtestmanager.dto.SessionRequest;
import com.playtestmanager.dto.SessionResponse;
import com.playtestmanager.exception.InvalidBookingStateException;
import com.playtestmanager.exception.InvalidDateRangeException;
import com.playtestmanager.exception.InvalidPlaytestStateException;
import com.playtestmanager.exception.PlatformMismatchException;
import com.playtestmanager.exception.PlaytestClosedException;
import com.playtestmanager.exception.ResourceNotFoundException;
import com.playtestmanager.exception.SessionConflictException;
import com.playtestmanager.exception.SessionFullException;
import com.playtestmanager.exception.UnauthorizedActionException;
import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BookingStatus;
import com.playtestmanager.model.Playtest;
import com.playtestmanager.model.PlaytestSession;
import com.playtestmanager.model.Role;
import com.playtestmanager.model.User;
import com.playtestmanager.repository.BookingRepository;
import com.playtestmanager.repository.PlaytestSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Playtest sessions and bookings.
 *
 * <p>Rules:
 * <ul>
 *   <li>only the developer who owns the game creates sessions, and only while the playtest is not closed</li>
 *   <li>a session starts in the future and on a day within the playtest's start and end date</li>
 *   <li>only testers book, only sessions of an OPEN playtest that have not started yet</li>
 *   <li>a tester cannot book two sessions that overlap ({@link SessionConflictException}); touching is fine</li>
 *   <li>a full session cannot be booked ({@link SessionFullException})</li>
 *   <li>the tester's platform must match the session's ({@link PlatformMismatchException})</li>
 *   <li>a tester cancels only their own booking, and only before the session starts</li>
 *   <li>the game's developer marks a booking ATTENDED or NO_SHOW, once the session has started</li>
 *   <li>attendance per tester is visible to the game's developer and to finance</li>
 * </ul>
 * Every new booking sends a (mock) reminder through {@link NotificationService}.
 */
@Service
@Transactional
public class SessionService {

    private final PlaytestSessionRepository sessionRepository;
    private final BookingRepository bookingRepository;
    private final PlaytestService playtestService;
    private final UserService userService;
    private final NotificationService notificationService;
    private final Clock clock;

    public SessionService(PlaytestSessionRepository sessionRepository, BookingRepository bookingRepository,
                          PlaytestService playtestService, UserService userService,
                          NotificationService notificationService, Clock clock) {
        this.sessionRepository = sessionRepository;
        this.bookingRepository = bookingRepository;
        this.playtestService = playtestService;
        this.userService = userService;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    // --- sessions (developer) ---

    public SessionResponse createSession(Long userId, Long playtestId, SessionRequest request) {
        User user = userService.requireUser(userId);
        Playtest playtest = playtestService.requirePlaytest(playtestId);
        requireOwner(user, playtest, "Only the developer who owns this game can add sessions");
        if (playtest.isClosed()) {
            throw new PlaytestClosedException(playtestId);
        }
        if (!request.startTime().isAfter(now())) {
            throw new InvalidDateRangeException("A session must start in the future");
        }
        LocalDate day = request.startTime().toLocalDate();
        if (day.isBefore(playtest.getStartDate()) || day.isAfter(playtest.getEndDate())) {
            throw new InvalidDateRangeException("A session must take place between " + playtest.getStartDate()
                    + " and " + playtest.getEndDate());
        }
        PlaytestSession session = new PlaytestSession(playtest, request.startTime(), request.durationMinutes(),
                request.capacity(), request.platform());
        return SessionResponse.from(sessionRepository.save(session), 0);
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(Long playtestId) {
        playtestService.requirePlaytest(playtestId);
        return sessionRepository.findByPlaytestIdOrderByStartTime(playtestId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SessionResponse getSession(Long sessionId) {
        return toResponse(requireSession(sessionId));
    }

    // --- bookings (tester) ---

    public BookingResponse bookSession(Long userId, Long sessionId) {
        User tester = userService.requireUser(userId);
        if (!tester.hasRole(Role.TESTER)) {
            throw new UnauthorizedActionException("Only testers can book sessions");
        }
        PlaytestSession session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", sessionId));
        Playtest playtest = session.getPlaytest();
        if (playtest.isClosed()) {
            throw new PlaytestClosedException(playtest.getId());
        }
        if (!playtest.isOpen()) {
            throw new InvalidPlaytestStateException("Playtest " + playtest.getId() + " is not open for bookings yet");
        }
        if (!session.isScheduled() || session.hasStartedAt(now())) {
            throw new InvalidBookingStateException("Session " + sessionId + " has already started or is over");
        }
        if (session.getPlatform() != tester.getPlatform()) {
            throw new PlatformMismatchException(session.getPlatform(), tester.getPlatform());
        }
        for (Booking existing : bookingRepository.findByTesterIdAndStatus(tester.getId(), BookingStatus.BOOKED)) {
            if (existing.getSession().overlaps(session)) {
                throw new SessionConflictException(sessionId, existing.getSession().getId());
            }
        }
        if (placesTaken(session) >= session.getCapacity()) {
            throw new SessionFullException(sessionId);
        }
        Booking booking = bookingRepository.save(new Booking(session, tester, now()));
        notificationService.sendBookingReminder(booking);
        return BookingResponse.from(booking);
    }

    public BookingResponse cancelBooking(Long userId, Long bookingId) {
        User user = userService.requireUser(userId);
        Booking booking = requireBooking(bookingId);
        if (!booking.belongsTo(user)) {
            throw new UnauthorizedActionException("You can only cancel your own bookings");
        }
        requireBooked(booking);
        if (booking.getSession().hasStartedAt(now())) {
            throw new InvalidBookingStateException("A booking cannot be cancelled after the session has started");
        }
        booking.cancel();
        return BookingResponse.from(booking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listMyBookings(Long userId) {
        User user = userService.requireUser(userId);
        return bookingRepository.findByTesterIdOrderBySessionStartTime(user.getId()).stream()
                .map(BookingResponse::from)
                .toList();
    }

    // --- attendance (developer) ---

    public BookingResponse markAttended(Long userId, Long bookingId) {
        Booking booking = requireBookingToMark(userId, bookingId);
        booking.markAttended();
        return BookingResponse.from(booking);
    }

    public BookingResponse markNoShow(Long userId, Long bookingId) {
        Booking booking = requireBookingToMark(userId, bookingId);
        booking.markNoShow();
        return BookingResponse.from(booking);
    }

    /** The bookings of a session, for the developer who owns the game. */
    @Transactional(readOnly = true)
    public List<BookingResponse> listSessionBookings(Long userId, Long sessionId) {
        User user = userService.requireUser(userId);
        PlaytestSession session = requireSession(sessionId);
        requireOwner(user, session.getPlaytest(), "Only the developer who owns this game can see who booked");
        return bookingRepository.findBySessionIdOrderByBookedAt(sessionId).stream()
                .map(BookingResponse::from)
                .toList();
    }

    /**
     * Per tester: how many sessions of the playtest they attended and missed, in order of first booking.
     * Visible to the developer who owns the game and to finance (who pays the rewards).
     */
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendance(Long userId, Long playtestId) {
        User user = userService.requireUser(userId);
        Playtest playtest = playtestService.requirePlaytest(playtestId);
        if (!user.hasRole(Role.FINANCE)) {
            requireOwner(user, playtest, "Only the game's developer or finance can see attendance");
        }
        Map<Long, AttendanceResponse> perTester = new LinkedHashMap<>();
        List<Booking> recorded = bookingRepository.findBySessionPlaytestIdAndStatusIn(playtestId,
                EnumSet.of(BookingStatus.ATTENDED, BookingStatus.NO_SHOW));
        for (Booking booking : recorded) {
            User tester = booking.getTester();
            AttendanceResponse old = perTester.getOrDefault(tester.getId(),
                    new AttendanceResponse(tester.getId(), tester.getDisplayName(), 0, 0));
            boolean attended = booking.getStatus() == BookingStatus.ATTENDED;
            perTester.put(tester.getId(), new AttendanceResponse(old.testerId(), old.testerName(),
                    old.attended() + (attended ? 1 : 0), old.noShows() + (attended ? 0 : 1)));
        }
        return List.copyOf(perTester.values());
    }

    /**
     * For other areas (rewards): the bookings marked ATTENDED in any session of the playtest,
     * i.e. one entry per session a tester actually played.
     */
    @Transactional(readOnly = true)
    public List<Booking> findAttendedBookings(Long playtestId) {
        return bookingRepository.findBySessionPlaytestIdAndStatus(playtestId, BookingStatus.ATTENDED);
    }

    // --- helpers ---

    private Booking requireBookingToMark(Long userId, Long bookingId) {
        User user = userService.requireUser(userId);
        Booking booking = requireBooking(bookingId);
        requireOwner(user, booking.getSession().getPlaytest(),
                "Only the developer who owns this game can record attendance");
        requireBooked(booking);
        if (!booking.getSession().hasStartedAt(now())) {
            throw new InvalidBookingStateException("Attendance can only be recorded once the session has started");
        }
        return booking;
    }

    private void requireOwner(User user, Playtest playtest, String message) {
        if (!playtest.getBuild().getGame().isOwnedBy(user)) {
            throw new UnauthorizedActionException(message);
        }
    }

    private void requireBooked(Booking booking) {
        if (!booking.isBooked()) {
            throw new InvalidBookingStateException("Booking " + booking.getId() + " is already "
                    + booking.getStatus());
        }
    }

    private PlaytestSession requireSession(Long sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session", sessionId));
    }

    private Booking requireBooking(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
    }

    private long placesTaken(PlaytestSession session) {
        return bookingRepository.countBySessionIdAndStatusNot(session.getId(), BookingStatus.CANCELLED);
    }

    private SessionResponse toResponse(PlaytestSession session) {
        return SessionResponse.from(session, placesTaken(session));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

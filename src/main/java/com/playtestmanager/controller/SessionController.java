package com.playtestmanager.controller;

import com.playtestmanager.dto.AttendanceResponse;
import com.playtestmanager.dto.BookingResponse;
import com.playtestmanager.dto.SessionRequest;
import com.playtestmanager.dto.SessionResponse;
import com.playtestmanager.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/playtests/{playtestId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse createSession(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                         @PathVariable Long playtestId,
                                         @Valid @RequestBody SessionRequest request) {
        return sessionService.createSession(userId, playtestId, request);
    }

    @GetMapping("/playtests/{playtestId}/sessions")
    public List<SessionResponse> listSessions(@PathVariable Long playtestId) {
        return sessionService.listSessions(playtestId);
    }

    /** Attended and missed sessions per tester: for the game's developer and finance. */
    @GetMapping("/playtests/{playtestId}/attendance")
    public List<AttendanceResponse> getAttendance(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                                  @PathVariable Long playtestId) {
        return sessionService.getAttendance(userId, playtestId);
    }

    @GetMapping("/sessions/{sessionId}")
    public SessionResponse getSession(@PathVariable Long sessionId) {
        return sessionService.getSession(sessionId);
    }

    @PostMapping("/sessions/{sessionId}/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse bookSession(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                       @PathVariable Long sessionId) {
        return sessionService.bookSession(userId, sessionId);
    }

    /** Who booked a session: only for the developer who owns the game. */
    @GetMapping("/sessions/{sessionId}/bookings")
    public List<BookingResponse> listSessionBookings(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                                     @PathVariable Long sessionId) {
        return sessionService.listSessionBookings(userId, sessionId);
    }

    /** The caller's own bookings. */
    @GetMapping("/bookings")
    public List<BookingResponse> listMyBookings(@RequestHeader(ApiHeaders.USER_ID) Long userId) {
        return sessionService.listMyBookings(userId);
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    public BookingResponse cancelBooking(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                         @PathVariable Long bookingId) {
        return sessionService.cancelBooking(userId, bookingId);
    }

    @PostMapping("/bookings/{bookingId}/attended")
    public BookingResponse markAttended(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                        @PathVariable Long bookingId) {
        return sessionService.markAttended(userId, bookingId);
    }

    @PostMapping("/bookings/{bookingId}/no-show")
    public BookingResponse markNoShow(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                      @PathVariable Long bookingId) {
        return sessionService.markNoShow(userId, bookingId);
    }
}

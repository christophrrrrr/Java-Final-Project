package com.playtestmanager.repository;

import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** Places taken in a session: every booking that is not cancelled. */
    long countBySessionIdAndStatusNot(Long sessionId, BookingStatus status);

    List<Booking> findBySessionIdOrderByBookedAt(Long sessionId);

    List<Booking> findByTesterIdOrderBySessionStartTime(Long testerId);

    /** A tester's bookings with one status, e.g. the BOOKED ones for the overlap check. */
    List<Booking> findByTesterIdAndStatus(Long testerId, BookingStatus status);

    /**
     * Bookings with one status across all sessions of a playtest. For rewards (area D):
     * {@code findBySessionPlaytestIdAndStatus(playtestId, BookingStatus.ATTENDED)} lists who actually played.
     */
    List<Booking> findBySessionPlaytestIdAndStatus(Long playtestId, BookingStatus status);

    /** Bookings of a playtest with any of the given statuses, e.g. ATTENDED and NO_SHOW for the attendance list. */
    List<Booking> findBySessionPlaytestIdAndStatusIn(Long playtestId, Collection<BookingStatus> statuses);

    /** How many sessions of a playtest one tester attended, e.g. for a flat reward per attended session. */
    long countBySessionPlaytestIdAndTesterIdAndStatus(Long playtestId, Long testerId, BookingStatus status);
}

package com.playtestmanager.dto;

import com.playtestmanager.model.Booking;
import com.playtestmanager.model.BookingStatus;
import com.playtestmanager.model.PlaytestSession;

import java.time.LocalDateTime;

public record BookingResponse(
        Long id,
        Long sessionId,
        Long playtestId,
        Long testerId,
        String testerName,
        LocalDateTime sessionStart,
        LocalDateTime sessionEnd,
        BookingStatus status,
        LocalDateTime bookedAt) {

    public static BookingResponse from(Booking booking) {
        PlaytestSession session = booking.getSession();
        return new BookingResponse(booking.getId(), session.getId(), session.getPlaytest().getId(),
                booking.getTester().getId(), booking.getTester().getDisplayName(), session.getStartTime(),
                session.endTime(), booking.getStatus(), booking.getBookedAt());
    }
}

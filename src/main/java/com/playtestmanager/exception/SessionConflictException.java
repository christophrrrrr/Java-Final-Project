package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A tester tries to book a session that overlaps one they already booked. */
public class SessionConflictException extends PlaytestException {

    public SessionConflictException(Long sessionId, Long otherSessionId) {
        super(sessionId.equals(otherSessionId)
                ? "You already booked session " + sessionId
                : "Session " + sessionId + " overlaps session " + otherSessionId + " that you already booked",
                HttpStatus.CONFLICT);
    }
}

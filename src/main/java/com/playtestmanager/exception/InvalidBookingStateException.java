package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The action does not fit the booking or session right now, e.g. cancelling after the session started. */
public class InvalidBookingStateException extends PlaytestException {

    public InvalidBookingStateException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

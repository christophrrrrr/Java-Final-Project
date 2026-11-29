package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** Every place in the session is taken. */
public class SessionFullException extends PlaytestException {

    public SessionFullException(Long sessionId) {
        super("Session " + sessionId + " is already full", HttpStatus.CONFLICT);
    }
}

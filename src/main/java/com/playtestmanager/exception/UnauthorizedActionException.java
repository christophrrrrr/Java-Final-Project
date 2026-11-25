package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A user tries something their role or ownership does not allow. Usable by every area. */
public class UnauthorizedActionException extends PlaytestException {

    public UnauthorizedActionException(String message) {
        super(message, HttpStatus.FORBIDDEN);
    }
}

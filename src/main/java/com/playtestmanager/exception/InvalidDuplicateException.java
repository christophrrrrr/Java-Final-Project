package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A bug cannot be marked as a duplicate of the report given, e.g. a newer one or one from another playtest. */
public class InvalidDuplicateException extends PlaytestException {

    public InvalidDuplicateException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The action does not fit the playtest's current status, e.g. adding a feature after it was opened. */
public class InvalidPlaytestStateException extends PlaytestException {

    public InvalidPlaytestStateException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

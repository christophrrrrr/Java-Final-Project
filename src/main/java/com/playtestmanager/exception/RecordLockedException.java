package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** Someone else is triaging this report right now (409). */
public class RecordLockedException extends PlaytestException {

    public RecordLockedException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

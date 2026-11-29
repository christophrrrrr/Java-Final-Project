package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The action does not fit the report's current status, e.g. changing the severity of a verified bug. */
public class InvalidReportStateException extends PlaytestException {

    public InvalidReportStateException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

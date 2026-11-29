package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** An end date that lies before its start date. */
public class InvalidDateRangeException extends PlaytestException {

    public InvalidDateRangeException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}

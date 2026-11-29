package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The action does not fit the payout's status, e.g. paying a payout that was not approved yet. */
public class InvalidPayoutStateException extends PlaytestException {

    public InvalidPayoutStateException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

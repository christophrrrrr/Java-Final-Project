package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A bug report that cannot be paid: not confirmed yet, a duplicate, rejected, or already has a payout. */
public class ReportNotEligibleException extends PlaytestException {

    public ReportNotEligibleException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}

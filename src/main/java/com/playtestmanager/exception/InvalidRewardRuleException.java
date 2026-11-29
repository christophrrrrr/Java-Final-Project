package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A reward rule with an amount that makes no sense, e.g. a negative bounty, or a missing amount. */
public class InvalidRewardRuleException extends PlaytestException {

    public InvalidRewardRuleException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}

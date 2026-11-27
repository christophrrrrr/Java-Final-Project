package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The reward request itself makes no sense, e.g. paying a reward to someone who is not a tester. */
public class InvalidRewardException extends PlaytestException {

    public InvalidRewardException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}

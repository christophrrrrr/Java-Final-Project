package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A wallet does not have enough tokens, e.g. a developer opening a playtest or a tester cashing out. */
public class InsufficientTokensException extends PlaytestException {

    public InsufficientTokensException(long needed, long balance) {
        super("Not enough tokens: this needs " + needed + " but the wallet has " + balance,
                HttpStatus.UNPROCESSABLE_ENTITY);
    }
}

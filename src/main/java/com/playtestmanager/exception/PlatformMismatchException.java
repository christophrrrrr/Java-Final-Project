package com.playtestmanager.exception;

import com.playtestmanager.model.Platform;
import org.springframework.http.HttpStatus;

/** The tester plays on a different platform than the session needs (or has not set one). */
public class PlatformMismatchException extends PlaytestException {

    public PlatformMismatchException(Platform required, Platform actual) {
        super("This session needs a " + required + " tester, but your platform is "
                + (actual == null ? "not set" : actual.toString()), HttpStatus.CONFLICT);
    }
}

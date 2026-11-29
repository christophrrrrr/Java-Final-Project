package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The playtest is closed, so it cannot be changed or used for new sessions and reports. */
public class PlaytestClosedException extends PlaytestException {

    public PlaytestClosedException(Long playtestId) {
        super("Playtest " + playtestId + " is closed", HttpStatus.CONFLICT);
    }
}

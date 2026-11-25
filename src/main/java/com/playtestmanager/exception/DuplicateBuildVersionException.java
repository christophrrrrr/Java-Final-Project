package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** The game already has a build with this version number. */
public class DuplicateBuildVersionException extends PlaytestException {

    public DuplicateBuildVersionException(String version) {
        super("This game already has a build with version " + version, HttpStatus.CONFLICT);
    }
}

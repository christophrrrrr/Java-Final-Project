package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** No record with the requested id, e.g. "Game 7 not found". Usable by every area. */
public class ResourceNotFoundException extends PlaytestException {

    public ResourceNotFoundException(String resource, Long id) {
        super(resource + " " + id + " not found", HttpStatus.NOT_FOUND);
    }
}

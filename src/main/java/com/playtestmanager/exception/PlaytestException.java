package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class for every business-rule exception in the project.
 *
 * <p>Each subclass picks its own HTTP status, for example:
 * <pre>
 * public class SessionFullException extends PlaytestException {
 *     public SessionFullException(String sessionId) {
 *         super("Session " + sessionId + " is already full", HttpStatus.CONFLICT);
 *     }
 * }
 * </pre>
 */
public abstract class PlaytestException extends RuntimeException {

    private final HttpStatus status;

    protected PlaytestException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}

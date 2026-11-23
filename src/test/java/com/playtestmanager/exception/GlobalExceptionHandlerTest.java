package com.playtestmanager.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    /** Test-only subclass, because PlaytestException is abstract. */
    private static class SampleConflictException extends PlaytestException {
        SampleConflictException() {
            super("Session is already full", HttpStatus.CONFLICT);
        }
    }

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handlePlaytestException_usesStatusAndMessageFromException() {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/bookings");

        // Act
        ResponseEntity<ErrorResponse> response =
                handler.handlePlaytestException(new SampleConflictException(), request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(409);
        assertThat(response.getBody().message()).isEqualTo("Session is already full");
        assertThat(response.getBody().path()).isEqualTo("/api/bookings");
    }

    @Test
    void handleUnexpected_hidesInternalDetailsFromUser() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/games");

        ResponseEntity<ErrorResponse> response =
                handler.handleUnexpected(new IllegalStateException("SQL error at table GAME"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).doesNotContain("SQL");
    }
}

package com.playtestmanager.controller;

/**
 * Until we have a login (area E), the caller says who they are with this header,
 * e.g. {@code X-User-Id: 1}. The services check what that user is allowed to do.
 */
public final class ApiHeaders {

    public static final String USER_ID = "X-User-Id";

    private ApiHeaders() {
    }
}

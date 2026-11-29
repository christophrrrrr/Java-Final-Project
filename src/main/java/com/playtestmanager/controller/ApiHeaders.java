package com.playtestmanager.controller;

/**
 * The caller says who they are with this header, e.g. {@code X-User-Id: 1}. The services check what that user's
 * role allows. There is no password login on purpose, see docs/report/area-e-users-lock-audit.md.
 */
public final class ApiHeaders {

    public static final String USER_ID = "X-User-Id";

    private ApiHeaders() {
    }
}

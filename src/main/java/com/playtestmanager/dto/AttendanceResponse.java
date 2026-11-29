package com.playtestmanager.dto;

/** How often one tester came to the sessions of a playtest. {@code attended} is what a per-session reward uses. */
public record AttendanceResponse(
        Long testerId,
        String testerName,
        long attended,
        long noShows) {
}

package com.playtestmanager.model;

/**
 * State of a tester's booking. BOOKED is the only one that can change.
 * ATTENDED is what the reward rules can use to pay testers per session they actually played.
 */
public enum BookingStatus {
    BOOKED, CANCELLED, ATTENDED, NO_SHOW
}

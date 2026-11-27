package com.playtestmanager.model;

/**
 * DRAFT: the developer is still adding features, no tokens have moved yet.
 * OPEN: the features are paid for, testers can book sessions and report bugs.
 * CLOSED: finished; tokens that were not paid out went back to the developer.
 */
public enum PlaytestStatus {
    DRAFT, OPEN, CLOSED
}

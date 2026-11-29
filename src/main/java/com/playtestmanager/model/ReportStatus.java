package com.playtestmanager.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Triage workflow of a report:
 * <pre>
 * NEW -> IN_TRIAGE -> VERIFIED -> FIXED -> CLOSED
 *                  -> DUPLICATE
 *                  -> REJECTED
 *                  -> NEEDS_INFO -> IN_TRIAGE
 * </pre>
 * DUPLICATE, REJECTED and CLOSED are final. They cannot lead to CLOSED or back, because payouts pay
 * CLOSED bugs and a duplicate or rejected report must never earn a reward.
 */
public enum ReportStatus {
    NEW, IN_TRIAGE, VERIFIED, DUPLICATE, REJECTED, NEEDS_INFO, FIXED, CLOSED;

    /** The statuses a report in this status may move to next. Empty for a final status. */
    public Set<ReportStatus> nextStatuses() {
        return switch (this) {
            case NEW -> EnumSet.of(IN_TRIAGE);
            case IN_TRIAGE -> EnumSet.of(VERIFIED, DUPLICATE, REJECTED, NEEDS_INFO);
            case NEEDS_INFO -> EnumSet.of(IN_TRIAGE);
            case VERIFIED -> EnumSet.of(FIXED);
            case FIXED -> EnumSet.of(CLOSED);
            case DUPLICATE, REJECTED, CLOSED -> EnumSet.noneOf(ReportStatus.class);
        };
    }

    public boolean canMoveTo(ReportStatus next) {
        return nextStatuses().contains(next);
    }

    public boolean isFinal() {
        return nextStatuses().isEmpty();
    }
}

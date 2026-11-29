package com.playtestmanager.exception;

import com.playtestmanager.model.ReportStatus;
import org.springframework.http.HttpStatus;

/** A report status change that the triage workflow does not allow, e.g. NEW -> CLOSED. */
public class InvalidStatusTransitionException extends PlaytestException {

    public InvalidStatusTransitionException(ReportStatus from, ReportStatus to) {
        super("A report cannot go from " + from + " to " + to + (from.isFinal()
                ? ", " + from + " is final" : ", allowed next: " + from.nextStatuses()), HttpStatus.CONFLICT);
    }
}

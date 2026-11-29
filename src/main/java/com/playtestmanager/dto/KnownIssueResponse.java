package com.playtestmanager.dto;

import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.Severity;

/** One line of a build's known-issues list: only the title and severity, no tester or steps. */
public record KnownIssueResponse(String title, Severity severity) {

    public static KnownIssueResponse from(BugReport bug) {
        return new KnownIssueResponse(bug.getTitle(), bug.getSeverity());
    }
}

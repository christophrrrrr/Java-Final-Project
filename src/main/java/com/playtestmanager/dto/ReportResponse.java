package com.playtestmanager.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.playtestmanager.model.BugReport;
import com.playtestmanager.model.FeedbackReport;
import com.playtestmanager.model.Report;
import com.playtestmanager.model.ReportStatus;
import com.playtestmanager.model.Severity;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * A bug or feedback report. {@code type} says which; the fields of the other type are left out of the JSON.
 * {@code nextStatuses} shows where the triage workflow can go from here.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReportResponse(
        Long id,
        String type,
        Long playtestId,
        Long authorId,
        String authorName,
        ReportStatus status,
        Set<ReportStatus> nextStatuses,
        LocalDateTime submittedAt,
        // bug
        Long featureId,
        String title,
        Severity severity,
        String stepsToReproduce,
        String expectedResult,
        String actualResult,
        Long duplicateOfId,
        // feedback
        Integer funRating,
        Integer difficultyRating,
        String comments) {

    public static ReportResponse from(Report report) {
        if (report instanceof BugReport bug) {
            return new ReportResponse(bug.getId(), bug.getType(), bug.getPlaytest().getId(), bug.getAuthor().getId(),
                    bug.getAuthor().getDisplayName(), bug.getStatus(), bug.getStatus().nextStatuses(),
                    bug.getSubmittedAt(), bug.getFeature() == null ? null : bug.getFeature().getId(), bug.getTitle(),
                    bug.getSeverity(), bug.getStepsToReproduce(), bug.getExpectedResult(), bug.getActualResult(),
                    bug.getDuplicateOf() == null ? null : bug.getDuplicateOf().getId(), null, null, null);
        }
        FeedbackReport feedback = (FeedbackReport) report;
        return new ReportResponse(feedback.getId(), feedback.getType(), feedback.getPlaytest().getId(),
                feedback.getAuthor().getId(), feedback.getAuthor().getDisplayName(), feedback.getStatus(),
                feedback.getStatus().nextStatuses(), feedback.getSubmittedAt(), null, null, null, null, null, null,
                null, feedback.getFunRating(), feedback.getDifficultyRating(), feedback.getComments());
    }
}

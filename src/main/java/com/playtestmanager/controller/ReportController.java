package com.playtestmanager.controller;

import com.playtestmanager.dto.BugReportRequest;
import com.playtestmanager.dto.DuplicateRequest;
import com.playtestmanager.dto.FeedbackReportRequest;
import com.playtestmanager.dto.KnownIssueResponse;
import com.playtestmanager.dto.ReportResponse;
import com.playtestmanager.dto.SeverityRequest;
import com.playtestmanager.dto.StatusChangeRequest;
import com.playtestmanager.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/playtests/{playtestId}/bug-reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportResponse submitBugReport(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                          @PathVariable Long playtestId,
                                          @Valid @RequestBody BugReportRequest request) {
        return reportService.submitBugReport(userId, playtestId, request);
    }

    @PostMapping("/playtests/{playtestId}/feedback-reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportResponse submitFeedbackReport(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                               @PathVariable Long playtestId,
                                               @Valid @RequestBody FeedbackReportRequest request) {
        return reportService.submitFeedbackReport(userId, playtestId, request);
    }

    /** The playtest's reports that the caller may see. */
    @GetMapping("/playtests/{playtestId}/reports")
    public List<ReportResponse> listReports(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                            @PathVariable Long playtestId) {
        return reportService.listReports(userId, playtestId);
    }

    @GetMapping("/reports/{reportId}")
    public ReportResponse getReport(@RequestHeader(ApiHeaders.USER_ID) Long userId, @PathVariable Long reportId) {
        return reportService.getReport(userId, reportId);
    }

    /** One step in the triage workflow, e.g. {"status":"IN_TRIAGE"}. */
    @PostMapping("/reports/{reportId}/status")
    public ReportResponse changeStatus(@RequestHeader(ApiHeaders.USER_ID) Long userId, @PathVariable Long reportId,
                                       @Valid @RequestBody StatusChangeRequest request) {
        return reportService.changeStatus(userId, reportId, request.status());
    }

    @PostMapping("/bug-reports/{bugReportId}/duplicate")
    public ReportResponse markDuplicate(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                        @PathVariable Long bugReportId,
                                        @Valid @RequestBody DuplicateRequest request) {
        return reportService.markDuplicate(userId, bugReportId, request.originalId());
    }

    @PutMapping("/bug-reports/{bugReportId}/severity")
    public ReportResponse changeSeverity(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                         @PathVariable Long bugReportId,
                                         @Valid @RequestBody SeverityRequest request) {
        return reportService.changeSeverity(userId, bugReportId, request.severity());
    }

    /** Verified bugs of a build, title and severity only. */
    @GetMapping("/builds/{buildId}/known-issues")
    public List<KnownIssueResponse> listKnownIssues(@PathVariable Long buildId) {
        return reportService.listKnownIssues(buildId);
    }
}

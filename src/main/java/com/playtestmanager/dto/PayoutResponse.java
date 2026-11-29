package com.playtestmanager.dto;

import com.playtestmanager.model.Payout;
import com.playtestmanager.model.PayoutStatus;

import java.time.LocalDateTime;

public record PayoutResponse(
        Long id,
        Long bugReportId,
        Long testerId,
        Long featureId,
        Long playtestId,
        long tokens,
        PayoutStatus status,
        LocalDateTime createdAt,
        LocalDateTime paidAt) {

    public static PayoutResponse from(Payout payout) {
        return new PayoutResponse(payout.getId(), payout.getBugReport().getId(), payout.getTester().getId(),
                payout.getFeature().getId(), payout.getFeature().getPlaytest().getId(), payout.getTokens(),
                payout.getStatus(), payout.getCreatedAt(), payout.getPaidAt());
    }
}

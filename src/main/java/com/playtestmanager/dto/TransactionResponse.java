package com.playtestmanager.dto;

import com.playtestmanager.model.TokenTransaction;
import com.playtestmanager.model.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        TransactionType type,
        long tokens,
        Long fromUserId,
        Long toUserId,
        Long playtestId,
        Long featureId,
        BigDecimal euroAmount,
        String note,
        LocalDateTime createdAt) {

    public static TransactionResponse from(TokenTransaction t) {
        return new TransactionResponse(t.getId(), t.getType(), t.getTokens(),
                t.getFromUser() == null ? null : t.getFromUser().getId(),
                t.getToUser() == null ? null : t.getToUser().getId(),
                t.getPlaytest() == null ? null : t.getPlaytest().getId(),
                t.getFeature() == null ? null : t.getFeature().getId(),
                t.getEuroAmount(), t.getNote(), t.getCreatedAt());
    }
}

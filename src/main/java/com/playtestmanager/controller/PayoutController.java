package com.playtestmanager.controller;

import com.playtestmanager.dto.PayoutResponse;
import com.playtestmanager.dto.RewardRuleRequest;
import com.playtestmanager.dto.RewardRuleResponse;
import com.playtestmanager.dto.TokenOverviewResponse;
import com.playtestmanager.service.PayoutService;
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

/** Reward rules, payouts and the token overview of a playtest. */
@RestController
@RequestMapping("/api")
public class PayoutController {

    private final PayoutService payoutService;

    public PayoutController(PayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @GetMapping("/playtests/{playtestId}/reward-rule")
    public RewardRuleResponse getRewardRule(@PathVariable Long playtestId) {
        return payoutService.getRewardRule(playtestId);
    }

    @PutMapping("/playtests/{playtestId}/reward-rule")
    public RewardRuleResponse setRewardRule(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                            @PathVariable Long playtestId,
                                            @Valid @RequestBody RewardRuleRequest request) {
        return payoutService.setRewardRule(userId, playtestId, request);
    }

    @PostMapping("/bug-reports/{bugReportId}/payout")
    @ResponseStatus(HttpStatus.CREATED)
    public PayoutResponse createPayout(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                       @PathVariable Long bugReportId) {
        return payoutService.createPayout(userId, bugReportId);
    }

    @PostMapping("/payouts/{payoutId}/approve")
    public PayoutResponse approvePayout(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                        @PathVariable Long payoutId) {
        return payoutService.approvePayout(userId, payoutId);
    }

    @PostMapping("/payouts/{payoutId}/pay")
    public PayoutResponse payPayout(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                    @PathVariable Long payoutId) {
        return payoutService.payPayout(userId, payoutId);
    }

    @GetMapping("/playtests/{playtestId}/payouts")
    public List<PayoutResponse> listPayouts(@PathVariable Long playtestId) {
        return payoutService.listPayouts(playtestId);
    }

    @GetMapping("/playtests/{playtestId}/token-overview")
    public TokenOverviewResponse getTokenOverview(@PathVariable Long playtestId) {
        return payoutService.getTokenOverview(playtestId);
    }
}

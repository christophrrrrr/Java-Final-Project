package com.playtestmanager.controller;

import com.playtestmanager.dto.RewardRequest;
import com.playtestmanager.dto.TokenAmountRequest;
import com.playtestmanager.dto.TransactionResponse;
import com.playtestmanager.dto.WalletResponse;
import com.playtestmanager.service.TokenLedgerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Wallets and the token ledger. "My wallet" is the wallet of the user in the X-User-Id header. */
@RestController
@RequestMapping("/api")
public class TokenController {

    private final TokenLedgerService tokenLedgerService;

    public TokenController(TokenLedgerService tokenLedgerService) {
        this.tokenLedgerService = tokenLedgerService;
    }

    @GetMapping("/wallet")
    public WalletResponse getWallet(@RequestHeader(ApiHeaders.USER_ID) Long userId) {
        return tokenLedgerService.getWallet(userId);
    }

    @GetMapping("/wallet/transactions")
    public List<TransactionResponse> getHistory(@RequestHeader(ApiHeaders.USER_ID) Long userId) {
        return tokenLedgerService.getHistory(userId);
    }

    @PostMapping("/wallet/purchases")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse buyTokens(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                         @Valid @RequestBody TokenAmountRequest request) {
        return tokenLedgerService.buyTokens(userId, request.tokens());
    }

    @PostMapping("/wallet/cash-outs")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse cashOut(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                       @Valid @RequestBody TokenAmountRequest request) {
        return tokenLedgerService.cashOut(userId, request.tokens());
    }

    @PostMapping("/features/{featureId}/rewards")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse payReward(@RequestHeader(ApiHeaders.USER_ID) Long userId,
                                         @PathVariable Long featureId,
                                         @Valid @RequestBody RewardRequest request) {
        return tokenLedgerService.payReward(userId, featureId, request);
    }
}

package com.playtestmanager.dto;

import java.math.BigDecimal;

/** {@code euroValue} is what the balance would be worth at the fixed (simulated) token price. */
public record WalletResponse(Long userId, long balance, BigDecimal euroValue) {
}

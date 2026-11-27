package com.playtestmanager.model;

/**
 * A reward in tokens that a tester earned for one confirmed bug, waiting for finance to approve it.
 *
 * <p>TODO (area D): fields, JPA mapping and the PENDING -> APPROVED -> PAID workflow. When finance approves,
 * call TokenLedgerService.payReward, which moves the tokens out of the bug's {@link TestFeature} pot.
 */
public class Payout {
}

package com.playtestmanager.model;

/**
 * How many tokens a tester earns for a bug (Strategy pattern), e.g. a fixed amount per session or a
 * bounty per severity. Tokens are whole numbers (long); TokenLedgerService converts them to euros.
 *
 * <p>TODO (team): fields, JPA mapping (@Entity, @Id) and relationships.
 */
public interface RewardRule {
}

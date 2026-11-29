package com.playtestmanager.model;

/**
 * Every way tokens can move. "Outside" means simulated euros, "pot" means the tokens held for a playtest.
 * <ul>
 *   <li>PURCHASE: outside to developer (the developer buys tokens)</li>
 *   <li>FUND_PLAYTEST: developer to pot (paying for the features to test)</li>
 *   <li>REWARD: pot to tester (for a confirmed bug)</li>
 *   <li>REFUND: pot to developer (what was left when the playtest closed)</li>
 *   <li>CASH_OUT: tester to outside (the tester swaps tokens for euros)</li>
 * </ul>
 */
public enum TransactionType {
    PURCHASE, FUND_PLAYTEST, REWARD, REFUND, CASH_OUT
}

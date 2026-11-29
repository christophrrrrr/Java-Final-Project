package com.playtestmanager.exception;

import org.springframework.http.HttpStatus;

/** A reward is bigger than what is left in the feature's pot, so paying it would spend tokens nobody put in. */
public class FeatureBudgetExceededException extends PlaytestException {

    public FeatureBudgetExceededException(String featureName, long requested, long left) {
        super("Reward of " + requested + " tokens is more than the " + left + " tokens left for feature '"
                + featureName + "'", HttpStatus.CONFLICT);
    }
}

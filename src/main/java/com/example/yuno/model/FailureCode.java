package com.example.yuno.model;

public enum FailureCode {
    NONE(false),
    INSUFFICIENT_FUNDS(false),
    INVALID_CARD(false),
    FRAUD_BLOCK(false),
    EXPIRED_CARD(false),
    TIMEOUT(true),
    HTTP_503(true),
    RATE_LIMITED(true),
    TRY_AGAIN_LATER(true);

    private final boolean retryable;

    FailureCode(boolean retryable) {
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}

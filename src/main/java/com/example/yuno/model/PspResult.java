package com.example.yuno.model;

public record PspResult(
        PaymentStatus status,
        FailureCode failureCode,
        String message,
        long latencyMillis
) {
    public boolean retryable() {
        return failureCode != null && failureCode.isRetryable();
    }
}

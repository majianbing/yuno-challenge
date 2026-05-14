package com.example.yuno.model;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentAttempt(
        int attemptNumber,
        Instant timestamp,
        String pspId,
        PaymentMethod paymentMethod,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        FailureCode failureCode,
        boolean retryable,
        long latencyMillis,
        String message
) {
}

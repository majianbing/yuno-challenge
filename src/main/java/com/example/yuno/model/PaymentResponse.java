package com.example.yuno.model;

import java.math.BigDecimal;

public record PaymentResponse(
        String transactionId,
        String orderId,
        PaymentStatus status,
        String finalPsp,
        int attemptCount,
        boolean recoveredByRetry,
        FailureCode failureCode,
        BigDecimal amount,
        String currency
) {
}

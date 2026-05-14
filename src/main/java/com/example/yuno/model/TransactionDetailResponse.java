package com.example.yuno.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TransactionDetailResponse(
        String transactionId,
        String orderId,
        BigDecimal amount,
        String currency,
        PaymentMethod paymentMethod,
        PaymentStatus finalStatus,
        FailureCode finalFailureCode,
        String finalPsp,
        boolean recoveredByRetry,
        Instant createdAt,
        List<PaymentAttempt> attempts
) {
    public static TransactionDetailResponse from(TransactionRecord record) {
        return new TransactionDetailResponse(
                record.transactionId(),
                record.orderId(),
                record.amount(),
                record.currency(),
                record.paymentMethod(),
                record.finalStatus(),
                record.finalFailureCode(),
                record.finalPsp(),
                record.recoveredByRetry(),
                record.createdAt(),
                record.attempts()
        );
    }
}

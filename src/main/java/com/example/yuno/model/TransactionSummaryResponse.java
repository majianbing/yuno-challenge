package com.example.yuno.model;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionSummaryResponse(
        String transactionId,
        String orderId,
        BigDecimal amount,
        String currency,
        PaymentMethod paymentMethod,
        PaymentStatus finalStatus,
        FailureCode finalFailureCode,
        String finalPsp,
        int attemptCount,
        boolean recoveredByRetry,
        Instant createdAt
) {
    public static TransactionSummaryResponse from(TransactionRecord record) {
        return new TransactionSummaryResponse(
                record.transactionId(),
                record.orderId(),
                record.amount(),
                record.currency(),
                record.paymentMethod(),
                record.finalStatus(),
                record.finalFailureCode(),
                record.finalPsp(),
                record.attempts().size(),
                record.recoveredByRetry(),
                record.createdAt()
        );
    }
}

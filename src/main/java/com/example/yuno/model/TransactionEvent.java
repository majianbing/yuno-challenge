package com.example.yuno.model;

import java.time.Instant;

public record TransactionEvent(
        String transactionId,
        String orderId,
        TransactionEventType type,
        Instant timestamp,
        String pspId,
        Integer attemptNumber,
        String message
) {
}

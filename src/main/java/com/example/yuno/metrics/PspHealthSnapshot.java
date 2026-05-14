package com.example.yuno.metrics;

import com.example.yuno.model.PaymentMethod;
import com.example.yuno.psp.PspMode;

import java.util.Set;

public record PspHealthSnapshot(
        String pspId,
        PspMode mode,
        Set<PaymentMethod> supportedPaymentMethods,
        int totalAttempts,
        double successRate,
        double retryableErrorRate,
        double permanentDeclineRate,
        double averageLatencyMillis,
        double healthScore
) {
}

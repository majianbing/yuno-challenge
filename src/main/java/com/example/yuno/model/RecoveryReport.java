package com.example.yuno.model;

import java.math.BigDecimal;

public record RecoveryReport(
        int totalTransactions,
        int firstAttemptFailures,
        int recoveredTransactions,
        BigDecimal revenueSaved,
        double successRateWithoutRetries,
        double successRateWithRetries,
        double averageRetryAttemptsPerRecoveredTransaction
) {
}

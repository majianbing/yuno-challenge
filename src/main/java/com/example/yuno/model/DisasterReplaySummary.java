package com.example.yuno.model;

import java.util.List;

public record DisasterReplaySummary(
        int requestedTransactions,
        long seed,
        String compressedSaleWindow,
        List<String> scenarioEvents,
        List<String> sampleTransactionIds,
        RecoveryReport recoveryReport
) {
}

package com.example.yuno.model;

import java.util.List;

public record SimulationSummary(
        int requestedTransactions,
        long seed,
        int generatedTransactions,
        List<String> sampleTransactionIds,
        RecoveryReport recoveryReport
) {
}

package com.example.yuno.metrics;

import com.example.yuno.model.PaymentAttempt;
import com.example.yuno.model.PaymentStatus;
import com.example.yuno.model.TransactionRecord;
import com.example.yuno.psp.PspClient;
import com.example.yuno.psp.PspMode;
import com.example.yuno.store.TransactionStore;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

@Service
public class PspHealthService {
    private final TransactionStore transactionStore;

    public PspHealthService(TransactionStore transactionStore) {
        this.transactionStore = transactionStore;
    }

    public List<PspHealthSnapshot> snapshots(List<PspClient> psps) {
        return psps.stream()
                .map(this::snapshot)
                .sorted(Comparator.comparing(PspHealthSnapshot::healthScore).reversed())
                .toList();
    }

    public List<PspClient> orderByHealth(List<PspClient> psps) {
        return psps.stream()
                .sorted(Comparator.comparing((PspClient psp) -> snapshot(psp).healthScore()).reversed())
                .toList();
    }

    public PspHealthSnapshot snapshot(PspClient psp) {
        List<PaymentAttempt> attempts = transactionStore.findAll().stream()
                .map(TransactionRecord::attempts)
                .flatMap(List::stream)
                .filter(attempt -> attempt.pspId().equals(psp.id()))
                .toList();

        int totalAttempts = attempts.size();
        long approvals = attempts.stream().filter(attempt -> attempt.status() == PaymentStatus.APPROVED).count();
        long retryableErrors = attempts.stream().filter(PaymentAttempt::retryable).count();
        long permanentDeclines = attempts.stream()
                .filter(attempt -> attempt.status() == PaymentStatus.DECLINED)
                .count();
        double averageLatency = attempts.stream()
                .mapToLong(PaymentAttempt::latencyMillis)
                .average()
                .orElse(0.0);

        double successRate = rate(approvals, totalAttempts);
        double retryableErrorRate = rate(retryableErrors, totalAttempts);
        double permanentDeclineRate = rate(permanentDeclines, totalAttempts);

        return new PspHealthSnapshot(
                psp.id(),
                psp.mode(),
                psp.supportedPaymentMethods(),
                totalAttempts,
                successRate,
                retryableErrorRate,
                permanentDeclineRate,
                round(averageLatency),
                score(psp.mode(), successRate, retryableErrorRate, averageLatency, totalAttempts)
        );
    }

    private double score(PspMode mode, double successRate, double retryableErrorRate, double averageLatency, int totalAttempts) {
        double modePenalty = switch (mode) {
            case HEALTHY -> 0.0;
            case DEGRADED -> 0.35;
            case DOWN -> 0.90;
        };
        double baseline = totalAttempts == 0 ? 0.75 : successRate;
        double latencyPenalty = Math.min(0.20, averageLatency / 2_000.0);
        return round(Math.max(0.0, baseline - retryableErrorRate - latencyPenalty - modePenalty));
    }

    private double rate(long count, int total) {
        if (total == 0) {
            return 0.0;
        }
        return round((double) count / total);
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }
}

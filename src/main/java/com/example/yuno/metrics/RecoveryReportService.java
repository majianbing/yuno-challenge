package com.example.yuno.metrics;

import com.example.yuno.model.PaymentAttempt;
import com.example.yuno.model.PaymentStatus;
import com.example.yuno.model.RecoveryReport;
import com.example.yuno.model.TransactionRecord;
import com.example.yuno.store.TransactionStore;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;

@Service
public class RecoveryReportService {
    private final TransactionStore transactionStore;

    public RecoveryReportService(TransactionStore transactionStore) {
        this.transactionStore = transactionStore;
    }

    public RecoveryReport buildReport() {
        Collection<TransactionRecord> transactions = transactionStore.findAll();
        int total = transactions.size();
        int firstAttemptFailures = 0;
        int recoveredTransactions = 0;
        int firstAttemptApprovals = 0;
        int finalApprovals = 0;
        int retryAttemptsForRecovered = 0;
        BigDecimal revenueSaved = BigDecimal.ZERO;

        for (TransactionRecord transaction : transactions) {
            List<PaymentAttempt> attempts = transaction.attempts();
            if (attempts.isEmpty()) {
                continue;
            }

            PaymentAttempt firstAttempt = attempts.getFirst();
            if (firstAttempt.status() == PaymentStatus.APPROVED) {
                firstAttemptApprovals++;
            } else {
                firstAttemptFailures++;
            }

            if (transaction.finalStatus() == PaymentStatus.APPROVED) {
                finalApprovals++;
            }

            if (transaction.recoveredByRetry()) {
                recoveredTransactions++;
                revenueSaved = revenueSaved.add(transaction.amount());
                retryAttemptsForRecovered += attempts.size() - 1;
            }
        }

        return new RecoveryReport(
                total,
                firstAttemptFailures,
                recoveredTransactions,
                revenueSaved.setScale(2, RoundingMode.HALF_UP),
                rate(firstAttemptApprovals, total),
                rate(finalApprovals, total),
                recoveredTransactions == 0 ? 0.0 : (double) retryAttemptsForRecovered / recoveredTransactions
        );
    }

    private double rate(int count, int total) {
        if (total == 0) {
            return 0.0;
        }
        return BigDecimal.valueOf((double) count / total)
                .setScale(4, RoundingMode.HALF_UP)
                .doubleValue();
    }
}

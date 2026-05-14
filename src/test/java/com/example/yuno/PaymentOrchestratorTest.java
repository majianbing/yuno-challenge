package com.example.yuno;

import com.example.yuno.metrics.RecoveryReportService;
import com.example.yuno.metrics.PspHealthService;
import com.example.yuno.model.FailureCode;
import com.example.yuno.model.PaymentMethod;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentResponse;
import com.example.yuno.model.PaymentStatus;
import com.example.yuno.model.PspResult;
import com.example.yuno.model.RecoveryReport;
import com.example.yuno.orchestrator.PaymentOrchestrator;
import com.example.yuno.orchestrator.RetryPolicy;
import com.example.yuno.psp.PspClient;
import com.example.yuno.psp.PspMode;
import com.example.yuno.psp.PspRegistry;
import com.example.yuno.store.EventStore;
import com.example.yuno.store.TransactionStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentOrchestratorTest {

    @Test
    void retriesTransientFailureAndFailsOverToBackup() {
        ScriptedPsp primary = new ScriptedPsp("card-primary", PaymentMethod.CREDIT_CARD,
                transientFailure(), transientFailure());
        ScriptedPsp backup = new ScriptedPsp("card-backup", PaymentMethod.CREDIT_CARD, approved());
        TransactionStore store = new TransactionStore();
        PaymentOrchestrator orchestrator = orchestrator(store, primary, backup);

        PaymentResponse response = orchestrator.authorize(request("order-1", "idem-1"));

        assertThat(response.status()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(response.recoveredByRetry()).isTrue();
        assertThat(response.attemptCount()).isEqualTo(3);
        assertThat(primary.calls).isEqualTo(2);
        assertThat(backup.calls).isEqualTo(1);
    }

    @Test
    void doesNotRetryPermanentDecline() {
        ScriptedPsp primary = new ScriptedPsp("card-primary", PaymentMethod.CREDIT_CARD, declined());
        ScriptedPsp backup = new ScriptedPsp("card-backup", PaymentMethod.CREDIT_CARD, approved());
        TransactionStore store = new TransactionStore();
        PaymentOrchestrator orchestrator = orchestrator(store, primary, backup);

        PaymentResponse response = orchestrator.authorize(request("order-2", "idem-2"));

        assertThat(response.status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(response.attemptCount()).isEqualTo(1);
        assertThat(primary.calls).isEqualTo(1);
        assertThat(backup.calls).isZero();
    }

    @Test
    void returnsOriginalTransactionForSameIdempotencyKey() {
        ScriptedPsp primary = new ScriptedPsp("card-primary", PaymentMethod.CREDIT_CARD, approved());
        TransactionStore store = new TransactionStore();
        PaymentOrchestrator orchestrator = orchestrator(store, primary);

        PaymentResponse first = orchestrator.authorize(request("order-3", "same-key"));
        PaymentResponse second = orchestrator.authorize(request("order-3", "same-key"));

        assertThat(second.transactionId()).isEqualTo(first.transactionId());
        assertThat(primary.calls).isEqualTo(1);
    }

    @Test
    void recoveryReportCountsRecoveredRevenue() {
        ScriptedPsp primary = new ScriptedPsp("card-primary", PaymentMethod.CREDIT_CARD,
                transientFailure(), transientFailure());
        ScriptedPsp backup = new ScriptedPsp("card-backup", PaymentMethod.CREDIT_CARD, approved());
        TransactionStore store = new TransactionStore();
        PaymentOrchestrator orchestrator = orchestrator(store, primary, backup);

        orchestrator.authorize(request("order-4", "idem-4"));
        RecoveryReport report = new RecoveryReportService(store).buildReport();

        assertThat(report.totalTransactions()).isEqualTo(1);
        assertThat(report.firstAttemptFailures()).isEqualTo(1);
        assertThat(report.recoveredTransactions()).isEqualTo(1);
        assertThat(report.revenueSaved()).isEqualByComparingTo("100.00");
        assertThat(report.successRateWithoutRetries()).isZero();
        assertThat(report.successRateWithRetries()).isEqualTo(1.0);
    }

    private PaymentOrchestrator orchestrator(TransactionStore store, PspClient... psps) {
        return new PaymentOrchestrator(
                new PspRegistry(List.of(psps)),
                store,
                new RetryPolicy(),
                new EventStore(),
                new PspHealthService(store)
        );
    }

    private PaymentRequest request(String orderId, String idempotencyKey) {
        return new PaymentRequest(orderId, new BigDecimal("100.00"), "BRL", PaymentMethod.CREDIT_CARD, idempotencyKey);
    }

    private static PspResult approved() {
        return new PspResult(PaymentStatus.APPROVED, FailureCode.NONE, "authorized", 20);
    }

    private static PspResult transientFailure() {
        return new PspResult(PaymentStatus.FAILED, FailureCode.HTTP_503, "temporary outage", 50);
    }

    private static PspResult declined() {
        return new PspResult(PaymentStatus.DECLINED, FailureCode.INSUFFICIENT_FUNDS, "insufficient funds", 30);
    }

    private static class ScriptedPsp implements PspClient {
        private final String id;
        private final PaymentMethod paymentMethod;
        private final Queue<PspResult> results;
        private int calls;
        private PspMode mode = PspMode.HEALTHY;

        private ScriptedPsp(String id, PaymentMethod paymentMethod, PspResult... results) {
            this.id = id;
            this.paymentMethod = paymentMethod;
            this.results = new ArrayDeque<>(List.of(results));
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public Set<PaymentMethod> supportedPaymentMethods() {
            return Set.of(paymentMethod);
        }

        @Override
        public PspResult authorize(PaymentRequest request) {
            calls++;
            return results.isEmpty() ? results.peek() : results.remove();
        }

        @Override
        public PspMode mode() {
            return mode;
        }

        @Override
        public void setMode(PspMode mode) {
            this.mode = mode;
        }
    }
}

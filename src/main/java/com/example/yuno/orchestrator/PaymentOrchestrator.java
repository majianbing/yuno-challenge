package com.example.yuno.orchestrator;

import com.example.yuno.model.FailureCode;
import com.example.yuno.model.PaymentAttempt;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentResponse;
import com.example.yuno.model.PaymentStatus;
import com.example.yuno.model.PspResult;
import com.example.yuno.model.TransactionRecord;
import com.example.yuno.psp.PspClient;
import com.example.yuno.psp.PspRegistry;
import com.example.yuno.store.TransactionStore;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentOrchestrator {
    private final PspRegistry pspRegistry;
    private final TransactionStore transactionStore;
    private final RetryPolicy retryPolicy;

    public PaymentOrchestrator(PspRegistry pspRegistry, TransactionStore transactionStore, RetryPolicy retryPolicy) {
        this.pspRegistry = pspRegistry;
        this.transactionStore = transactionStore;
        this.retryPolicy = retryPolicy;
    }

    public PaymentResponse authorize(PaymentRequest request) {
        return transactionStore.findByIdempotencyKey(request.idempotencyKey())
                .map(this::toResponse)
                .orElseGet(() -> processNewTransaction(request));
    }

    private PaymentResponse processNewTransaction(PaymentRequest request) {
        TransactionRecord record = new TransactionRecord("txn-" + UUID.randomUUID(), request);
        transactionStore.save(record);

        PspClient primary = pspRegistry.primaryFor(request.paymentMethod());
        int attemptNumber = 1;

        attemptNumber = tryPsp(record, request, primary, attemptNumber);
        if (isTerminal(record) || attemptNumber > retryPolicy.maxAttempts()) {
            return toResponse(record);
        }

        List<PspClient> backups = pspRegistry.backupsFor(request.paymentMethod(), primary.id());
        for (PspClient backup : backups) {
            attemptNumber = tryPsp(record, request, backup, attemptNumber);
            if (isTerminal(record) || attemptNumber > retryPolicy.maxAttempts()) {
                break;
            }
        }

        return toResponse(record);
    }

    private int tryPsp(TransactionRecord record, PaymentRequest request, PspClient psp, int attemptNumber) {
        while (attemptNumber <= retryPolicy.maxAttempts()) {
            int attemptsOnCurrentPsp = attemptsForPsp(record, psp.id());
            if (attemptsOnCurrentPsp > 0) {
                sleepBeforeRetry(attemptNumber);
            }

            PspResult result = psp.authorize(request);
            record.addAttempt(new PaymentAttempt(
                    attemptNumber,
                    Instant.now(),
                    psp.id(),
                    request.paymentMethod(),
                    request.amount(),
                    request.currency(),
                    result.status(),
                    result.failureCode(),
                    result.retryable(),
                    result.latencyMillis(),
                    result.message()
            ));

            attemptNumber++;
            if (result.status() == PaymentStatus.APPROVED || !result.retryable()) {
                return attemptNumber;
            }

            if (attemptsForPsp(record, psp.id()) >= 2) {
                return attemptNumber;
            }
        }
        return attemptNumber;
    }

    private void sleepBeforeRetry(int attemptNumber) {
        try {
            Thread.sleep(retryPolicy.backoffForAttempt(attemptNumber).toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private int attemptsForPsp(TransactionRecord record, String pspId) {
        return (int) record.attempts().stream()
                .filter(attempt -> attempt.pspId().equals(pspId))
                .count();
    }

    private boolean isTerminal(TransactionRecord record) {
        if (record.finalStatus() == PaymentStatus.APPROVED) {
            return true;
        }
        FailureCode failureCode = record.finalFailureCode();
        return failureCode != null && !failureCode.isRetryable();
    }

    private PaymentResponse toResponse(TransactionRecord record) {
        return new PaymentResponse(
                record.transactionId(),
                record.orderId(),
                record.finalStatus(),
                record.finalPsp(),
                record.attempts().size(),
                record.recoveredByRetry(),
                record.finalFailureCode(),
                record.amount(),
                record.currency()
        );
    }
}

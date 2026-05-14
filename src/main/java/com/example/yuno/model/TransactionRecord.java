package com.example.yuno.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TransactionRecord {
    private final String transactionId;
    private final String orderId;
    private final BigDecimal amount;
    private final String currency;
    private final PaymentMethod paymentMethod;
    private final String idempotencyKey;
    private final Instant createdAt;
    private final List<PaymentAttempt> attempts = new ArrayList<>();
    private PaymentStatus finalStatus = PaymentStatus.FAILED;
    private FailureCode finalFailureCode = FailureCode.NONE;
    private String finalPsp;

    public TransactionRecord(String transactionId, PaymentRequest request) {
        this.transactionId = transactionId;
        this.orderId = request.orderId();
        this.amount = request.amount();
        this.currency = request.currency();
        this.paymentMethod = request.paymentMethod();
        this.idempotencyKey = request.idempotencyKey();
        this.createdAt = Instant.now();
    }

    public synchronized void addAttempt(PaymentAttempt attempt) {
        attempts.add(attempt);
        finalStatus = attempt.status();
        finalFailureCode = attempt.failureCode();
        finalPsp = attempt.pspId();
    }

    public synchronized List<PaymentAttempt> attempts() {
        return Collections.unmodifiableList(new ArrayList<>(attempts));
    }

    public String transactionId() {
        return transactionId;
    }

    public String orderId() {
        return orderId;
    }

    public BigDecimal amount() {
        return amount;
    }

    public String currency() {
        return currency;
    }

    public PaymentMethod paymentMethod() {
        return paymentMethod;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public synchronized PaymentStatus finalStatus() {
        return finalStatus;
    }

    public synchronized FailureCode finalFailureCode() {
        return finalFailureCode;
    }

    public synchronized String finalPsp() {
        return finalPsp;
    }

    public synchronized boolean recoveredByRetry() {
        if (attempts.size() <= 1 || finalStatus != PaymentStatus.APPROVED) {
            return false;
        }
        PaymentAttempt first = attempts.getFirst();
        return first.status() != PaymentStatus.APPROVED && first.retryable();
    }
}

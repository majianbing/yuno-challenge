package com.example.yuno.psp;

import com.example.yuno.model.FailureCode;
import com.example.yuno.model.PaymentMethod;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentStatus;
import com.example.yuno.model.PspResult;

import java.util.List;
import java.util.Random;
import java.util.Set;

public class SimulatedPspClient implements PspClient {
    private final String id;
    private final Set<PaymentMethod> supportedPaymentMethods;
    private final Random random;
    private final boolean stable;
    private volatile PspMode mode;

    public SimulatedPspClient(String id, Set<PaymentMethod> supportedPaymentMethods, long seed, boolean stable) {
        this.id = id;
        this.supportedPaymentMethods = Set.copyOf(supportedPaymentMethods);
        this.random = new Random(seed);
        this.stable = stable;
        this.mode = PspMode.HEALTHY;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public Set<PaymentMethod> supportedPaymentMethods() {
        return supportedPaymentMethods;
    }

    @Override
    public synchronized PspResult authorize(PaymentRequest request) {
        long latency = switch (mode) {
            case HEALTHY -> 40 + random.nextInt(120);
            case DEGRADED -> 120 + random.nextInt(280);
            case DOWN -> 200 + random.nextInt(500);
        };

        if (mode == PspMode.DOWN) {
            return transientFailure(latency);
        }

        double roll = random.nextDouble();
        double approvalThreshold = stable ? 0.86 : 0.70;
        double permanentDeclineThreshold = stable ? 0.94 : 0.80;

        if (mode == PspMode.DEGRADED) {
            approvalThreshold = stable ? 0.58 : 0.35;
            permanentDeclineThreshold = stable ? 0.68 : 0.45;
        }

        if (roll < approvalThreshold) {
            return new PspResult(PaymentStatus.APPROVED, FailureCode.NONE, "authorized", latency);
        }
        if (roll < permanentDeclineThreshold) {
            return permanentDecline(latency);
        }
        return transientFailure(latency);
    }

    @Override
    public PspMode mode() {
        return mode;
    }

    @Override
    public void setMode(PspMode mode) {
        this.mode = mode;
    }

    private PspResult permanentDecline(long latency) {
        List<FailureCode> codes = List.of(
                FailureCode.INSUFFICIENT_FUNDS,
                FailureCode.INVALID_CARD,
                FailureCode.FRAUD_BLOCK,
                FailureCode.EXPIRED_CARD
        );
        FailureCode code = codes.get(random.nextInt(codes.size()));
        return new PspResult(PaymentStatus.DECLINED, code, "permanent decline: " + code.name().toLowerCase(), latency);
    }

    private PspResult transientFailure(long latency) {
        List<FailureCode> codes = List.of(
                FailureCode.TIMEOUT,
                FailureCode.HTTP_503,
                FailureCode.RATE_LIMITED,
                FailureCode.TRY_AGAIN_LATER
        );
        FailureCode code = codes.get(random.nextInt(codes.size()));
        return new PspResult(PaymentStatus.FAILED, code, "transient failure: " + code.name().toLowerCase(), latency);
    }
}

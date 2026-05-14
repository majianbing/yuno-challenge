package com.example.yuno.api;

import com.example.yuno.metrics.RecoveryReportService;
import com.example.yuno.model.PaymentMethod;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentResponse;
import com.example.yuno.model.SimulationSummary;
import com.example.yuno.orchestrator.PaymentOrchestrator;
import com.example.yuno.store.TransactionStore;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@RestController
public class SimulationController {
    private final PaymentOrchestrator orchestrator;
    private final RecoveryReportService recoveryReportService;
    private final TransactionStore transactionStore;

    public SimulationController(
            PaymentOrchestrator orchestrator,
            RecoveryReportService recoveryReportService,
            TransactionStore transactionStore
    ) {
        this.orchestrator = orchestrator;
        this.recoveryReportService = recoveryReportService;
        this.transactionStore = transactionStore;
    }

    @PostMapping("/simulate/batch")
    public SimulationSummary simulateBatch(
            @RequestParam(defaultValue = "250") int count,
            @RequestParam(defaultValue = "42") long seed,
            @RequestParam(defaultValue = "true") boolean reset
    ) {
        if (reset) {
            transactionStore.clear();
        }

        Random random = new Random(seed);
        List<String> sampleIds = new ArrayList<>();
        for (int index = 1; index <= count; index++) {
            PaymentResponse response = orchestrator.authorize(new PaymentRequest(
                    "sim-order-" + seed + "-" + index,
                    amount(random),
                    currency(random),
                    paymentMethod(random),
                    "sim-idem-" + seed + "-" + index
            ));
            if (sampleIds.size() < 10) {
                sampleIds.add(response.transactionId());
            }
        }

        return new SimulationSummary(
                count,
                seed,
                count,
                sampleIds,
                recoveryReportService.buildReport()
        );
    }

    private PaymentMethod paymentMethod(Random random) {
        double roll = random.nextDouble();
        if (roll < 0.60) {
            return PaymentMethod.CREDIT_CARD;
        }
        if (roll < 0.90) {
            return PaymentMethod.PIX;
        }
        return PaymentMethod.BOLETO;
    }

    private String currency(Random random) {
        double roll = random.nextDouble();
        if (roll < 0.90) {
            return "BRL";
        }
        if (roll < 0.96) {
            return "USD";
        }
        return "EUR";
    }

    private BigDecimal amount(Random random) {
        double value = 50.0 + (random.nextDouble() * 4_950.0);
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}

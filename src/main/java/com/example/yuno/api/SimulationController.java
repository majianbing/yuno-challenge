package com.example.yuno.api;

import com.example.yuno.metrics.RecoveryReportService;
import com.example.yuno.model.DisasterReplaySummary;
import com.example.yuno.model.PaymentMethod;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentResponse;
import com.example.yuno.model.SimulationSummary;
import com.example.yuno.orchestrator.PaymentOrchestrator;
import com.example.yuno.psp.PspMode;
import com.example.yuno.psp.PspRegistry;
import com.example.yuno.store.EventStore;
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
    private final PspRegistry pspRegistry;
    private final EventStore eventStore;

    public SimulationController(
            PaymentOrchestrator orchestrator,
            RecoveryReportService recoveryReportService,
            TransactionStore transactionStore,
            PspRegistry pspRegistry,
            EventStore eventStore
    ) {
        this.orchestrator = orchestrator;
        this.recoveryReportService = recoveryReportService;
        this.transactionStore = transactionStore;
        this.pspRegistry = pspRegistry;
        this.eventStore = eventStore;
    }

    @PostMapping("/simulate/batch")
    public SimulationSummary simulateBatch(
            @RequestParam(defaultValue = "250") int count,
            @RequestParam(defaultValue = "42") long seed,
            @RequestParam(defaultValue = "true") boolean reset
    ) {
        if (reset) {
            transactionStore.clear();
            eventStore.clear();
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

    @PostMapping("/simulate/loja-veloz")
    public DisasterReplaySummary replayLojaVelozDisaster(
            @RequestParam(defaultValue = "300") int count,
            @RequestParam(defaultValue = "20240514") long seed,
            @RequestParam(defaultValue = "true") boolean reset
    ) {
        if (reset) {
            transactionStore.clear();
            eventStore.clear();
        }

        Random random = new Random(seed);
        List<String> sampleIds = new ArrayList<>();
        try {
            for (int index = 1; index <= count; index++) {
                double saleHour = ((double) (index - 1) / Math.max(1, count)) * 6.0;
                applyLojaVelozPspModes(saleHour);

                PaymentResponse response = orchestrator.authorize(new PaymentRequest(
                        "loja-veloz-order-" + seed + "-" + index,
                        amount(random),
                        currency(random),
                        paymentMethod(random),
                        "loja-veloz-idem-" + seed + "-" + index
                ));
                if (sampleIds.size() < 10) {
                    sampleIds.add(response.transactionId());
                }
            }

            return new DisasterReplaySummary(
                    count,
                    seed,
                    "6-hour sale compressed into one API call",
                    List.of(
                            "credit card primary PSP degraded from simulated hour 2 to 4",
                            "PIX primary PSP degraded from simulated hour 3 to 4.5",
                            "boleto PSP remains healthy",
                            "backup PSPs remain healthy so retry orchestration can recover revenue"
                    ),
                    sampleIds,
                    recoveryReportService.buildReport()
            );
        } finally {
            setPspMode("card-primary", PspMode.HEALTHY);
            setPspMode("card-backup", PspMode.HEALTHY);
            setPspMode("pix-primary", PspMode.HEALTHY);
            setPspMode("pix-backup", PspMode.HEALTHY);
            setPspMode("boleto-primary", PspMode.HEALTHY);
        }
    }

    private void applyLojaVelozPspModes(double saleHour) {
        setPspMode("card-primary", saleHour >= 2.0 && saleHour < 4.0 ? PspMode.DEGRADED : PspMode.HEALTHY);
        setPspMode("pix-primary", saleHour >= 3.0 && saleHour < 4.5 ? PspMode.DEGRADED : PspMode.HEALTHY);
        setPspMode("card-backup", PspMode.HEALTHY);
        setPspMode("pix-backup", PspMode.HEALTHY);
        setPspMode("boleto-primary", PspMode.HEALTHY);
    }

    private void setPspMode(String pspId, PspMode mode) {
        pspRegistry.findById(pspId).ifPresent(psp -> psp.setMode(mode));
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

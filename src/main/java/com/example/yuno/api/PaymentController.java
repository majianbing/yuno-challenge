package com.example.yuno.api;

import com.example.yuno.metrics.RecoveryReportService;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentResponse;
import com.example.yuno.model.RecoveryReport;
import com.example.yuno.model.TransactionDetailResponse;
import com.example.yuno.orchestrator.PaymentOrchestrator;
import com.example.yuno.store.TransactionStore;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class PaymentController {
    private final PaymentOrchestrator orchestrator;
    private final TransactionStore transactionStore;
    private final RecoveryReportService recoveryReportService;

    public PaymentController(
            PaymentOrchestrator orchestrator,
            TransactionStore transactionStore,
            RecoveryReportService recoveryReportService
    ) {
        this.orchestrator = orchestrator;
        this.transactionStore = transactionStore;
        this.recoveryReportService = recoveryReportService;
    }

    @PostMapping("/authorize")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse authorize(@Valid @RequestBody PaymentRequest request) {
        return orchestrator.authorize(request);
    }

    @GetMapping("/transactions/{transactionId}")
    public TransactionDetailResponse transaction(@PathVariable String transactionId) {
        return transactionStore.findById(transactionId)
                .map(TransactionDetailResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "transaction not found"));
    }

    @GetMapping("/recovery-report")
    public RecoveryReport recoveryReport() {
        return recoveryReportService.buildReport();
    }
}

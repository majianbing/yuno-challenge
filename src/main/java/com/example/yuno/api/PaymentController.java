package com.example.yuno.api;

import com.example.yuno.metrics.RecoveryReportService;
import com.example.yuno.model.PaymentRequest;
import com.example.yuno.model.PaymentResponse;
import com.example.yuno.model.RecoveryReport;
import com.example.yuno.model.TransactionDetailResponse;
import com.example.yuno.model.TransactionEvent;
import com.example.yuno.model.TransactionPageResponse;
import com.example.yuno.model.TransactionRecord;
import com.example.yuno.model.TransactionSummaryResponse;
import com.example.yuno.orchestrator.PaymentOrchestrator;
import com.example.yuno.store.EventStore;
import com.example.yuno.store.TransactionStore;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;

@RestController
public class PaymentController {
    private final PaymentOrchestrator orchestrator;
    private final TransactionStore transactionStore;
    private final RecoveryReportService recoveryReportService;
    private final EventStore eventStore;

    public PaymentController(
            PaymentOrchestrator orchestrator,
            TransactionStore transactionStore,
            RecoveryReportService recoveryReportService,
            EventStore eventStore
    ) {
        this.orchestrator = orchestrator;
        this.transactionStore = transactionStore;
        this.recoveryReportService = recoveryReportService;
        this.eventStore = eventStore;
    }

    @PostMapping("/authorize")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse authorize(@Valid @RequestBody PaymentRequest request) {
        return orchestrator.authorize(request);
    }

    @GetMapping("/transactions")
    public TransactionPageResponse transactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        List<TransactionRecord> allTransactions = transactionStore.findAll().stream()
                .sorted(Comparator.comparing(TransactionRecord::createdAt).reversed())
                .toList();
        int totalElements = allTransactions.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, totalElements);
        int toIndex = Math.min(fromIndex + safeSize, totalElements);

        List<TransactionSummaryResponse> pageItems = allTransactions.subList(fromIndex, toIndex).stream()
                .map(TransactionSummaryResponse::from)
                .toList();

        return new TransactionPageResponse(
                safePage,
                safeSize,
                totalElements,
                totalPages,
                safePage == 0,
                totalPages == 0 || safePage >= totalPages - 1,
                pageItems
        );
    }

    @GetMapping("/transactions/{transactionId}")
    public TransactionDetailResponse transaction(@PathVariable String transactionId) {
        return transactionStore.findById(transactionId)
                .map(TransactionDetailResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "transaction not found"));
    }

    @GetMapping("/transactions/{transactionId}/events")
    public List<TransactionEvent> transactionEvents(@PathVariable String transactionId) {
        if (transactionStore.findById(transactionId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "transaction not found");
        }
        return eventStore.findByTransactionId(transactionId);
    }

    @GetMapping("/events")
    public List<TransactionEvent> events() {
        return eventStore.findAll();
    }

    @GetMapping("/recovery-report")
    public RecoveryReport recoveryReport() {
        return recoveryReportService.buildReport();
    }
}

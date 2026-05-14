package com.example.yuno.psp;

import com.example.yuno.model.PaymentMethod;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PspRegistry {
    private final List<PspClient> psps;
    private final Map<String, PspClient> pspsById;

    public PspRegistry() {
        this(List.of(
                new SimulatedPspClient("card-primary", Set.of(PaymentMethod.CREDIT_CARD), 101, false),
                new SimulatedPspClient("card-backup", Set.of(PaymentMethod.CREDIT_CARD), 102, false),
                new SimulatedPspClient("pix-primary", Set.of(PaymentMethod.PIX), 201, false),
                new SimulatedPspClient("pix-backup", Set.of(PaymentMethod.PIX), 202, false),
                new SimulatedPspClient("boleto-primary", Set.of(PaymentMethod.BOLETO), 301, true)
        ));
    }

    public PspRegistry(List<PspClient> psps) {
        this.psps = List.copyOf(psps);
        this.pspsById = psps.stream().collect(Collectors.toMap(PspClient::id, Function.identity()));
    }

    public PspClient primaryFor(PaymentMethod paymentMethod) {
        return supporting(paymentMethod).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No PSP supports " + paymentMethod));
    }

    public List<PspClient> backupsFor(PaymentMethod paymentMethod, String excludedPspId) {
        return supporting(paymentMethod).stream()
                .filter(psp -> !psp.id().equals(excludedPspId))
                .toList();
    }

    public List<PspClient> supporting(PaymentMethod paymentMethod) {
        return psps.stream()
                .filter(psp -> psp.supports(paymentMethod))
                .toList();
    }

    public List<PspClient> all() {
        return psps;
    }

    public Optional<PspClient> findById(String pspId) {
        return Optional.ofNullable(pspsById.get(pspId));
    }

    public List<Map<String, Object>> snapshot() {
        List<Map<String, Object>> snapshot = new ArrayList<>();
        for (PspClient psp : psps) {
            snapshot.add(Map.of(
                    "id", psp.id(),
                    "mode", psp.mode(),
                    "supportedPaymentMethods", psp.supportedPaymentMethods()
            ));
        }
        return snapshot;
    }
}

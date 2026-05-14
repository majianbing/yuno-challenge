package com.example.yuno.store;

import com.example.yuno.model.TransactionEvent;
import com.example.yuno.model.TransactionEventType;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class EventStore {
    private final CopyOnWriteArrayList<TransactionEvent> events = new CopyOnWriteArrayList<>();

    public void append(String transactionId, String orderId, TransactionEventType type, String pspId, Integer attemptNumber, String message) {
        events.add(new TransactionEvent(transactionId, orderId, type, Instant.now(), pspId, attemptNumber, message));
    }

    public List<TransactionEvent> findAll() {
        List<TransactionEvent> snapshot = new ArrayList<>(events);
        Collections.reverse(snapshot);
        return snapshot;
    }

    public List<TransactionEvent> findByTransactionId(String transactionId) {
        return findAll().stream()
                .filter(event -> event.transactionId().equals(transactionId))
                .toList();
    }

    public void clear() {
        events.clear();
    }
}

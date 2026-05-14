package com.example.yuno.store;

import com.example.yuno.model.TransactionRecord;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TransactionStore {
    private final ConcurrentHashMap<String, TransactionRecord> transactionsById = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> transactionIdByIdempotencyKey = new ConcurrentHashMap<>();

    public Optional<TransactionRecord> findById(String transactionId) {
        return Optional.ofNullable(transactionsById.get(transactionId));
    }

    public Optional<TransactionRecord> findByIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(transactionIdByIdempotencyKey.get(idempotencyKey))
                .map(transactionsById::get);
    }

    public TransactionRecord save(TransactionRecord record) {
        transactionsById.put(record.transactionId(), record);
        if (record.idempotencyKey() != null && !record.idempotencyKey().isBlank()) {
            transactionIdByIdempotencyKey.put(record.idempotencyKey(), record.transactionId());
        }
        return record;
    }

    public Collection<TransactionRecord> findAll() {
        return transactionsById.values();
    }

    public void clear() {
        transactionsById.clear();
        transactionIdByIdempotencyKey.clear();
    }
}

package com.example.yuno.model;

import java.util.List;

public record TransactionPageResponse(
        int page,
        int size,
        int totalElements,
        int totalPages,
        boolean first,
        boolean last,
        List<TransactionSummaryResponse> transactions
) {
}

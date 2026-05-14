package com.example.yuno.orchestrator;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class RetryPolicy {
    private static final int MAX_ATTEMPTS = 4;
    private static final List<Duration> BACKOFFS = List.of(
            Duration.ofMillis(100),
            Duration.ofMillis(250),
            Duration.ofMillis(500)
    );

    public int maxAttempts() {
        return MAX_ATTEMPTS;
    }

    public Duration backoffForAttempt(int nextAttemptNumber) {
        int index = Math.max(0, Math.min(nextAttemptNumber - 2, BACKOFFS.size() - 1));
        return BACKOFFS.get(index);
    }
}

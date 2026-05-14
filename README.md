# Yuno Payment Retry Orchestrator

Small Java 21 + Spring Boot 3 backend for the Yuno AI challenge. It accepts payment authorizations, routes them to simulated PSPs, retries transient failures, records every attempt, and reports recovered revenue.

## Run

Prerequisites:
- Java 21
- Maven

If Maven is not already using Java 21, set `JAVA_HOME` first:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

Start the service:

```bash
mvn spring-boot:run
```

The API runs on `http://localhost:8080`.

## 5-Minute Demo

Use this flow to see the retry orchestrator working quickly.

### 1. Generate Demo Traffic

Run a deterministic Loja Veloz flash-sale replay:

```bash
curl -s -X POST 'http://localhost:8080/simulate/loja-veloz?count=300&seed=20240514&reset=true'
```

This compresses a 6-hour sale into one API call:

- `card-primary` is degraded from simulated hour 2 to 4.
- `pix-primary` is degraded from simulated hour 3 to 4.5.
- backup PSPs stay healthy.
- boleto remains stable.

The response includes `recoveryReport`, showing recovered transactions, revenue saved, and success rate with vs without retries.

### 2. View Revenue Recovery

```bash
curl -s http://localhost:8080/recovery-report
```

Key fields:

- `firstAttemptFailures`: transactions that would have failed without retry logic
- `recoveredTransactions`: transactions saved by retry/failover
- `revenueSaved`: recovered transaction amount
- `successRateWithoutRetries` vs `successRateWithRetries`

### 3. Inspect Transactions

List recent transactions:

```bash
curl -s 'http://localhost:8080/transactions?page=0&size=20'
```

Copy a `transactionId` from the response, then inspect the PSP attempts:

```bash
curl -s http://localhost:8080/transactions/{transactionId}
```

The `attempts` array shows timestamp, PSP, status, failure code, retryability, and latency for each authorization attempt.

### 4. Force a Visible Failover

Put the primary credit-card PSP into a technical failure mode:

```bash
curl -s -X POST http://localhost:8080/psps/card-primary/mode \
  -H 'Content-Type: application/json' \
  -d '{"mode": "down"}'
```

Send a credit-card authorization:

```bash
curl -s -X POST http://localhost:8080/authorize \
  -H 'Content-Type: application/json' \
  -d '{
    "orderId": "failover-demo-1001",
    "amount": 999.00,
    "currency": "BRL",
    "paymentMethod": "credit_card",
    "idempotencyKey": "idem-failover-demo-1001"
  }'
```

The response should show more than one attempt and usually `finalPsp` as `card-backup`. Inspect the returned `transactionId`:

```bash
curl -s http://localhost:8080/transactions/{transactionId}
```

Restore the PSP after the demo:

```bash
curl -s -X POST http://localhost:8080/psps/card-primary/mode \
  -H 'Content-Type: application/json' \
  -d '{"mode": "healthy"}'
```

### 5. Check Routing Health And Events

```bash
curl -s http://localhost:8080/psps/health
curl -s http://localhost:8080/events
curl -s http://localhost:8080/transactions/{transactionId}/events
```

`/psps/health` shows the health scores used to order PSPs for new transactions. `/events` shows lifecycle events such as `INITIATED`, `RETRYING`, `SUCCEEDED`, and `PERMANENTLY_FAILED`.

## Other Useful Calls

Run a deterministic generic batch simulation:

```bash
curl -s -X POST 'http://localhost:8080/simulate/batch?count=256&seed=42&reset=true'
```

The generic simulation generates about 60% credit card, 30% PIX, and 10% boleto, mostly BRL with some USD/EUR.

List PSP simulators and current modes:

```bash
curl -s http://localhost:8080/psps
```

Authorize one normal payment:

```bash
curl -s -X POST http://localhost:8080/authorize \
  -H 'Content-Type: application/json' \
  -d '{
    "orderId": "order-1001",
    "amount": 249.90,
    "currency": "BRL",
    "paymentMethod": "credit_card",
    "idempotencyKey": "idem-order-1001"
  }'
```

List recent transactions with pagination:

```bash
curl -s 'http://localhost:8080/transactions?page=0&size=20'
```

## Retry Strategy

The orchestrator classifies PSP responses as:

- Retryable transient failures: `TIMEOUT`, `HTTP_503`, `RATE_LIMITED`, `TRY_AGAIN_LATER`
- Permanent declines: `INSUFFICIENT_FUNDS`, `INVALID_CARD`, `FRAUD_BLOCK`, `EXPIRED_CARD`

For retryable failures, it:

1. Retries the same PSP first with short demo-friendly backoff.
2. Fails over to another PSP that supports the same payment method.
3. Stops after 4 total attempts.

Permanent declines are never retried.

For new transactions, PSPs that support the payment method are ordered by a simple health score derived from previous attempts: success rate, retryable error rate, average latency, and configured mode. This keeps routing easy to explain while demonstrating health-aware orchestration.

## PSP Simulators

The service includes five simulated PSPs:

- `card-primary`
- `card-backup`
- `pix-primary`
- `pix-backup`
- `boleto-primary`

Healthy PSP behavior targets roughly 70% first-attempt approvals, 10% permanent declines, and 20% transient failures. `boleto-primary` is intentionally more stable.

Modes:

- `healthy`: normal behavior
- `degraded`: increased transient failures
- `down`: only retryable technical failures

## Recovery Report

`GET /recovery-report` returns:

- `totalTransactions`
- `firstAttemptFailures`
- `recoveredTransactions`
- `revenueSaved`
- `successRateWithoutRetries`
- `successRateWithRetries`
- `averageRetryAttemptsPerRecoveredTransaction`

A transaction is counted as recovered when the first PSP attempt failed with a retryable error and a later retry or failover approved the payment.

## Tests

```bash
mvn test
```

Covered scenarios:

- transient failure retry and failover
- permanent decline is not retried
- idempotency key returns the original transaction
- recovery metrics count recovered revenue

## Tradeoffs

- State is kept in process memory to keep the challenge easy to run and review.
- Retry delays are intentionally short for demos; production values would be longer and tuned per PSP.
- PSP health scoring and lifecycle events are intentionally lightweight. Production versions would likely use rolling time windows, persistent event streams, and PSP-specific routing weights.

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

## API Examples

Authorize a payment:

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

Inspect a transaction and its PSP attempts:

```bash
curl -s http://localhost:8080/transactions/{transactionId}
```

List recent transactions with pagination:

```bash
curl -s 'http://localhost:8080/transactions?page=0&size=20'
```

View recovery metrics:

```bash
curl -s http://localhost:8080/recovery-report
```

List PSP simulators:

```bash
curl -s http://localhost:8080/psps
```

Force a PSP into a failure mode:

```bash
curl -s -X POST http://localhost:8080/psps/card-primary/mode \
  -H 'Content-Type: application/json' \
  -d '{"mode": "down"}'
```

Restore it:

```bash
curl -s -X POST http://localhost:8080/psps/card-primary/mode \
  -H 'Content-Type: application/json' \
  -d '{"mode": "healthy"}'
```

Run a deterministic batch simulation:

```bash
curl -s -X POST 'http://localhost:8080/simulate/batch?count=250&seed=42&reset=true'
```

The simulation generates a realistic mix of payment methods: about 60% credit card, 30% PIX, and 10% boleto, mostly BRL with some USD/EUR.

## Retry Strategy

The orchestrator classifies PSP responses as:

- Retryable transient failures: `TIMEOUT`, `HTTP_503`, `RATE_LIMITED`, `TRY_AGAIN_LATER`
- Permanent declines: `INSUFFICIENT_FUNDS`, `INVALID_CARD`, `FRAUD_BLOCK`, `EXPIRED_CARD`

For retryable failures, it:

1. Retries the same PSP first with short demo-friendly backoff.
2. Fails over to another PSP that supports the same payment method.
3. Stops after 4 total attempts.

Permanent declines are never retried.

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
- PSP health scoring and event/webhook emission are natural next improvements, but the core rubric is covered first.

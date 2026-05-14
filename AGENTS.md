# Repository Guidelines

## Challenge Scope

Build a small, reviewable backend service for the YUNO payment retry orchestrator challenge. Optimize for a reviewer who can run it and understand it within 5 minutes. Do not build on MasonXPay directly; use it only as architectural reference.

## Project Goal

Implement:
- `POST /authorize` for payment authorization requests.
- PSP simulators for at least credit card, PIX, and boleto flows.
- Retry orchestration for transient PSP failures.
- Persistent or in-memory attempt logs.
- `GET /recovery-report` with revenue recovery metrics.
- Seed/batch simulation for 200-300 transactions if time allows.

## Stack Choice

- Use Java 21 with Spring Boot 3.
- Prefer Maven unless the project is already initialized with Gradle.
- Use `spring-boot-starter-web`, `spring-boot-starter-validation`, and `spring-boot-starter-test`.
- Prefer Java records for request/response DTOs and small immutable model objects.
- Use constructor injection for Spring services.
- Avoid adding Lombok unless the code becomes meaningfully noisier without it.
- Keep retry delays short for demos, such as 100ms, 250ms, and 500ms.

## Two-Hour Implementation Priority

Build in this order:
1. Models and enums for payment requests, PSP results, attempts, and transaction records.
2. In-memory transaction store using thread-safe collections.
3. PSP simulator and registry.
4. Payment orchestrator with explicit retryable vs permanent failure handling.
5. API endpoints for authorization, transaction inspection, recovery report, and batch simulation.
6. README with run commands, curl examples, demo flow, and tradeoffs.
7. Focused tests if time remains.

## Architecture Rules

- Keep the service small and self-contained.
- Prefer in-memory storage unless the prompt explicitly requires a database.
- Separate concerns clearly:
  - API/controller layer
  - retry orchestrator
  - PSP simulators/connectors
  - transaction/attempt store
  - metrics/report service
- Use deterministic random seeds for simulation endpoints so reviewers can reproduce results.
- Make failure classification explicit: transient errors are retryable; permanent declines are not.

## Retry Rules

- Cap attempts per transaction, default 3-5.
- Retry same PSP first with short demo-friendly backoff.
- Fail over only to a PSP that supports the same payment method.
- Never retry permanent declines such as insufficient funds, invalid card, fraud block, or expired card.
- Track every attempt with timestamp, PSP, status, failure code, retryability, latency, and amount.
- Include idempotency handling if feasible: repeated requests with the same idempotency key should return the original transaction result.

## PSP Simulation

Simulators should return realistic mixes:
- about 70% first-attempt approvals when healthy
- about 10% permanent declines
- about 20% transient failures

Support unhealthy scenarios:
- card PSP: 503/timeouts during outage windows
- PIX PSP: rate limit / try-again-later during peak traffic
- boleto PSP: mostly stable

Keep simulator behavior configurable through constants or simple request/query parameters.

## Testing & Demo

- Add focused tests for retry behavior, non-retryable declines, failover, idempotency, and metrics.
- Provide README commands and curl examples.
- The main demo should not require real Stripe/Square accounts.
- Prefer short backoff delays for demo speed; document that production delays would be longer.

## Code Quality

- Avoid unnecessary dependencies.
- Keep files and names obvious.
- Do not log or store real card data. Use synthetic payment method strings only.
- Return clear JSON responses.
- Make metrics easy to read and explain to a non-engineering stakeholder.

## Evaluation Checklist

Make sure the final solution visibly satisfies the scoring rubric:
- Payment Authorization Service: reviewer can call `POST /authorize`, routing happens, and every attempt is stored.
- PSP Simulation: at least three PSP simulators return approvals, permanent declines, transient errors, and configurable unhealthy behavior.
- Retry Logic: transient failures retry; permanent declines do not; attempts are capped and logged; failover stays within the same payment method.
- Revenue Recovery Metrics: `GET /recovery-report` shows total transactions, first-attempt failures, recovered transactions, revenue saved, success rate with and without retries, and average retry attempts.
- Code Quality & Architecture: concerns are separated into controller, orchestrator, PSP, store, metrics, and model packages.
- Documentation & Demo-ability: README lets a reviewer run, send example requests, trigger failures, run the batch simulation, inspect attempts, and understand tradeoffs within five minutes.

## Final Submission Requirements

Before final handoff, include:
- How to run the service.
- Example `curl` requests.
- How to trigger transient failures.
- How to run the batch simulation.
- How to inspect retry attempts and recovery metrics.
- Known tradeoffs and what would be improved with more time.

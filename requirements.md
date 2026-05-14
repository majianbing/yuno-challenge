# The São Paulo Flash Sale Disaster: Build a Payment Retry Orchestrator

## Scenario

You've just joined Yuno's Solutions Engineering team, and at 2:47 AM you receive an urgent Slack message from Gabriela, your Account Manager covering Brazil. Her client—**Loja Veloz**, one of Brazil's fastest-growing fashion e-commerce platforms—just had their biggest promotional event of the year turn into a disaster.

Loja Veloz ran a 6-hour "Queima de Estoque" (clearance sale) last night, expecting 50,000 transactions. They processed payments through three different payment service providers (PSPs): one specialized in credit cards, one for PIX (Brazil's instant payment system), and one for Boleto Bancário (a cash voucher payment method popular in Brazil).

Here's what went wrong:

- **PSP #1 (credit cards)** experienced intermittent downtime between 8 PM and 10 PM—their authorization service was responding with HTTP 503 errors and timeouts
- **PSP #2 (PIX)** had rate limiting issues during peak traffic and started rejecting requests with "try again later" responses
- **PSP #3 (Boleto)** worked fine all night

Because Loja Veloz was using Yuno's basic orchestration setup without intelligent retry logic, **18,000 transactions failed permanently** even though most of them could have succeeded if they'd been retried with the same PSP a few minutes later, or immediately routed to a backup PSP.

Gabriela estimates Loja Veloz lost **R$ 2.1 million in revenue** (about $420K USD). The client is furious and threatening to churn. The CEO wants answers by tomorrow's emergency call.

Your mission: **Build a payment retry orchestrator** that intelligently handles transient PSP failures and recovers revenue that would otherwise be lost.

------

## Domain Background

To understand this challenge, here are the key payment concepts you need to know:

### Payment Service Provider (PSP)

A company that connects merchants to payment networks and processes transactions. Examples include companies that handle credit card processing, digital wallets, or local payment methods. Merchants often work with multiple PSPs to cover different payment types or have redundancy.

### Authorization

When a customer attempts to pay, an authorization request is sent to check if the payment can be approved (e.g., does the customer have sufficient funds? Is the card valid?). The PSP responds with:

- **Approved**: Payment succeeded
- **Declined**: Payment failed for a business reason (insufficient funds, invalid card, fraud detection, etc.)
- **Error/Timeout**: Technical failure—the PSP couldn't process the request due to system issues

### Transient vs Permanent Failures

- **Transient failure**: Temporary technical issue (server timeout, rate limit, temporary downtime). These can often succeed if retried.
- **Permanent failure**: Business logic rejection (insufficient funds, blocked card, expired card). Retrying won't help.

### PIX

Brazil's instant payment system launched in 2020. Customers can transfer money instantly 24/7 using QR codes, phone numbers, email, or tax IDs. It's free for individuals and very popular for e-commerce.

### Boleto Bancário

A Brazilian payment method where the customer receives a voucher with a barcode. They can pay it at banks, ATMs, lottery shops, or online banking. Payment is confirmed 1-3 business days later. Popular for customers without credit cards.

### Smart Routing / Payment Orchestration

Technology that automatically routes payment requests to the best available PSP based on rules like: payment method, PSP health status, cost, approval rates, geographic region, etc.

### Retry Logic

When a payment fails due to a technical error (not a business decline), the system can automatically retry the transaction—either with the same PSP after a delay, or immediately with a different PSP.

------

## Your Challenge

Build a **backend service** that acts as a payment retry orchestrator. It should:

1. **Accept payment authorization requests** and route them to simulated PSPs
2. **Detect transient failures** (timeouts, 503 errors, rate limits) vs permanent declines
3. **Implement intelligent retry logic** that attempts to recover failed transactions
4. **Track and report recovery metrics** to show how much revenue was saved

------

## Functional Requirements

### Requirement 1: Payment Authorization Service

Your service should expose an API that accepts payment authorization requests. Each request represents a customer trying to pay for an order.

At minimum, a payment request should include:

- An order/transaction identifier
- Payment amount and currency
- Payment method type (credit_card, pix, boleto, etc.)
- Any other fields you think are necessary

Your service should:

- Route the request to an appropriate PSP (you'll simulate PSPs—see below)
- Return the authorization result to the caller
- Log every authorization attempt with timestamp, PSP used, result, latency, etc.

**PSP Simulation**: You don't need to integrate with real payment providers. Instead, create mock PSP connectors that simulate realistic behavior:

- Each PSP should randomly return a mix of: approved, declined, timeout errors, HTTP 503 errors, rate limit errors
- Make PSPs occasionally "unhealthy" (high error rate for a period of time) to simulate the Loja Veloz scenario
- You should have at least 3 different PSP simulators

The goal is to create realistic enough behavior that your retry logic can be demonstrated.

**Acceptance criteria**:

- A reviewer can send payment authorization requests to your service via API (REST, GraphQL, or any protocol you choose)
- The service routes to PSP simulators and returns results
- All attempts are logged/stored with full details

### Requirement 2: Intelligent Retry Orchestration

When your service encounters a transient failure (timeout, 503, rate limit, or any error you classify as "retryable"), it should automatically retry the transaction using one or both of these strategies:

**Strategy A: Same-PSP Retry with Backoff**

- Wait a short delay (e.g., 2 seconds, then 5 seconds, then 10 seconds) and retry the same PSP
- Useful when a PSP has a brief outage or is experiencing temporary load

**Strategy B: Immediate Failover to Backup PSP**

- Immediately try a different PSP that handles the same payment method
- Useful when one PSP is degraded but alternatives are healthy

You decide which strategy to use (or use both in sequence). The key is: **transient failures should be automatically retried until they succeed or you've exhausted retry attempts**.

Permanent declines (e.g., insufficient funds, invalid card) should NOT be retried.

Your service should have configurable retry limits (e.g., max 3 retry attempts per transaction).

**Acceptance criteria**:

- When a PSP returns a transient error, your service automatically retries
- Transient errors eventually succeed (when the PSP simulator recovers)
- Permanent declines are NOT retried
- A reviewer can see logs/records showing the retry attempts and final outcome

### Requirement 3: Revenue Recovery Dashboard API

Build an API endpoint that returns metrics showing the impact of your retry logic. This is what Gabriela will show to Loja Veloz's CEO to prove the value.

The endpoint should return metrics like:

- Total transactions processed
- Number of transactions that failed on first attempt
- Number of transactions recovered by retry logic
- Revenue saved by recovery (sum of recovered transaction amounts)
- Success rate with vs without retries
- Average number of retry attempts per recovered transaction

You can return this as JSON from an endpoint like `GET /metrics` or `GET /recovery-report`.

**Acceptance criteria**:

- A reviewer can call your metrics endpoint and see a clear summary
- The metrics clearly show successful recovery of initially-failed transactions
- The data should reflect realistic scenarios (e.g., if 20% of transactions encounter transient failures, and your retry logic recovers 80% of those, the metrics should reflect that)

------

## Stretch Goals

These are explicitly optional. Partial completion is expected and welcomed. Implement any that interest you if you have time:

**Stretch Goal A: PSP Health Scoring** Track each PSP's real-time health (success rate, average latency, error rate over last N minutes) and use that to make routing decisions. Route new transactions to the healthiest PSP.

**Stretch Goal B: Webhook/Event System** For each transaction, emit events at each state change (initiated, retrying, succeeded, permanently_failed). This could be an event log, webhooks, or a message queue simulation.

**Stretch Goal C: Replay the Loja Veloz Disaster** Create a simulation mode that replays the actual Loja Veloz scenario: generate 50,000 transactions over a 6-hour window (compressed time), make PSP #1 go down for a 2-hour window with intermittent failures, make PSP #2 hit rate limits during peak load. Then show before/after metrics: how much revenue would have been lost without retry logic vs recovered with it.

**Stretch Goal D: Idempotency Handling** Ensure that if the same transaction is submitted multiple times (with the same idempotency key), it's not processed twice. This is critical in retry scenarios to avoid double-charging customers.

------

## Test Data

Your solution will need transaction data to demonstrate the retry logic in action. You should generate test data that includes:

- At least **200-300 payment authorization requests**
- Mix of payment methods: credit_card (60%), pix (30%), boleto (10%)
- Mix of currencies: primarily BRL, but include a few USD and EUR transactions
- Transaction amounts ranging from R$ 50 to R$ 5,000
- Requests should be timestamped to simulate traffic over a period of time (e.g., 6-hour window with peak traffic in hour 3-4)

Your PSP simulators should produce:

- ~70% approvals on first try (when healthy)
- ~10% permanent declines (insufficient funds, fraud blocks, etc.)
- ~20% transient failures (timeouts, 503s, rate limits) that could be recovered with retry logic

You can generate this data programmatically, use a seed script, or create it however makes sense for your implementation.

------

## What "Done" Looks Like

A reviewer should be able to:

1. **Start your service** (with a simple command like `npm start`, `python main.py`, `go run .`, or similar)
2. **Send payment authorization requests** via your API (you should provide example requests in your README)
3. **See retry logic in action**: Send requests while PSPs are simulated to be unhealthy, observe automatic retries, see transactions eventually succeed
4. **View recovery metrics**: Call your metrics/report endpoint and see clear evidence of revenue recovery
5. **Read your code**: Understand your retry strategy, PSP simulation approach, and architectural decisions

Provide a README with:

- How to run your service
- Example API calls (curl, Postman, or similar)
- Brief explanation of your retry strategy and architectural choices
- How to simulate PSP failures to demonstrate retry logic

------

## Hints & Tips

- **Focus on core functionality first**: Get basic request routing and one retry strategy working before adding complexity
- **Use AI tools effectively**: Let AI help you scaffold the API, generate test data, and implement retry logic patterns (exponential backoff, circuit breakers, etc.)
- **Keep it simple**: You don't need a production database—in-memory storage is fine. You don't need authentication, rate limiting, or deployment configs.
- **Make it demonstrable**: A reviewer should be able to see your retry logic working within 5 minutes of starting your service
- **Document your decisions**: A brief explanation of your approach is more valuable than perfect code

Good luck! 🚀

### Deliverables

- -Working backend service that accepts payment authorization requests and routes them to simulated PSPs
- -Intelligent retry logic that automatically recovers transient failures using same-PSP retry and/or failover strategies
- -Metrics/reporting API endpoint that shows recovery statistics (transactions recovered, revenue saved, success rates)
- -README with setup instructions, example API calls, and explanation of retry strategy and architecture
- -Source code with clear structure demonstrating PSP simulation, retry orchestration, and metrics tracking

### Evaluation Criteria

Payment Authorization Service: API design, request handling, PSP routing, and logging of all authorization attempts 20pts

PSP Simulation: Realistic mock PSPs with mix of success, permanent failures, and transient errors; ability to simulate unhealthy PSP states 15pts

Retry Logic Implementation: Correctly distinguishes transient vs permanent failures; implements intelligent retry strategy (backoff and/or failover) 25pts

Revenue Recovery Metrics: Accurate tracking and reporting of recovery statistics; clear demonstration of retry impact 15pts

Code Quality & Architecture: Clean, readable code; sensible separation of concerns; appropriate error handling; good architectural decisions 15pts

Documentation & Demo-ability: Clear README; easy to run and test; example requests provided; architectural decisions explained 10pts

Total**100pts**

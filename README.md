# Stripe webhook demo

A Spring Boot service that keeps orders correct when Stripe webhooks arrive twice, late, out of order, or not at all.

This is a demonstration project with invented data. It is not client work, and it is not a finished payment system.

## The problem

Stripe can deliver the same event more than once, and does not promise to deliver events in order. A simple handler then credits a customer twice, or marks a refunded order as paid.

| What goes wrong | What this project does |
| --- | --- |
| The same event arrives twice, even at the same moment | The event ID is a primary key, so only one delivery can claim it |
| The app fails halfway through | Claiming the event and updating the order share one transaction, so Stripe's retry starts clean |
| A refund arrives before its payment | Each event is merged into a set of facts, and the status is worked out from those, so order does not matter |
| Someone sends a fake event | The signature and its age are checked before the body is read |
| The wrong amount or currency is paid | The order becomes `NEEDS_REVIEW`, not `PAID` |
| A webhook never arrives | Reconciliation compares Stripe's payments with the orders and lists each difference |

## Run it

You need Java 21, Maven, Docker, `curl` and `openssl`. You do not need a Stripe account.

```bash
docker compose up -d --wait
export STRIPE_WEBHOOK_SECRET=whsec_local_demo
mvn spring-boot:run
```

In a second terminal:

```bash
export STRIPE_WEBHOOK_SECRET=whsec_local_demo
./demo.sh
```

On Windows, run `demo.sh` in Git Bash or WSL.

## Test it

```bash
mvn test      # unit tests, no database
mvn verify    # also runs the integration tests, which need PostgreSQL running
```

The tests include:

- 20 simultaneous deliveries of one event, processed exactly once
- a forced database failure, followed by a successful retry
- every arrival order of four events, each delivered twice
- 10,000 payments with 70 planted errors, all found with no false alarms

## Use real Stripe test events

Stripe's command-line tool can create a temporary test sandbox without a Stripe account. It lasts 7 days.

```bash
npm install -g @stripe/cli
stripe sandbox create --email you@example.com
stripe listen --events payment_intent.succeeded,payment_intent.payment_failed,charge.refunded --forward-to http://127.0.0.1:8080/webhooks/stripe
```

Start the app with the `whsec_...` value that `stripe listen` prints. Then, in another terminal:

```bash
# 1. Create a test payment and copy its pi_... ID
stripe payment_intents create --amount=5000 --currency=usd -d "automatic_payment_methods[enabled]=true" -d "automatic_payment_methods[allow_redirects]=never"

# 2. Create an order for that payment
curl -X POST http://127.0.0.1:8080/orders -H "Content-Type: application/json" \
  -d '{"reference":"order-1","paymentIntentId":"pi_...","amountMinor":5000,"currency":"usd"}'

# 3. Pay with a test card, then check that the order is PAID
stripe payment_intents confirm pi_... --payment-method=pm_card_visa
curl http://127.0.0.1:8080/orders/order-1

# 4. Refund it, then check that the order is REFUNDED
stripe refunds create --payment-intent=pi_...
curl http://127.0.0.1:8080/orders/order-1
```

Never commit Stripe keys or the signing secret.

## Endpoints

| Request | Purpose |
| --- | --- |
| `POST /webhooks/stripe` | Receives Stripe events |
| `POST /orders`, `GET /orders/{reference}` | Stands in for a real checkout |
| `POST /reconciliation` | Compares a list of Stripe payments with the orders |

Amounts are whole numbers in the currency's smallest unit, so 5000 means $50.00.

## How the code is organized

- `domain`: payment facts and order status, in plain Java
- `webhook`: signature check, event parsing, and processing each event once
- `order`: order storage
- `reconcile`: the comparison with Stripe's records

## Limits

- The order and reconciliation endpoints have no login, so the app only listens on this computer.
- It handles `payment_intent.succeeded`, `payment_intent.payment_failed` and `charge.refunded`. Subscriptions, disputes and partial captures are not covered.
- A refund that Stripe later reverses is not undone automatically. Reconciliation reports it.
- Reconciliation takes a list you supply. Fetching it from Stripe's API is the next step.
- Signature checking is written out to show how it works. In client work, prefer `Webhook.constructEvent` from Stripe's Java library.
"# stripe-web-hook-demo" 

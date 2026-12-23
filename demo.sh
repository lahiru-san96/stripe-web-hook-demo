#!/usr/bin/env bash
# Sends signed, made-up Stripe events to the app on this computer. No Stripe account needed.
# Usage: STRIPE_WEBHOOK_SECRET=<same value the app uses> ./demo.sh
set -euo pipefail

: "${STRIPE_WEBHOOK_SECRET:?Set it to the same value the app was started with}"
BASE="${BASE_URL:-http://127.0.0.1:8080}"
RUN="$(date +%s)"

create_order() { # reference, payment id
  curl -sS --fail-with-body -o /dev/null -X POST "$BASE/orders" -H 'Content-Type: application/json' \
    -d "{\"reference\":\"$1\",\"paymentIntentId\":\"$2\",\"amountMinor\":5000,\"currency\":\"usd\"}"
}

send() { # body, optional secret
  local now sig
  now="$(date +%s)"
  sig="$(printf '%s.%s' "$now" "$1" | openssl dgst -sha256 -hmac "${2:-$STRIPE_WEBHOOK_SECRET}" | awk '{print $NF}')"
  curl -sS -w ' (HTTP %{http_code})\n' -X POST "$BASE/webhooks/stripe" \
    -H 'Content-Type: application/json' -H "Stripe-Signature: t=$now,v1=$sig" --data-binary "$1"
}

paid() { # event id, payment id
  printf '{"id":"%s","type":"payment_intent.succeeded","created":%s,"data":{"object":{"id":"%s","amount_received":5000,"currency":"usd"}}}' "$1" "$RUN" "$2"
}

refunded() { # event id, payment id, total refunded
  printf '{"id":"%s","type":"charge.refunded","created":%s,"data":{"object":{"id":"ch_demo","payment_intent":"%s","amount_captured":5000,"amount_refunded":%s,"currency":"usd"}}}' "$1" "$RUN" "$2" "$3"
}

show() { printf '   order: '; curl -sS "$BASE/orders/$1"; echo; }

A="A-$RUN"; B="B-$RUN"; C="C-$RUN"
create_order "$A" "pi_a_$RUN"
create_order "$B" "pi_b_$RUN"
create_order "$C" "pi_c_$RUN"

echo "1. A payment arrives, then Stripe sends the same event again"
send "$(paid "evt_1_$RUN" "pi_a_$RUN")"
send "$(paid "evt_1_$RUN" "pi_a_$RUN")"
show "$A"

echo "2. The refund arrives before the payment"
send "$(refunded "evt_2_$RUN" "pi_b_$RUN" 5000)"
send "$(paid "evt_3_$RUN" "pi_b_$RUN")"
show "$B"

echo "3. Someone sends a forged event"
send "$(paid "evt_4_$RUN" "pi_c_$RUN")" "wrong_secret"
show "$C"

echo "4. Order C was paid in Stripe, but its webhook never arrived. Reconciliation reports it"
curl -sS -X POST "$BASE/reconciliation" -H 'Content-Type: application/json' -d "[
  {\"paymentIntentId\":\"pi_a_$RUN\",\"paidMinor\":5000,\"refundedMinor\":0,\"currency\":\"usd\"},
  {\"paymentIntentId\":\"pi_b_$RUN\",\"paidMinor\":5000,\"refundedMinor\":5000,\"currency\":\"usd\"},
  {\"paymentIntentId\":\"pi_c_$RUN\",\"paidMinor\":5000,\"refundedMinor\":0,\"currency\":\"usd\"}
]"
echo
echo "(Orders from earlier runs also show as NOT_IN_STRIPE. For a clean list: docker compose down -v)"

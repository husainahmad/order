---
name: pos-order
description: Use when editing the POS Harmoni order service, order confirmation, payments, voids, idempotency, order snapshots, settlement/sales/daily/top-product reports, customer transaction outbox, or order/table APIs consumed by POS clients.
---

# POS Order

## Role

Owns the order transaction database (`db-harmoni-pos-transaction`): order lifecycle, payments,
report models, catalogue/price snapshots, and the customer transaction outbox. It does not own the
catalogue; menu validates baskets and prices promotions.

Pair with `pos-platform` for cross-service contracts.

## Key areas

```text
src/main/java/com/harmoni/pos/order/
├── http/controller        # Order, payment, customer, report controllers
├── http/handler           # REST exception handlers
├── business/service       # order, payment, report, promotion, menu clients
├── business/service/menu  # MenuService, PromotionMenuService, UserService
├── business/service/rest  # RestClientService (WebClient)
├── business/service/CustomerTransactionEventRelay.java
├── service                # per-table services
├── mapper                 # MyBatis mappers
├── model                  # entities, enums, report models, DTOs
├── component              # SecurityConfig, HeaderAuthoritiesFilter, CallerScope*
└── config                 # datasource, menu properties, OpenAPI, event properties
```

## Build and run

```bash
./mvnw test
./mvnw spring-boot:run
```

## Domain invariants

- Statuses: `PENDING`, `CONFIRMED`, `PAID`, `VOID`.
- Payment ids: `1` cash, `2` QR, `3` card.
- Order creation is idempotent through `Idempotency-Key` and a unique DB constraint. Retries must
  return the existing order.
- Product names, SKU prices, customization prices, and promotion results are snapshotted at sale
  time. Order history must not re-query current menu prices.
- Catalogue validation/pricing belongs to menu. Order stores what menu priced.
- Do not add query-in-loop/N+1 patterns for table orders or reports.
- The customer outbox is written transactionally and relayed asynchronously; delivery must be
  idempotent by `orderId`.
- Report access is scoped by gateway headers; do not add client-provided store ids as authority.
- Tax and service-charge totals exist as order fields; do not hardcode client-side rates.

## Workflows

### Change order confirmation

1. Trace `OrderBusinessServiceImpl.calculateWithPromotions`.
2. Keep menu validation and promotion pricing calls explicit and fail-closed.
3. Preserve idempotent insert and snapshot behavior.
4. Write corresponding outbox rows in the same transaction.
5. Add tests for duplicate idempotency keys and pricing failures.

### Change payment/void

1. Inspect `OrderPaymentBusinessService` and related controllers.
2. Keep payment ids stable.
3. Reuse shared payment logic for bulk/table payments.
4. Add tests for already-paid, already-void, invalid ids, and partial payment cases.

### Change reports

1. Respect `CallerScopeFilter` and store-scope expansion.
2. Keep report SQL set-based; avoid per-row service calls.
3. Test brand/chain/store/global scope behavior and date boundaries.

### Change customer event integration

1. Update outbox model/mapper and relay together.
2. Keep relay delivery idempotent and retry-safe.
3. Coordinate with the customer service contract.

## Pitfalls

- Do not reimplement promotion pricing in order.
- Do not trust client totals; recalculate from the authoritative services.
- Do not reuse a completed idempotency key for a new cart state.
- Do not issue per-order queries inside loops.
- Do not widen report scope when a header is missing or malformed.
- Do not log customer PII or sensitive tokens.

## Verification

- `./mvnw test`
- Test confirm/pay/void happy paths and failure paths.
- Test duplicate `Idempotency-Key` behavior.
- Verify outbox rows and relay attempts for customer events.
- Verify report scoping with different `X-Scopes`.

# 03 Membership and payments

Module `membership`. Sells the plans that unlock paid profiles in [find partner](02-find-partner.md). Vendors and the wedding budget are free and do not use this module.

## Important limit

PayHere, the common Sri Lankan gateway, says it does not support dating services, astrology services or multi-vendor platforms. Version 1 therefore uses bank transfer confirmed by an administrator, with a slot for a card gateway later. See [ADR 0001](../adr/0001-payments-without-payhere.md).

## Scope

**In version 1:** plans, orders, bank transfer with slip upload, administrator confirmation, membership periods, renewals, receipts, manual refunds.

**Later:** card payments, automatic renewal, discount codes, the vendor featured plan.

## Domain model

**Plan:** `code`, `nameEn`, `nameSi`, `durationMonths`, `price` (`Money`), `active`. Administrators edit plans; a price change never alters existing orders.

**Order** (aggregate): `reference`, `accountId`, `planCode`, `amount` and `durationMonths` copied at purchase, `method` (`BANK_TRANSFER`, `CARD`), `status`, `slipFileId`, `providerPaymentId`, `decidedBy`, `decisionNote`.

**Membership** (aggregate, one per account): a list of `MembershipPeriod(startsAt, endsAt, orderId, revokedAt)`.

Events: `MembershipActivated`, `MembershipExpiring` (7 days and 1 day before), `MembershipExpired`, `MembershipRevoked`.

### Order states

```mermaid
stateDiagram-v2
  [*] --> AWAITING_PAYMENT
  AWAITING_PAYMENT --> AWAITING_CONFIRMATION: slip uploaded
  AWAITING_CONFIRMATION --> PAID: money found in bank
  AWAITING_CONFIRMATION --> AWAITING_PAYMENT: slip refused
  AWAITING_PAYMENT --> PAID: card gateway confirms
  AWAITING_PAYMENT --> EXPIRED: 7 days
  AWAITING_PAYMENT --> CANCELLED: member cancels
  PAID --> REFUNDED
```

## Rules

| Id | Rule |
| --- | --- |
| MEM-1 | A member is paid when now is inside a period that is not revoked. This is calculated, not stored. |
| MEM-2 | A period starts when the order becomes `PAID`. If a period is already running, the new one starts when that ends, so no days are lost. |
| MEM-3 | One month means the same day next month, or the last day if that date does not exist. 31 January plus one month is 28 or 29 February. |
| MEM-4 | An account has at most one open order. |
| MEM-5 | `reference` is short, unique and easy to type into a bank form, such as `WED-7K3M9`. It avoids 0, O, 1 and I. |
| MEM-6 | An administrator confirms only after finding the money in the bank account, not from the slip alone. They enter the bank's transaction number, which must be unique. |
| MEM-7 | A slip that is refused shows the reason and lets the member upload again. |
| MEM-8 | A refund ends the membership at once and is recorded with a reason. The money itself is returned outside the system. |
| MEM-9 | No price appears in code or translation files. |
| MEM-10 | Every payment decision is logged with administrator, time and note, and cannot be edited. |

### Rules for a future card gateway

| Id | Rule |
| --- | --- |
| MEM-11 | Only a verified server-to-server message marks an order `PAID`. The page the browser returns to never does. |
| MEM-12 | The signature, merchant, order, amount and currency must all match the order. |
| MEM-13 | The same message received twice changes nothing the second time. |
| MEM-14 | Card numbers never reach our server. The member pays on the gateway's page. |
| MEM-15 | A chargeback revokes the period and alerts an administrator. |

```java
public interface PaymentProvider {
    PaymentMethod method();
    PaymentInstructions start(Order order);              // bank details, or a redirect address
    PaymentResult readCallback(ProviderCallback message); // checks the signature first
}
```

## API

| Call | Purpose |
| --- | --- |
| `GET /plans` | Active plans |
| `GET /membership` | `{paid, endsAt, periods[]}` |
| `POST /orders` | `{planCode, method}` gives payment instructions |
| `POST /orders/{id}/slip` | Upload the transfer slip |
| `POST /orders/{id}/cancel`, `GET /orders` | Cancel, history |
| `GET /admin/orders?status=AWAITING_CONFIRMATION` | Work list, oldest first |
| `POST /admin/orders/{id}/confirm`, `/refuse`, `/refund` | Decide |
| `PUT /admin/plans/{code}` | Edit a plan |

Public interface: `MembershipApi.isPaid(accountId)` and `paidAccountIds(accountIds)` for lists.

`matrimony` needs to filter searches by paid status without joining schemas. It keeps its own `paid_until` copy, updated by the membership events, and checks `isPaid` again when a single profile is opened.

## Screens

1. **Plans:** what free and paid members get, side by side, with prices in LKR.
2. **Pay by bank transfer:** account details with copy buttons, the reference in large text, slip upload, and how long confirmation takes.
3. **My membership:** end date, history, receipts, renew.
4. **Administrator work list:** slip beside the order, amount check, confirm or refuse.

## Acceptance criteria

- **MEM-2:** Given my membership ends on 20 March, when a three-month order is paid on 10 March, then it ends on 20 June.
- **MEM-3:** Given a one-month order paid on 31 January 2027, then it ends on 28 February 2027.
- **MEM-6:** Given a bank transaction number already used on another order, when an administrator enters it, then confirmation is refused.
- **MEM-9:** Given an administrator changes a price, when a member with an older open order pays, then the old price applies.
- **MEM-11:** Given a member opens the "payment successful" page directly, then the order is still `AWAITING_PAYMENT`.
- **Expiry:** Given a period ended, when search runs within one minute, then the profile is treated as a free profile.

## Build steps

1. Plans, orders, membership periods and date arithmetic, with `MembershipApi`.
2. Bank transfer, slip upload and the administrator work list.
3. Expiry reminders and events; connect to `matrimony`.
4. Receipts as PDF in English and Sinhala.
5. Card gateway, only after a provider approves the business in writing.

## Open questions

| Question | Default until answered |
| --- | --- |
| Plan lengths and prices? | 1, 3 and 6 months with obviously fake test prices. Real prices are needed before launch |
| Refund policy? | None written yet. Needed before taking money |
| Is there a registered business and business bank account? | Needed before launch |

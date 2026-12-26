# 05 Wedding budget

Module `wedding`. The bride and groom plan one budget together, see who has paid what, and get reminders before payments are due. Free for everyone, including couples who did not meet on this site.

## Scope

**In version 1:** a shared wedding with two members, functions, budget items, payments, instalment reminders, bride's side and groom's side shares, live updates, activity history, spreadsheet download, items created from vendor bookings.

**Later:** parents or helpers with view access, guest list, seating, tasks, currencies other than LKR.

## Domain model

**Wedding** (aggregate)
- `title`, `weddingDate` (optional), `guestCount` (optional), `targetBudget` (optional), `status` (`ACTIVE`, `ARCHIVED`)
- `members`: one or two `WeddingMember(accountId, role)`, where `role` is `BRIDE` or `GROOM`
- `functions`: `Function(id, type, name, date)`, where `type` is `ENGAGEMENT`, `WEDDING`, `HOMECOMING` or `OTHER`

**Invitation:** `weddingId`, `role`, `tokenHash`, `expiresAt`, `acceptedAt`

**BudgetItem** (aggregate, so two people can edit different items at once)
- `weddingId`, `functionId`, `category`, `name`, `plannedAmount`, `agreedAmount` (optional), `brideSharePercent` (0 to 100, default 50), `vendorName`, `bookingId` (optional), `note`, `version`
- `payments`: `Payment(amount, paidOn, paidBy, method, note, receiptFileId)`, where `paidBy` is `BRIDE_SIDE` or `GROOM_SIDE`
- `instalments`: `Instalment(amount, dueOn, settledByPaymentId)`

**ActivityEntry:** who changed what, from which value to which value, and when.

Events: `WeddingCreated`, `PartnerJoined`, `InstalmentDue`, `BudgetExceeded`. Listens to `BookingConfirmed` and `BookingCancelled` from `marketplace`.

### Starting categories

A new wedding offers this checklist. Nothing is added until the couple ticks it, and no amounts are suggested.

| Group | Items |
| --- | --- |
| Venue and food | Hotel or hall, food per plate, wedding cake, cake structure, liquor, homecoming venue |
| Ceremony | Poruwa, ashtaka, Jayamangala Gatha singers, drummers and dancers, marriage registrar, church or temple costs, oil lamp |
| Clothes and beauty | Bride's dress or saree, bridal make-up, groom's outfit, bridesmaids, groomsmen, flower girls and page boys, going-away outfit, homecoming outfits |
| Jewellery | Rings, bride's jewellery |
| Photo and video | Photographer, video, pre-shoot, albums |
| Music | Band or DJ, sound and lights |
| Decoration | Flowers, hall decoration, table decoration |
| Guests | Invitations, cake boxes, gifts, transport, hotel rooms |
| Other | Event coordinator, wedding car, honeymoon, legal papers, emergency money |

## Calculations

For each item, `expected = agreedAmount` if set, otherwise `plannedAmount`.

| Figure | Formula |
| --- | --- |
| Expected total | Sum of `expected` |
| Paid | Sum of payments |
| Left to pay | Expected total minus paid |
| Not yet used | `targetBudget` minus expected total. Negative means over budget |
| Bride's side share | Sum of `expected × brideSharePercent / 100`, rounded per item to cents |
| Groom's side share | `expected` minus the bride's rounded share, so the two always add up |
| Side still to pay | Side's share minus what that side paid. Negative means they paid more than their share |

### Worked example, used as a test

Target budget: Rs. 3,000,000.

| Item | Planned | Agreed | Bride's share | Paid |
| --- | --- | --- | --- | --- |
| Hotel | 1,500,000 | 1,650,000 | 50% | 500,000 by groom's side |
| Photographer | 250,000 | not set | 50% | 0 |
| Bridal make-up and dress | 200,000 | 180,000 | 100% | 80,000 by bride's side |

| Result | Amount |
| --- | --- |
| Expected total | 2,080,000 |
| Paid | 580,000 |
| Left to pay | 1,500,000 |
| Not yet used | 920,000 |
| Bride's side: share, paid, still to pay | 1,130,000, 80,000, 1,050,000 |
| Groom's side: share, paid, still to pay | 950,000, 500,000, 450,000 |

## Rules

| Id | Rule |
| --- | --- |
| BUD-1 | Either person can create the wedding and picks their role. They can use everything before the other joins. |
| BUD-2 | The other person joins through a link that works once and lasts seven days. It can be sent by WhatsApp, SMS or email from the person's own phone. |
| BUD-3 | The invitation page shows only the inviter's name until the person logs in and accepts. |
| BUD-4 | A wedding has at most one bride and one groom. An account has at most one active wedding. |
| BUD-5 | Both have the same rights. Nobody is the owner. |
| BUD-6 | Amounts are zero or more, up to Rs. 999,999,999.99. Payments must be more than zero. |
| BUD-7 | Payments may be higher than the expected amount, with a warning. People do pay extras. |
| BUD-8 | `paidOn` cannot be in the future. Use an instalment for that. |
| BUD-9 | If both edit the same item, the second to save sees both versions and chooses. Nothing is overwritten silently. |
| BUD-10 | Changes by one person appear on the other's open screen within three seconds, without reloading. |
| BUD-11 | Every change is in the activity history. Deleted items can be restored for 30 days. |
| BUD-12 | Instalment reminders go to both, seven days before and on the due date, at 9:00 Colombo time. |
| BUD-13 | Both are told once when the expected total goes over the target. They are told again only if it comes back under and goes over a second time. |
| BUD-14 | `BookingConfirmed` creates one item with the agreed amount and instalments, or fills the item the enquiry started from. Receiving it twice adds nothing. |
| BUD-15 | `BookingCancelled` marks the item "Booking cancelled" and keeps it, because money may already be paid. |
| BUD-16 | Vendors can never see the budget. |
| BUD-17 | Either person can leave. The other keeps the wedding. Deleting it needs both to agree, or 14 days without an objection. |

## API

| Call | Purpose |
| --- | --- |
| `POST /weddings`, `GET /weddings/mine`, `PATCH /weddings/{id}` | Create, read, edit |
| `POST /weddings/{id}/invitations`, `DELETE .../{invitationId}` | Invite, cancel |
| `GET /invitations/{token}`, `POST /invitations/{token}/accept` | Join |
| `POST /weddings/{id}/functions`, `PATCH`, `DELETE` | Functions |
| `GET /weddings/{id}/budget` | Items and all calculated figures |
| `POST /weddings/{id}/items`, `PATCH`, `DELETE`, `POST .../restore` | Items |
| `POST /items/{id}/payments`, `PATCH`, `DELETE` | Payments |
| `PUT /items/{id}/instalments` | Instalments |
| `GET /weddings/{id}/activity` | History |
| `GET /weddings/{id}/changes` | Live updates as server-sent events: ids and versions only |
| `GET /weddings/{id}/budget.xlsx` | Download |

The server does the calculations. The browser never adds up money itself.

This module implements `WeddingLookup`, an interface declared by `marketplace`, which returns the wedding id, date, functions and guest count for an account.

## Screens

1. **Start:** names, role, date if known, target budget if known, then invite the partner.
2. **Budget:** four figures at the top (target, expected, paid, left to pay), one bar, then items grouped by category. Filter by function.
3. **Item:** amounts, share slider with both amounts shown in rupees, payments, instalments, receipt photos, vendor link.
4. **Who pays:** bride's side and groom's side, with share, paid and still to pay.
5. **Coming up:** instalments by date.
6. **Activity:** plain sentences, such as "Kasun changed Hotel from Rs. 1,500,000 to Rs. 1,650,000".

On a phone, adding a payment takes at most three taps after opening the item.

## Acceptance criteria

- **Calculations:** the worked example gives exactly those results.
- **Rounding:** Given Rs. 100.01 at 50%, then one side is Rs. 50.01 and the other Rs. 50.00.
- **BUD-2:** Given an accepted link, when someone else opens it, then it says the invitation is already used.
- **BUD-4:** Given I already have an active wedding, when I accept another invitation, then it is refused with an explanation.
- **BUD-9:** Given both open Hotel, when she saves 1,650,000 and he then saves 1,600,000, then he sees her value beside his before anything changes.
- **BUD-10:** Given both have the budget open, when one adds a payment, then the other's totals change within three seconds.
- **BUD-14:** Given the same `BookingConfirmed` arrives twice, then there is one item.
- **Access:** Given a third account, when it asks for this wedding by id, then the answer is `404`.

## Build steps

1. Wedding, functions, invitation and joining.
2. Budget items and calculations, with the worked example as the first test.
3. Payments, shares and the "Who pays" screen.
4. Version conflicts, live updates and activity history.
5. Instalments and reminders.
6. Checklist, receipts and spreadsheet download.
7. Booking events, when `marketplace` exists.

## Open questions

| Question | Default until answered |
| --- | --- |
| Should parents be able to see the budget? | Not in version 1 |
| Should couples abroad see another currency? | LKR only |

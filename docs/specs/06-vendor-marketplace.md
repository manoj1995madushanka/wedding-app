# 06 Vendor marketplace

Module `marketplace`. The shared part of all four vendor features: vendor sign-up, listings, search, enquiries, quotes, bookings and reviews. The four category specs add only what is different:

- [07 Hotels](07-hotels.md)
- [08 Photographers](08-photographers.md)
- [09 Event coordinators](09-event-coordinators.md)
- [10 Music providers](10-music-providers.md)

Build this spec together with one category first (hotels), then add the others.

## Decisions from the product owner

- Couples send an enquiry, the vendor replies with a quote, and the couple accepts. Money goes directly from couple to vendor.
- All vendors list for free at launch. A paid "featured" plan is prepared but switched off.

## Scope

**In version 1:** vendor accounts, listings with packages and photos, calendar, search and compare, enquiry with messages, quotes, booking confirmation, reviews, business badge.

**Later:** online payment, commission, featured plan, vendor staff accounts, calendar sync, automatic price rules.

## Domain model

**Vendor** (aggregate): `accountId`, `businessName`, `about`, `phone`, `whatsapp`, `email`, `website`, `registrationNumber` (optional), `verifiedAt`, `status`.

**Listing** (aggregate): `vendorId`, `category`, `title`, `description`, `homeDistrict`, `address` and map position (optional), `serviceDistricts[]`, `details` (depends on category), `packages[]`, `photos[]` (3 to 30), `videoLinks[]`, `priceFrom`, `priceUnit`, `status`, `ratingAverage`, `ratingCount`, `replyTimeHours`.

- `category`: `HOTEL`, `PHOTOGRAPHER`, `EVENT_COORDINATOR`, `MUSIC_PROVIDER`
- `priceUnit`: `PER_PLATE`, `PER_FUNCTION`, `PER_HOUR`
- `status`: `DRAFT`, `IN_REVIEW`, `PUBLISHED`, `PAUSED`, `SUSPENDED`
- `details` is one Java record per category behind a sealed interface, saved as JSONB. Fields used in search filters also get their own indexed column.

**VendorPackage:** `name`, `description`, `price`, `priceUnit`, `included[]`, `extras[]` with prices, `details` by category.

**BookableUnit** (aggregate): `listingId`, `name`, `slotsTaken`. A slot is a date plus `DAY` or `NIGHT`; a full day takes both. A slot is `BLOCKED` by the vendor or `BOOKED` by a booking.

**Enquiry** (aggregate): `weddingId`, `listingId`, `functionType`, `date` (or two or three possible dates), `slot`, `guestCount`, `budgetMin`, `budgetMax`, `details` by category, `budgetItemId` (optional), `messages[]`, `quotes[]`, `status`.

**Quote:** `number`, `lines[]` (`description`, `quantity`, `unitPrice`, `total`), `discount`, `total`, `chargesNote`, `depositAmount`, `instalments[]`, `validUntil`, `terms`, `bookableUnitId`, `slot`.

**Booking** (aggregate): `enquiryId`, `quoteNumber`, `bookableUnitId`, `date`, `slot`, `agreedAmount`, `instalments[]`, `status` (`CONFIRMED`, `CANCELLED_BY_COUPLE`, `CANCELLED_BY_VENDOR`, `COMPLETED`).

**Review** (aggregate): `bookingId`, `stars` (1 to 5), `text`, `vendorReply`, `status`.

Events: `ListingPublished`, `EnquirySent`, `QuoteSent`, `QuoteAccepted`, `BookingConfirmed`, `BookingCancelled`, `ReviewPublished`.

### Enquiry states

```mermaid
stateDiagram-v2
  [*] --> SENT
  SENT --> QUOTED: vendor sends quote
  SENT --> DECLINED: vendor not available
  SENT --> EXPIRED: 14 days without answer
  QUOTED --> QUOTED: new quote replaces the old
  QUOTED --> ACCEPTED: couple accepts
  QUOTED --> EXPIRED: quote no longer valid
  ACCEPTED --> BOOKED: vendor confirms date
  ACCEPTED --> QUOTED: vendor cannot confirm, or 48 hours pass
  SENT --> WITHDRAWN: couple withdraws
  QUOTED --> WITHDRAWN: couple withdraws
```

Accepting a quote does not hold the date. Only the vendor's confirmation does. This prevents two couples both believing they have the same hall.

## Rules

### Vendors and listings

| Id | Rule |
| --- | --- |
| VEN-1 | Any account can add one vendor business. It can have many listings, each in one category. |
| VEN-2 | A listing needs three photos, a starting price, a home district and one package before review. |
| VEN-3 | An administrator approves new listings. Later changes go live at once, except title, description and photos, which are reviewed. |
| VEN-4 | A "Verified business" badge needs a registration document checked by an administrator. Vendors without one can still list. |
| VEN-5 | Every price says what it covers. If service charge or taxes are extra, the listing and the quote must say so beside the price. |
| VEN-6 | Vendor phone numbers appear after the couple sends an enquiry. This keeps a record of the introduction, which a paid plan will need later. |
| VEN-7 | Descriptions may not contain phone numbers, emails or links. There is a separate website field. |
| VEN-8 | A paused listing is hidden from search. Its open enquiries continue. |

### Search

| Id | Rule |
| --- | --- |
| VEN-9 | Everyone can search and view listings, even without an account. These pages may be indexed by search engines. |
| VEN-10 | Shared filters: category, district (home or served), date and slot, price range, minimum rating, verified, text. Category specs add more. |
| VEN-11 | Filtering by date removes listings with no free unit, and marks those that never update their calendar as "Ask for availability". |
| VEN-12 | Default order: listings that match the most filters, then rating with a correction for few reviews, then newest. No vendor can pay to change it while the featured plan is off. |
| VEN-13 | When the featured plan is on, at most two featured results appear per page, always labelled "Featured". |
| VEN-14 | A couple can compare up to four listings of the same category side by side. |

### Enquiry, quote, booking

| Id | Rule |
| --- | --- |
| VEN-15 | Sending an enquiry needs an account with a wedding. If there is none, a short form creates it. |
| VEN-16 | One enquiry can go to up to five listings in the same category. Each vendor gets a separate enquiry and cannot see the others. |
| VEN-17 | The vendor sees first names, function, date, guests, budget range and message. The couple's phone number is included only if they tick it. |
| VEN-18 | Bride and groom see the same enquiries. Either can write, accept or withdraw. |
| VEN-19 | The vendor is reminded after one and three days without an answer. |
| VEN-20 | A quote's total is worked out by the server from its lines. A sent quote cannot be edited; a new one replaces it, and old ones stay readable. |
| VEN-21 | A quote is valid for 3 to 60 days, 14 by default. An expired quote cannot be accepted. |
| VEN-22 | The database guarantees that a slot of a bookable unit is taken only once. If two confirmations race, the second gets `409 SLOT_TAKEN`. |
| VEN-23 | A confirmed booking sends `BookingConfirmed`, and the budget item appears for the couple ([BUD-14](05-wedding-budget.md)). |
| VEN-24 | Either side can cancel with a reason, which frees the slot. The platform shows the deposit terms from the quote and takes no side in refunds. |
| VEN-25 | Every accept and confirm screen says: "You pay the vendor directly. This site does not hold your money." |

### Reviews

| Id | Rule |
| --- | --- |
| VEN-26 | Only a couple with a confirmed booking can review, once, from the day after the function until 180 days later. |
| VEN-27 | The vendor can reply once. A vendor cannot remove a review, but can report it. |
| VEN-28 | `CANCELLED_BY_VENDOR` within 30 days of the function is counted and shown on the listing for a year. |

## API

| Call | Purpose |
| --- | --- |
| `GET /listings?category=&district=&date=&slot=&priceMax=...` | Search |
| `GET /listings/{id}`, `GET /listings/{id}/availability?month=` | View |
| `POST /vendors`, `PATCH /vendors/mine` | Business |
| `POST /vendors/mine/listings`, `PATCH`, `POST .../submit`, `/pause` | Listings |
| `POST /listings/{id}/packages`, `/photos`, `/units` | Contents |
| `PUT /units/{id}/slots` | Block or free dates |
| `POST /enquiries` | `{listingIds[], functionId, date, slot, guestCount, ...}` |
| `GET /enquiries`, `GET /enquiries/{id}`, `POST .../messages` | Both sides |
| `POST /enquiries/{id}/quotes`, `/decline`, `/withdraw` | Answer |
| `POST /quotes/{id}/accept`, `POST /quotes/{id}/confirm` | Agree |
| `POST /bookings/{id}/cancel`, `POST /bookings/{id}/review` | After |
| `GET /admin/listings/review-queue`, `POST /admin/vendors/{id}/verify` | Administrator |

## Screens

**Couple:** category page with filters, results, listing page, compare, enquiry form filled in from the wedding, "My vendors" board (asked, quoted, booked), quote view with accept.

**Vendor:** set-up guide, listing editor with preview, calendar, enquiry inbox with reply time, quote builder that starts from a package, bookings, reviews. It must work well on a phone, because many small vendors use only a phone.

**Administrator:** review queue, verification, reports.

## Acceptance criteria

- **VEN-11:** Given a hall booked for the night of 12 June, when I search for that date and `NIGHT`, then a hotel with only that hall is not listed; with `DAY` it is.
- **VEN-16:** Given I ask three photographers together, then three separate enquiries exist and no vendor sees another's name.
- **VEN-20:** Given lines of 250 × 6,500 and 1 × 75,000 with a discount of 50,000, then the total is 1,650,000.
- **VEN-22:** Given two accepted quotes for the same hall and night, when both are confirmed at the same moment, then exactly one booking exists and the other vendor action gets `SLOT_TAKEN`.
- **VEN-23:** Given a booking is confirmed, then the couple's budget shows the item with the agreed amount and instalments.
- **VEN-26:** Given no booking, when I try to review, then it is refused.
- **Access:** Given vendor A, when it opens vendor B's enquiry by id, then the answer is `404`.

## Build steps

1. Vendor, listing, packages, photos, review queue.
2. Public search and listing page.
3. Bookable units and calendar with the database guarantee.
4. Enquiry, messages and `WeddingLookup`.
5. Quotes, accept, confirm, booking events, connection to the budget.
6. Reviews, reply time, reminders.
7. Featured plan behind a switch that is off.

## Open questions

| Question | Default until answered |
| --- | --- |
| Who finds the first vendors? The site needs enough per district to be useful | You add them by hand through the administrator screens before launch |
| Should vendor phone numbers be visible to everyone? | No, only after an enquiry (VEN-6) |

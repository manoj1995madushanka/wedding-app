# 09 Event coordinators

Category `EVENT_COORDINATOR` of the [vendor marketplace](06-vendor-marketplace.md). Helps couples find a person or company to organise a function. Everything in spec 06 applies; this file adds the differences.

## Listing details

| Field | Values |
| --- | --- |
| `serviceLevels[]` | See below |
| `services[]` | Vendor selection, budget control, decoration design, guest list and invitations, timeline, on-the-day team, transport, legal papers for foreign couples, destination weddings |
| `traditions[]` | Sinhala Buddhist, Hindu, Christian, Muslim, civil, mixed |
| `experienceYears`, `functionsDone`, `teamSize` | Numbers |
| `languages[]` | Sinhala, Tamil, English, other |
| `guestRange` | Smallest and largest function handled |

Service levels, so that couples can compare like with like:

| Level | What the couple gets |
| --- | --- |
| `DAY` | Takes over the finished plan and runs the function day |
| `MONTH` | Joins about a month before, confirms vendors and runs the day |
| `FULL` | Plans from the start, including finding vendors |

**Coordination team** is this category's bookable unit. It takes the function date. A `DAY` slot and a `NIGHT` slot can be different couples only if the vendor allows it (`onePerDay`, default yes).

## Packages

Each package has one `serviceLevel`. `priceUnit` is `PER_FUNCTION`. A package may instead be priced as a percentage of the wedding budget: `percentOfBudget` with a minimum fee. Package details: `meetings`, `staffOnDay`, `hoursOnDay`, `functionsCovered[]`.

## Extra enquiry fields

Service level, functions to cover, what is already booked (filled in from the couple's bookings on this site, and they can untick any), tradition, main worries as free text.

## Rules

| Id | Rule |
| --- | --- |
| COO-1 | A listing must have a package for every service level it offers. |
| COO-2 | A percentage price always shows its minimum and one worked example for the couple's budget range. The quote must be a fixed amount in rupees. |
| COO-3 | The coordinator never sees the couple's budget. They see only what the couple writes in the enquiry. |
| COO-4 | Coordinators must say in the listing whether they take commission from vendors they recommend. It is shown as "Takes vendor commission: yes or no". |
| COO-5 | The quote must list what is not included. |
| COO-6 | With `onePerDay`, one booking takes both slots of that date. |

## Search filters

Service level, tradition, guest count, language, destination weddings, takes commission, price.

## Acceptance criteria

- **COO-1:** Given a listing offers `FULL` without a `FULL` package, when submitted, then it is refused and names the missing package.
- **COO-2:** Given 8% with a minimum of Rs. 150,000 and a budget range up to Rs. 3,000,000, then the example shows Rs. 240,000; for Rs. 1,000,000 it shows the minimum, Rs. 150,000.
- **COO-3:** Given a booked coordinator, when they ask for the couple's budget through the API, then the answer is `404`.
- **COO-6:** Given `onePerDay` and a night booking, then the day slot is not available either.

## Later

A booked coordinator could get limited access to the couple's plan, chosen by the couple. This needs a permission design first, so it is not in version 1.

## Build steps

1. Details, service levels, packages with percentage pricing.
2. Filters and `onePerDay`.
3. Enquiry with existing bookings, and quote additions.

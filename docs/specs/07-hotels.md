# 07 Hotels

Category `HOTEL` of the [vendor marketplace](06-vendor-marketplace.md). Helps couples find a hotel, reception hall, villa or garden for a function. Everything in spec 06 applies; this file adds the differences.

## Listing details

| Field | Values |
| --- | --- |
| `venueType` | Hotel, reception hall, restaurant, villa, garden or beach, community hall |
| `starClass` | 1 to 5, or not classified |
| `cuisines[]` | Sri Lankan, Western, Chinese, Indian, Seafood, Vegetarian |
| `halal` | Certified, available on request, not available |
| `alcohol` | Served by venue, couple may bring with corkage fee, couple may bring free, not allowed |
| `outsideVendors` | Free choice, allowed with a fee, only the venue's list |
| `rooms` | Number of guest rooms, whether a couple's room is included, group rate note |
| `parkingSpaces`, `generator`, `airConditioned`, `wheelchairAccess`, `changingRoom` | Number or yes/no |
| `latestFinish` | Time the function must end |

**Hall** is this category's bookable unit: `name`, `guestsMin`, `guestsMax`, `setting` (indoor, outdoor, both), `poruwaSpace` (yes/no), `danceFloor` (yes/no), `areaSqFt`, `pillarFree` (yes/no), `photos[]`.

## Packages

`priceUnit` is `PER_PLATE`. Package details: `menu[]` by course, `guestsMin` that will be charged, `slots` (day, night), `included[]` chosen from poruwa, oil lamp, cake structure, table decoration, welcome drink, sound system, couple's room, first anniversary dinner, homecoming discount.

The listing's `priceFrom` is the cheapest active package per plate.

## Extra enquiry fields

Number of guests (required), hall choice (optional), menu preference, vegetarian count, rooms needed, whether alcohol is wanted, whether homecoming is wanted at the same place.

## Rules

| Id | Rule |
| --- | --- |
| HOT-1 | Search by guest count shows a hotel only if one of its halls fits that number, and shows which hall. |
| HOT-2 | Availability is per hall and slot. The hotel is free if any fitting hall is free. |
| HOT-3 | A hotel can mark halls that join together. Booking the joined hall takes every part, and booking one part takes the joined hall. |
| HOT-4 | The estimated total on the listing is `price per plate × the larger of guest count and minimum charged guests`. It is labelled "Estimate", with service charge and tax shown as included or not. |
| HOT-5 | If the date is a Poya day, the enquiry and listing show "Alcohol cannot be sold on Poya days". Administrators enter the Poya dates each year. |
| HOT-6 | A quote must state the minimum charged guests, the price per extra guest, and the last day to change the number. |
| HOT-7 | If outside vendors are restricted, the listing says so near the price, because it affects the photographer and music choices. |

## Search filters

Guest count, venue type, star class, indoor or outdoor, price per plate, halal, alcohol, outside vendors, poruwa space, guest rooms, parking.

## Acceptance criteria

- **HOT-1:** Given halls for 50 to 150 and 200 to 400 guests, when I search for 175 guests, then the hotel is not shown; for 250 it is shown with the larger hall.
- **HOT-3:** Given halls A and B join into AB, when A is booked for a night, then AB is not available that night and B is.
- **HOT-4:** Given Rs. 6,500 a plate and a minimum of 200 guests, when I enter 150 guests, then the estimate is Rs. 1,300,000 and the minimum is explained.
- **HOT-5:** Given an enquiry on a Poya date, then the notice shows to the couple and the hotel.

## Build steps

1. Hotel details, halls and packages.
2. Filters, guest fit and estimate.
3. Joined halls and Poya dates.
4. Enquiry and quote additions.

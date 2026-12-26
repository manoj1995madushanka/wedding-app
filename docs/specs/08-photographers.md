# 08 Photographers

Category `PHOTOGRAPHER` of the [vendor marketplace](06-vendor-marketplace.md). Helps couples find photographers and videographers. Everything in spec 06 applies; this file adds the differences.

## Listing details

| Field | Values |
| --- | --- |
| `services[]` | Photography, video, drone, photo booth, live streaming |
| `styles[]` | Traditional, documentary, fine art, cinematic, fashion |
| `experienceYears`, `weddingsDone` | Numbers |
| `languages[]` | Sinhala, Tamil, English |
| `deliveryDays` | Days until edited photos are delivered |
| `rawFiles` | Included, for a fee, not given |
| `travel` | `freeDistricts[]`, `fee per other district` or "ask" |

**Photo team** is this category's bookable unit: `name`, `photographers`, `videographers`. A studio with three teams can take three weddings at once.

**Album** (3 to 12 per listing): `title`, `functionType`, `district`, `photos[]` (up to 40), `consentConfirmed`.

## Packages

`priceUnit` is `PER_FUNCTION`. Package details: `hours`, `photographers`, `videographers`, `preShoot` (none, half day, full day), `editedPhotos` (number), `prints[]`, `albumPages`, `albumSize`, `videoMinutes`, `drone`, `functionsCovered[]`.

## Extra enquiry fields

Functions to cover (wedding, homecoming, engagement, pre-shoot), hours needed, place of each function, style, services.

## Rules

| Id | Rule |
| --- | --- |
| PHO-1 | A photographer appears in search for a district only if they serve it. The travel fee for that district shows on the result. |
| PHO-2 | The listing is free on a date if at least one team is free. |
| PHO-3 | A booking for several functions takes a slot for each date, all or nothing. |
| PHO-4 | For each album, the vendor confirms that the couple agreed to show the photos. A person in a photo can report it, and it is hidden while an administrator checks. |
| PHO-5 | Photos carry no hidden location data, as for all uploads. Vendors may add their own visible watermark before upload. |
| PHO-6 | A quote must state the delivery date for photos, album and video, the number of edited photos, and who keeps the raw files. |
| PHO-7 | If the couple booked a hotel here that restricts outside vendors, the enquiry form shows that note (HOT-7). |

## Search filters

Services, style, price, team size, pre-shoot included, drone, delivery time, language.

## Acceptance criteria

- **PHO-1:** Given a photographer in Colombo who charges Rs. 15,000 for Kandy, when I search in Kandy, then the result shows "+ Rs. 15,000 travel".
- **PHO-2:** Given two teams and one booking on 12 June, when I search for 12 June, then the listing is available; after a second booking it is not.
- **PHO-3:** Given the wedding date is free and the homecoming date is taken, when the vendor confirms both, then nothing is booked and the problem date is named.
- **PHO-4:** Given an album without `consentConfirmed`, when the vendor submits, then it is refused.

## Build steps

1. Details, teams, packages, albums.
2. Filters and travel fee.
3. Bookings over several dates.
4. Enquiry and quote additions.

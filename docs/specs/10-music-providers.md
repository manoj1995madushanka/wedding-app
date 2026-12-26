# 10 Music providers

Category `MUSIC_PROVIDER` of the [vendor marketplace](06-vendor-marketplace.md). Helps couples find party music and also the traditional performers of a poruwa ceremony. Everything in spec 06 applies; this file adds the differences.

## Listing details

| Field | Values |
| --- | --- |
| `kind` | See below. One listing has one kind |
| `genres[]` | Sinhala, baila, Hindi, Tamil, English pop, western classical, jazz, calypso, electronic, traditional |
| `languages[]` | Sinhala, Tamil, English, Hindi |
| `performers` | Number of people on stage |
| `ownSound`, `ownLights` | Yes, for a fee, no |
| `soundForGuests` | Largest number of guests their sound system suits |
| `stageNeeds` | Space, power, set-up time |
| `videoLinks[]` | At least one video or audio sample is required |

| Kind | Used for |
| --- | --- |
| `BAND`, `DJ`, `SOLO_OR_DUO` | Reception and party |
| `DRUMMERS_AND_DANCERS` | Procession and poruwa ceremony, such as Kandyan or low-country groups |
| `JAYAMANGALA_SINGERS` | Jayamangala Gatha at the poruwa ceremony |
| `ASHTAKA_RECITER` | Reciting ashtaka and leading the poruwa ceremony |
| `NADASWARAM_AND_THAVIL` | Hindu ceremonies |
| `CHOIR_OR_STRINGS` | Church ceremonies |

The search page groups these as "Ceremony" and "Party", because couples often need one of each.

**Act** is this category's bookable unit: one band, one DJ or one group. A company with three DJs has three acts.

## Packages

`priceUnit` is `PER_FUNCTION` or `PER_HOUR`. Package details: `hours`, `sets`, `breakMinutes`, `performers`, `sound` (yes/no), `lights` (yes/no), `extraHourPrice`.

## Extra enquiry fields

Moment (ceremony, reception, party), start and end time, indoor or outdoor, whether the venue has a sound system, song wishes, songs not to play. The place comes from the couple's hotel booking if there is one.

## Rules

| Id | Rule |
| --- | --- |
| MUS-1 | A listing cannot be submitted without a sample that plays. |
| MUS-2 | Ceremony performers may take several short bookings in one slot. The vendor sets `bookingsPerSlot` (default 1). The database counts them safely. |
| MUS-3 | For `PER_HOUR`, the estimate is `hours × price`, with the minimum hours shown. |
| MUS-4 | If the requested end time is after the hotel's `latestFinish`, the enquiry form shows a warning. It does not block. |
| MUS-5 | The quote must state playing hours, breaks, price per extra hour, who brings sound and lights, and meals or transport expected. |
| MUS-6 | A named band must say in the quote which members or how many will come, so the couple gets the act they heard. |
| MUS-7 | Samples are links to YouTube, Facebook or SoundCloud. The site does not store recordings of songs, which avoids copyright trouble. |

## Search filters

Ceremony or party, kind, genre, language, own sound, guest count the sound suits, price, performers.

## Acceptance criteria

- **MUS-1:** Given no sample link, when submitted, then it is refused.
- **MUS-2:** Given `bookingsPerSlot` is 2, when a third booking for the same morning is confirmed, then it gets `SLOT_TAKEN`.
- **MUS-3:** Given Rs. 20,000 an hour and a minimum of 3 hours, when I ask for 2 hours, then the estimate is Rs. 60,000 with the minimum explained.
- **MUS-4:** Given the hotel must finish at 23:30, when I ask for music until 00:30, then a warning shows and I can still send.

## Build steps

1. Details, kinds, acts and samples.
2. Filters with the Ceremony and Party groups.
3. Several bookings per slot.
4. Enquiry and quote additions.

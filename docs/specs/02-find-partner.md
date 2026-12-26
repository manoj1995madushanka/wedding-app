# 02 Find partner

Module `matrimony`. People publish a partner profile, search for others, and ask permission to see contact details. It covers the same need as [poruwa.lk](https://www.poruwa.lk/), with a free level that Poruwa does not have.

## Decisions from the product owner

- Joining is free. Free members explore free profiles, without photos and without contact details.
- A plan lets a member also view paid profiles.
- Contact details show only if the profile's manager has agreed to show them. Otherwise the viewer sees a **Request contact** button, which notifies the manager.
- Each manager chooses who sees photos: all paid members, or only people they approve.
- Caste is optional, hidden by default, and never a search filter.

## Scope

**In version 1:** profiles for yourself or a family member, photos, partner preferences, search, suggestions, shortlist, access requests, block and report, identity badge, administrator review.

**Later:** chat, video calls, several profiles on one account, printed or postal replies, success stories.

## Who sees what

This table is the heart of the feature. The server applies it to every response.

| Viewer | Free profile | Paid profile |
| --- | --- | --- |
| Visitor without account | Nothing | Nothing |
| Free member | Profile text. Photos and contact shown as locked | Not viewable. Search shows only how many more profiles a plan would open |
| Paid member | Profile text. Photos and contact follow the manager's settings | Same |
| Administrator reviewing | Everything, and each view is logged | Same |

For a paid member, the manager's settings decide the rest:

| Setting | Value | Paid member sees |
| --- | --- | --- |
| `contactVisibility` | `PAID_MEMBERS` | Contact details |
| | `ON_REQUEST` (default) | **Request contact** button |
| `photoVisibility` | `PAID_MEMBERS` | Photos |
| | `ON_REQUEST` (default) | Photo count and a **Request photos** button |

## Domain model

**PartnerProfile** (aggregate)

| Group | Fields |
| --- | --- |
| Management | `managerAccountId`, `managedBy` (`SELF`, `PARENT`, `SIBLING`, `RELATIVE`, `FRIEND`), `candidatePhone`, `candidateConfirmedAt` |
| Basic | `lookingFor` (`BRIDE`, `GROOM`), `gender`, `shownName`, `birthDate`, `heightCm`, `civilStatus` (`NEVER_MARRIED`, `DIVORCED`, `WIDOWED`, `SEPARATED`), `childrenCount` |
| Background | `religion`, `ethnicity`, `motherTongue`, `caste` (optional), `casteVisible` (default false) |
| Place | `residenceCountry`, `residenceDistrict` (if in Sri Lanka), `homeDistrict`, `visaStatus` (optional, if abroad) |
| Education and work | `educationLevel`, `professionGroup`, `professionTitle` |
| Lifestyle, all optional | `diet`, `smoking`, `alcohol` |
| Text | `about` (100 to 2,000 characters), `family` (optional) |
| Contact | `contactName`, `contactRelation`, `phones` (1 to 3), `whatsapp`, `email` |
| Settings | `contactVisibility`, `photoVisibility`, `horoscopeMatchAllowed` |
| State | `status`, `publishedAt`, `lastActiveAt`, `identityVerifiedAt`, `version` |

Fixed option lists are stored as codes with English and Sinhala labels:

- `religion`: Buddhist, Hindu, Muslim, Roman Catholic, Other Christian, No religion, Other
- `ethnicity`: Sinhalese, Sri Lankan Tamil, Indian Tamil, Sri Lankan Moor, Malay, Burgher, Mixed, Other
- `educationLevel`: Up to O/L, A/L, Diploma, Bachelor's degree, Postgraduate, Professional qualification
- `professionGroup`: Medical, Engineering, IT, Teaching, Banking and finance, Law, Government, Armed forces and police, Business owner, Skilled trade, Agriculture, Student, Not working, Other

**ProfilePhoto:** up to six, one main. `reviewStatus`: `PENDING`, `APPROVED`, `REJECTED`.

**PartnerPreferences:** age range, height range, religions, ethnicities, civil statuses, districts, countries, education levels, profession groups. Each is "any" unless set.

**AccessRequest** (aggregate): `requesterProfileId`, `targetProfileId`, `type` (`CONTACT`, `PHOTOS`, `HOROSCOPE`), `message` (up to 300 characters), `status`, `decidedAt`.

**Others:** `ShortlistEntry`, `Block`, `Report`, `ContactView` (who saw which contact details, and when).

### Profile states

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> AWAITING_CANDIDATE: submitted for someone else
  DRAFT --> IN_REVIEW: submitted for self
  AWAITING_CANDIDATE --> IN_REVIEW: candidate confirms
  AWAITING_CANDIDATE --> CLOSED: candidate refuses
  IN_REVIEW --> PUBLISHED: approved
  IN_REVIEW --> DRAFT: changes needed
  PUBLISHED --> HIDDEN: manager hides
  HIDDEN --> PUBLISHED: manager shows
  PUBLISHED --> SUSPENDED: administrator
  SUSPENDED --> PUBLISHED: administrator
  PUBLISHED --> CLOSED: found a partner or left
  HIDDEN --> CLOSED
  CLOSED --> [*]: erased after 30 days
```

### Access request states

`PENDING` becomes `APPROVED`, `DECLINED`, `WITHDRAWN` or `EXPIRED` (after 30 days). `APPROVED` can become `REVOKED`.

## Rules

### Profile

| Id | Rule |
| --- | --- |
| PAR-1 | The candidate must be at least 18 on the day of submission. |
| PAR-2 | One account has at most one profile that is not `CLOSED`. |
| PAR-3 | If someone else manages the profile, the candidate must confirm by a one-time link sent to the candidate's own phone before review. The page explains what is published and records the candidate's own consent. The phone must differ from the manager's. |
| PAR-4 | `gender`, `lookingFor` and `residenceCountry` cannot change after publishing. `birthDate`, `religion`, `ethnicity`, `civilStatus` and `heightCm` can change within three days of publishing. After that, support must change them. |
| PAR-5 | Others see age, never the birth date. |
| PAR-6 | `shownName` can be a first name or initials. The full name is never shown. |
| PAR-7 | `about`, `family`, `shownName`, `professionTitle` and request messages may not contain phone numbers, emails, links or social media names, including numbers written with spaces or as words. |
| PAR-8 | New profiles, and later changes to text or photos, go to administrator review. The last approved version stays visible meanwhile. |
| PAR-9 | A closed profile is erased after 30 days. |
| PAR-10 | The identity badge needs a NIC or passport photo checked by an administrator. The image is deleted within seven days of the decision; only the result and date are kept. |

### Viewing

| Id | Rule |
| --- | --- |
| PAR-11 | Whether a profile is free or paid is worked out from the manager's membership at the moment of viewing. It is never stored as a fixed label. |
| PAR-12 | A free member opening a paid profile gets `403 MEMBERSHIP_REQUIRED` with no profile data. |
| PAR-13 | Locked photos and contact details are absent from the response. It carries only a state: `LOCKED`, `REQUESTABLE`, `REQUESTED`, `DECLINED` or `VISIBLE`, plus the photo count. No blurred photo is sent. |
| PAR-14 | When a membership ends, the profile becomes a free profile and free members can find it. The manager is told 7 days and 1 day before, with the choice to hide it instead. |
| PAR-15 | `caste` is returned only if `casteVisible` is true. It cannot be used to filter, sort or suggest. |
| PAR-16 | Every view of contact details is recorded, and the manager can see who viewed them. |

### Search and suggestions

| Id | Rule |
| --- | --- |
| PAR-17 | Filters: age, height, religion, ethnicity, civil status, country, district, education level, profession group, managed by, identity verified, has photos. |
| PAR-18 | Search, suggestions and shortlist follow the "Who sees what" table, so free members get only free profiles. Results include only `PUBLISHED` profiles of the gender searched for, without the viewer's own, and without anyone blocked in either direction. |
| PAR-19 | Sort by newest (default) or recently active. Activity is shown only as "this week" or "this month". |
| PAR-20 | Suggestions are profiles that meet all of my preferences and whose preferences I meet, newest first. If there are fewer than ten, add those that meet only mine, marked "You are outside some of their preferences". |

### Access requests

| Id | Rule |
| --- | --- |
| PAR-21 | Only a paid member with a published profile can send a request, so the other side can see who is asking. |
| PAR-22 | While a request is pending or approved, its receiver may read the sender's profile text, even if the receiver is a free member. Photos and contact stay locked for free members. |
| PAR-23 | Free members can receive, approve and decline requests. |
| PAR-24 | Approval reveals only what was asked for, only to that sender. It does not reveal the sender's contact details to the receiver. |
| PAR-25 | One pending request per type between two profiles. After a decline, the sender cannot ask again for 90 days. |
| PAR-26 | At most 20 new requests a day per sender. |
| PAR-27 | A manager can revoke an approval. The screen says honestly that details already seen cannot be taken back. |
| PAR-28 | Requests from people outside my preferences go to a separate tab and send no SMS. |
| PAR-29 | An approval stops working while the sender has no active membership, and works again after renewal. |
| PAR-30 | Blocking is silent, removes both people from each other's results, and ends all requests between them. |
| PAR-31 | A profile with three open reports from different accounts is hidden until an administrator checks it. |

## API

| Call | Purpose |
| --- | --- |
| `POST /partner-profiles`, `GET/PATCH /partner-profiles/mine` | Create and edit |
| `POST /partner-profiles/mine/submit`, `/hide`, `/show`, `/close` | Change state |
| `POST /partner-profiles/mine/photos`, `PATCH`, `DELETE .../photos/{id}` | Photos |
| `PUT /partner-profiles/mine/preferences` | Partner preferences |
| `GET /candidate-confirmations/{token}`, `POST` | Candidate agrees or refuses, no login needed |
| `GET /partner-profiles?ageMin=&ageMax=&religion=&district=...` | Search: `{items, nextCursor, moreWithPlan}` |
| `GET /partner-profiles/suggestions` | Suggestions |
| `GET /partner-profiles/{id}` | One profile |
| `PUT/DELETE /shortlist/{profileId}`, `GET /shortlist` | Shortlist |
| `POST /access-requests`, `GET /access-requests?box=received` | Send and list |
| `POST /access-requests/{id}/approve`, `/decline`, `/withdraw`, `/revoke` | Decide |
| `POST /partner-profiles/{id}/match-report` | Check porondam with this profile, through `HoroscopeApi` |
| `PUT /blocks/{profileId}`, `POST /reports` | Safety |
| `GET /admin/review-queue`, `POST /admin/reviews/{id}` | Administrator |

Example for a paid member, contact on request:

```json
{
  "id": "0197f3a2-...",
  "shownName": "S. Perera",
  "age": 28,
  "district": "KANDY",
  "professionGroup": "MEDICAL",
  "photos": { "state": "REQUESTABLE", "count": 3, "items": [] },
  "contact": { "state": "REQUESTABLE" },
  "horoscope": { "state": "MATCH_AVAILABLE" }
}
```

## Screens

1. **Create profile:** six short steps that save as you go: who it is for, basics, background, education and work, about and photos, privacy settings. The privacy step shows a preview of what a free member and a paid member will see.
2. **Search:** results as cards; filters in a side panel on desktop and a full-screen sheet on phones. For free members, one line at the end: "124 more profiles with a plan".
3. **Profile page:** photos or a locked panel, facts, about, preferences, and the action bar: Request contact, Check porondam, Shortlist, more (block, report).
4. **Requests:** Received, Outside my preferences, Sent.
5. **My profile:** state, preview, who viewed my contact details, hide, close.
6. **Administrator review:** new and changed items side by side with the last approved version, with reasons to choose from.

## Notifications

| Event | Sent to | Channels |
| --- | --- | --- |
| Candidate confirmation | Candidate | SMS |
| Approved, or changes needed | Manager | In-app, email |
| New access request | Receiver | In-app, email, SMS (at most one a day) |
| Request approved | Sender | In-app, email |
| Request declined | Sender | In-app only, neutral words |
| Membership ends soon | Manager | In-app, email |

## Acceptance criteria

- **PAR-3:** Given a mother creates a profile for her son, when she submits, then he gets an SMS and the profile stays invisible until he agrees.
- **PAR-7:** Given `about` contains "call me o77 one two three", when I save, then the text is refused and the phrase is marked.
- **PAR-11, PAR-14:** Given a paid profile whose membership ended a minute ago, when a free member searches, then it appears without photos or contact.
- **PAR-12:** Given a free member with the direct link to a paid profile, when they open it, then the response body contains no profile field.
- **PAR-13:** Given a free member opens a free profile with three photos, then the response has state `LOCKED`, count 3 and no image link.
- **Contact, open:** Given `contactVisibility` is `PAID_MEMBERS`, when a paid member opens the profile, then contact details show and the view is recorded.
- **Contact, on request:** Given `ON_REQUEST`, when a paid member presses **Request contact**, then the manager is notified and the button shows "Requested".
- **PAR-24:** Given a contact request was approved, when the sender opens the profile, then contact shows but photos stay on request.
- **PAR-22:** Given a free member received a request from a paid member, when they open the sender's profile, then text shows and photos are locked. After they decline, the profile is no longer viewable.
- **PAR-29:** Given an approved request, when the sender's membership ends, then contact details are hidden from the sender.

## Build steps

1. Profile draft, option lists, consent for sensitive fields, validation.
2. Candidate confirmation, administrator review, states.
3. Viewing policy as one tested class `ProfileViewPolicy(viewer, profile, request)`. Test every cell of the two tables above.
4. Search with database indexes, then suggestions and shortlist.
5. Photos with privacy settings.
6. Access requests and notifications.
7. Block, report, identity badge, contact view log.

Until [membership](03-membership.md) exists, use a test version of `MembershipApi.isPaid(accountId)`.

## Open questions

| Question | Default until answered |
| --- | --- |
| Should approval show contact details both ways? | No, only to the person who asked (PAR-24) |
| Should free members see that paid profiles exist? | Only a count |
| Should a parent manage profiles for two children on one account? | No, one profile per account |

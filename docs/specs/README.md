# Specs

What to build, feature by feature. Words with a special meaning are defined in [GLOSSARY.md](../../GLOSSARY.md).

## Build order

| Step | Spec | Feature | Needs |
| --- | --- | --- | --- |
| 1 | [00 Foundation](00-foundation.md) | Architecture, code layout, privacy, testing | |
| 2 | [01 Accounts](01-accounts.md) | Sign-up, login, consent | 00 |
| 3 | [02 Find partner](02-find-partner.md) | Profiles, search, contact requests | 01 |
| 4 | [03 Membership](03-membership.md) | Plans and bank transfer payments | 01, 02 |
| 5 | [04 Horoscope](04-horoscope.md) | Porondam and astrologer review | 01, 02 |
| 6 | [05 Wedding budget](05-wedding-budget.md) | Shared budget for bride and groom | 01 |
| 7 | [06 Vendor marketplace](06-vendor-marketplace.md) with [07 Hotels](07-hotels.md) | Shared vendor features, first category | 05 |
| 8 | [08 Photographers](08-photographers.md) | Second category | 06 |
| 9 | [09 Event coordinators](09-event-coordinators.md) | Third category | 06 |
| 10 | [10 Music providers](10-music-providers.md) | Fourth category | 06 |

## How to build with Claude

Each spec ends its main part with **Build steps**. Ask for one step at a time and check the result before the next. For example:

> Read docs/specs/00-foundation.md and docs/specs/02-find-partner.md. Build step 1 of 02 only. Write a test for each acceptance criterion it covers, named after the rule id. Run all tests before you finish.

Rule ids such as `PAR-12` never change meaning. If a rule is dropped, its number is not reused.

## Decided by the product owner

| Topic | Decision |
| --- | --- |
| Partner search | Free to join. Free members see free profiles without photos or contact. A plan opens paid profiles |
| Contact details | Shown if the profile's manager agreed, otherwise by **Request contact** |
| Photos | Each manager chooses: all paid members, or only people they approve |
| Caste | Optional, hidden by default, not a search filter |
| Vendors | Enquiry and quote. Couples pay vendors directly |
| Vendor fees | Free at launch, paid plan prepared but off |
| Horoscope | Automatic calculation, plus review by a human astrologer |
| Languages | English and Sinhala, ready for Tamil |
| Order | Find partner first, then horoscope, budget, vendors |
| Technology | Domain-driven design, Spring Boot, PostgreSQL, React |

## Assumed, please check

These were not discussed. Each spec works as written, but change them now if they are wrong.

| Assumption | Where |
| --- | --- |
| Paid members see free profiles as well as paid ones | 02 |
| Free members see only a count of the paid profiles they are missing | 02 |
| Approving a contact request shows the approver's details to the asker, not the other way round | PAR-24 |
| Free members can receive and answer requests, and may read the profile of the person asking | PAR-22, PAR-23 |
| When a plan ends, the profile becomes a free profile that free members can find | PAR-14 |
| When a parent creates a profile, the son or daughter must confirm by phone before it is published | PAR-3 |
| Checking porondam against a partner profile needs a plan; checking details you type yourself is free | HOR-10, HOR-11 |
| Members pay astrologers directly, as with vendors | 04 |
| No chat between members in version 1 | 02 |

## Needed before launch

| Item | Why | Blocks |
| --- | --- | --- |
| A payment provider that accepts a matrimony service, in writing | PayHere's rules exclude it ([ADR 0001](../adr/0001-payments-without-payhere.md)) | Card payments only |
| A Sri Lankan astrologer to approve the porondam tables | Public sources disagree or are incomplete | Horoscope release |
| A lawyer to check privacy, terms and refunds | Religion and ethnicity have special legal protection | Partner search release |
| Plan lengths and prices | None are decided | Taking payments |
| Product name and domain | The code uses `weddingapp` as a placeholder | Public release |
| SMS company and hosting country | Cost, delivery and data protection | Testing with real people |

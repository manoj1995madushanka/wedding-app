# 04 Horoscope matching

Module `horoscope`. Calculates porondam between a bride and a groom, and lets them ask a human astrologer to review the result.

## Read this first

Porondam rules differ between astrologers and traditions. The rule set below, `DASA_V1`, covers the ten main porondam. Its tables come from a documented Tamil Nadu rule set, because no public source found gives the full Sinhala calculation rules.

**A Sri Lankan astrologer must approve these tables before release.** The other ten of the twenty porondam have names and meanings in public sources but no calculation rules, so version 1 does not calculate them. It must not guess.

## Scope

**In version 1:** birth details or known nekatha as input, the ten Dasa Porondam, match report in both languages, matching against a partner profile, request to an astrologer.

**Later:** the full twenty (`VISI_V1`) once an astrologer supplies the rules, Kuja (Mars) checks, lagna and full chart drawing, auspicious times (nekath).

## Domain model

- **Horoscope** (aggregate): `accountId`, `label`, `source` (`BIRTH_DETAILS`, `KNOWN_NEKATHA`), `birthDate`, `birthTime`, `birthPlace`, `timeZone`, `nekatha` (1 to 27), `pada` (1 to 4), `rashi` (1 to 12), `boundaryWarning`, `handahanaFileId`.
- **MatchReport** (aggregate): `brideHoroscope` and `groomHoroscope` as copied values, `ruleSet`, `results[]`, `score`, `verdict`, `createdAt`. It never changes after creation.
- **PorondamResult** (value): `porondam`, `outcome` (`GOOD`, `MIDDLE`, `NOT_MATCHED`), `reasonCode`, `reasonValues`.
- **RuleSet** (value): `id`, `version`, `approvedBy`, `approvedAt`, tables. Stored as a versioned JSON file, not spread through code.
- **Astrologer** (aggregate) and **ReviewRequest** (aggregate): see "Astrologer review".

## Calculation

### From birth details to nekatha

1. Read birth date, time and place. Find the IANA time zone of the place.
2. Convert to UTC with that zone's history. **Sri Lanka changed its clocks:** UTC+6:30 from 25 May 1996, UTC+6:00 from 26 October 1996, and back to UTC+5:30 on 15 April 2006. Java's `ZoneId.of("Asia/Colombo")` knows this. Never use a fixed +5:30.
3. Get the Moon's geocentric longitude for the true equinox of date, with [Astronomy Engine](https://github.com/cosinekitty/astronomy) (`eclipticGeoMoon`, MIT licence, Kotlin/JVM, from JitPack).
4. Subtract the Lahiri ayanamsa, in degrees. `T` is Julian centuries from J2000:

   ```
   mean     = 23.857092 + (5028.796195*T + 1.1054348*T*T) / 3600
   node     = 125.04452 - 1934.136261*T
   sunLong  = 280.4665  + 36000.7698*T
   moonLong = 218.3165  + 481267.8813*T
   nutation = (-17.20*sin(node) - 1.32*sin(2*sunLong)
               - 0.23*sin(2*moonLong) + 0.21*sin(2*node)) / 3600
   ayanamsa = mean + nutation
   siderealMoon = (moonLongitude - ayanamsa) mod 360
   ```
5. With `siderealMoon` in degrees, from 0 up to 360:
   - `nekatha = floor(siderealMoon / 13.3333…) + 1`
   - `pada = floor((siderealMoon mod 13.3333…) / 3.3333…) + 1`
   - `rashi = floor(siderealMoon / 30) + 1`

Checked while writing this spec: Astronomy Engine stayed within 3.3 arcseconds of Swiss Ephemeris over 4,000 dates from 1950 to 2020, and this ayanamsa within 0.3 arcseconds from 1930 to 2035. Swiss Ephemeris itself is avoided because it needs either an AGPL licence or a paid one.

### Test birth charts

All in Asia/Colombo, calculated with Swiss Ephemeris, Lahiri. Allowed difference: 0.01 degrees.

| Local birth time | Offset | UTC | Sidereal Moon | Nekatha | Pada | Rashi |
| --- | --- | --- | --- | --- | --- | --- |
| 1990-01-01 12:00 | +5:30 | 06:30 | 306.465 | 23 Dhanishta | 4 | Kumbha |
| 1996-06-15 06:30 | +6:30 | 00:00 | 48.386 | 4 Rohini | 3 | Vrishabha |
| 1998-03-10 06:10 | +6:00 | 00:10 | 110.279 | 9 Ashlesha | 2 | Kataka |
| 2000-07-21 22:45 | +6:00 | 16:45 | 332.263 | 25 Purva Bhadrapada | 4 | Meena |
| 2005-11-02 03:15 | +6:00 | 21:15 the day before | 193.516 | 15 Swati | 3 | Tula |
| 2008-08-08 08:08 | +5:30 | 02:38 | 193.752 | 15 Swati | 3 | Tula |

Time zone trap: 1998-01-01 17:45 in Colombo is **Shravana**, pada 4. Code that wrongly uses +5:30 gives **Dhanishta**, pada 1. For births from November 1996 to 2005, that mistake changes the nekatha for about 1 person in 40 and the lagna for about 1 in 4.

## Star table

| No | Nekatha | Sinhala | Gana | Yoni | Rajju |
| --- | --- | --- | --- | --- | --- |
| 1 | Ashwini | අස්විද | Deva | Horse | Foot |
| 2 | Bharani | බෙරණ | Manushya | Elephant | Hip |
| 3 | Krittika | කැති | Rakshasa | Sheep | Navel |
| 4 | Rohini | රෙහෙණ | Manushya | Serpent | Neck |
| 5 | Mrigashira | මුවසිරිස | Deva | Serpent | Head |
| 6 | Ardra | අද | Manushya | Dog | Neck |
| 7 | Punarvasu | පුනාවස | Deva | Cat | Navel |
| 8 | Pushya | පුස | Deva | Sheep | Hip |
| 9 | Ashlesha | අස්ලිස | Rakshasa | Cat | Foot |
| 10 | Magha | මා | Rakshasa | Rat | Foot |
| 11 | Purva Phalguni | පුවපල් | Manushya | Rat | Hip |
| 12 | Uttara Phalguni | උත්‍රපල් | Manushya | Cow | Navel |
| 13 | Hasta | හත | Deva | Buffalo | Neck |
| 14 | Chitra | සිත | Rakshasa | Tiger | Head |
| 15 | Swati | සා | Deva | Buffalo | Neck |
| 16 | Vishakha | විසා | Rakshasa | Tiger | Navel |
| 17 | Anuradha | අනුර | Deva | Deer | Hip |
| 18 | Jyeshtha | දෙට | Rakshasa | Deer | Foot |
| 19 | Mula | මුල | Rakshasa | Dog | Foot |
| 20 | Purva Ashadha | පුවසල | Manushya | Monkey | Hip |
| 21 | Uttara Ashadha | උත්‍රසල | Manushya | Mongoose | Navel |
| 22 | Shravana | සුවණ | Deva | Monkey | Neck |
| 23 | Dhanishta | දෙනට | Rakshasa | Lion | Head |
| 24 | Shatabhisha | සියාවස | Rakshasa | Horse | Neck |
| 25 | Purva Bhadrapada | පුවපුටුප | Manushya | Lion | Navel |
| 26 | Uttara Bhadrapada | උත්‍රපුටුප | Manushya | Cow | Hip |
| 27 | Revati | රේවතී | Deva | Elephant | Foot |

The Sinhala spellings need a check by the astrologer.

Rashi 1 to 12 and their ruling planets: Mesha (Mars), Vrishabha (Venus), Mithuna (Mercury), Kataka (Moon), Simha (Sun), Kanya (Mercury), Tula (Venus), Vrischika (Mars), Dhanu (Jupiter), Makara (Saturn), Kumbha (Saturn), Meena (Jupiter).

## Rule set `DASA_V1`

Always count **from the bride to the groom**, counting both ends:

- `starCount = ((groomNekatha - brideNekatha + 27) mod 27) + 1`
- `rashiCount = ((groomRashi - brideRashi + 12) mod 12) + 1`

| # | Porondam | GOOD | MIDDLE | NOT_MATCHED |
| --- | --- | --- | --- | --- |
| 1 | Nekath | `starCount` 2, 4, 6, 8, 9, 11, 13, 15, 18, 20, 24, 26. Same star, if 4, 6, 10, 13, 16, 22, 26 or 27 | Same star, if not in either list | Any other count. Same star, if 2, 9, 15, 18, 19, 23, 24 or 25 |
| 2 | Gana | Same gana; or groom Deva with bride Manushya | Groom Manushya with bride Deva | Exactly one is Rakshasa |
| 3 | Mahendra | `starCount` 4, 7, 10, 13, 16, 19, 22, 25 | | Any other |
| 4 | Stree Deergha | `starCount` 14 or more | 8 to 13 | 7 or less |
| 5 | Yoni | Any pair not listed as enemies | | Enemies: cow and tiger, elephant and lion, horse and buffalo, dog and deer, rat and cat, sheep and monkey, serpent and mongoose |
| 6 | Rashi | See below | See below | See below |
| 7 | Rashyadhipathi | Same planet; both friends; or friend and neutral | Both neutral; or friend and enemy | Enemy and neutral; or both enemies |
| 8 | Vashya | Groom's rashi is in the bride's vashya list | Only the bride's rashi is in the groom's list | Neither |
| 9 | Rajju | Different rajju | | Same rajju |
| 10 | Vedha | Not a vedha pair | | A vedha pair |

**Rashi, by `rashiCount`:**

| Count | Outcome |
| --- | --- |
| 1 | Compare position in the sky (nekatha, then pada). Groom earlier: GOOD. Identical: MIDDLE. Bride earlier: NOT_MATCHED |
| 7 | GOOD, except Kataka with Makara and Simha with Kumbha, either way round: NOT_MATCHED |
| 9, 10, 11 | GOOD |
| 3, 5 | MIDDLE |
| 6 | NOT_MATCHED, except bride to groom: Mesha to Kanya, Mithuna to Vrischika, Tula to Meena, Dhanu to Vrishabha, Kumbha to Kataka, Vrishabha to Tula, Vrischika to Mesha: GOOD |
| 8 | GOOD if both rashi have the same ruling planet, otherwise NOT_MATCHED |
| 2, 4, 12 | NOT_MATCHED |

**Planet friendships** (anything not listed is neutral). Look up each planet's view of the other, then combine the two:

| Planet | Friends | Enemies |
| --- | --- | --- |
| Sun | Moon, Mars, Jupiter | Venus, Saturn |
| Moon | Sun, Mercury | none |
| Mars | Sun, Moon, Jupiter | Mercury |
| Mercury | Sun, Venus | Moon |
| Jupiter | Sun, Moon, Mars | Mercury, Venus |
| Venus | Mercury, Saturn | Sun, Moon |
| Saturn | Mercury, Venus | Sun, Moon, Mars |

**Vashya lists:** Mesha: Simha, Vrischika. Vrishabha: Kataka, Tula. Mithuna: Kanya. Kataka: Vrischika, Dhanu. Simha: Makara. Kanya: Vrishabha, Meena. Tula: Makara. Vrischika: Kataka, Kanya. Dhanu: Meena. Makara: Kumbha. Kumbha: Meena. Meena: Makara.

**Vedha pairs, by star number:** 1-18, 2-17, 3-16, 4-15, 6-22, 7-21, 8-20, 9-19, 10-27, 11-26, 12-25, 13-24, and any two of 5, 14, 23.

### Score and verdict

`GOOD` is 1, `MIDDLE` is 0.5, `NOT_MATCHED` is 0. The most is 10.

| Verdict | When | Words shown |
| --- | --- | --- |
| `KEY_CHECK_FAILED` | Rajju or Vedha is not matched, whatever the score | "An important porondam does not match. Please ask an astrologer." |
| `MEETS_MINIMUM` | Key checks pass and score is 5 or more | "Meets the usual minimum of 5 out of 10." |
| `BELOW_MINIMUM` | Key checks pass and score is under 5 | "Below the usual minimum of 5 out of 10." |

The minimum of five comes from [one Sri Lankan guide](https://salanka.weebly.com/porondam.html), and treating Rajju and Vedha as separate pass or fail checks from [another](https://grahachara.com/features/compatibility.html). The astrologer must confirm both.

### Test matches

Outcomes in the order of the table: G is GOOD, M is MIDDLE, N is NOT_MATCHED.

| Bride (nekatha, pada, rashi) | Groom | Star, rashi count | Outcomes | Score | Verdict |
| --- | --- | --- | --- | --- | --- |
| Rohini 3, Vrishabha | Uttara Phalguni 2, Kanya | 9, 5 | G G N M G M G M G G | 7.5 | `MEETS_MINIMUM` |
| Ashlesha 2, Kataka | Swati 3, Tula | 7, 4 | N N G N G N N N G G | 4 | `BELOW_MINIMUM` |
| Rohini 2, Vrishabha | Swati 1, Tula | 12, 6 | N G N M G G G G N N | 5.5 | `KEY_CHECK_FAILED` |
| Purva Bhadrapada 4, Meena | Purva Bhadrapada 2, Kumbha | 1, 12 | N G N N G N M M N G | 4 | `KEY_CHECK_FAILED` |
| Mrigashira 1, Vrishabha | Ardra 2, Mithuna | 2, 2 | G M N N G N G N G G | 5.5 | `MEETS_MINIMUM` |
| Pushya 1, Kataka | Anuradha 4, Vrischika | 10, 5 | N G G M G M G G N G | 7 | `KEY_CHECK_FAILED` |

Whole-table check: over all 108 × 108 combinations of star and pada, 67.5% give `MEETS_MINIMUM`, 11.5% `BELOW_MINIMUM` and 21.0% `KEY_CHECK_FAILED`. A test should reproduce these numbers.

## Rules

| Id | Rule |
| --- | --- |
| HOR-1 | Input is either birth date, time and place, or a known nekatha and pada from a handahana. Rashi is worked out from nekatha and pada. |
| HOR-2 | Birth time is required for the first kind. In a sample of 2,000 days, the nekatha changed during 96% of them. If the time is unknown, suggest entering the nekatha instead. |
| HOR-3 | Calculate again five minutes earlier and later. If nekatha or pada changes, show a warning naming both possible results. |
| HOR-4 | If a clock time happened twice or never happened because clocks changed, ask the person which offset applies or to correct the time. |
| HOR-5 | Bride and groom are labelled clearly at every step. Swapping them usually changes the score. |
| HOR-6 | Each report stores its rule set version. A new version never changes old reports. |
| HOR-7 | In production, a rule set without `approvedBy` cannot be used. |
| HOR-8 | Every report says this is a traditional belief and offers an astrologer review. It never predicts death, illness, divorce or childlessness. |
| HOR-9 | Entering another person's birth details needs a tick confirming their permission. They are not stored unless the member saves the report. |
| HOR-10 | A free member can calculate up to ten reports a day from details they enter. |
| HOR-11 | "Check porondam" on a partner profile needs a paid membership, a saved horoscope on both sides, and `horoscopeMatchAllowed` on the other profile. |
| HOR-12 | Such a report never shows the other person's birth date, time or place. It does reveal their nekatha and rashi, and the setting says so. |
| HOR-13 | Birth details are visible to another member only after an approved `HOROSCOPE` access request. |

## Astrologer review

Works like a vendor enquiry: the platform connects people, and the member pays the astrologer directly.

- **Astrologer:** `accountId`, `name`, `languages`, `experienceYears`, `about`, `fee`, `replyDays`, `status`. Only administrators create them, after checking identity.
- **ReviewRequest:** `matchReportId`, `astrologerId`, `question`, `status`, `feeAtRequest`, `reportText`, `reportFileId`.

`SENT` → `ACCEPTED` → `DELIVERED`. It can also end as `DECLINED`, `CANCELLED` (before acceptance) or `EXPIRED` (no answer in seven days).

| Id | Rule |
| --- | --- |
| HOR-14 | The fee and reply time are shown before sending. |
| HOR-15 | If the match used a partner profile, the other side must have approved a `HOROSCOPE` access request before their birth details go to the astrologer. |
| HOR-16 | The astrologer sees birth details, not contact details, photos or profile links. |
| HOR-17 | Access to birth details ends 30 days after delivery. |
| HOR-18 | After delivery, the member can rate the review once, from 1 to 5. |

## API

| Call | Purpose |
| --- | --- |
| `POST /horoscopes/calculate` | Birth details to nekatha, pada, rashi and any warning. Saves nothing |
| `POST /horoscopes`, `GET`, `PATCH`, `DELETE /horoscopes/{id}` | Saved horoscopes |
| `POST /match-reports` | `{bride, groom, save}`; each side is details or a saved id |
| `GET /match-reports`, `GET /match-reports/{id}`, `.../pdf` | History and download |
| `GET /astrologers`, `POST /review-requests` | Find and ask |
| `POST /review-requests/{id}/accept`, `/decline`, `/deliver`, `/cancel` | Handle |

Public interface: `HoroscopeApi.match(brideHoroscopeId, groomHoroscopeId)` and `allowReview(matchReportId)`. The `matrimony` module offers the "Check porondam" call for partner profiles and enforces HOR-11 to HOR-13. For HOR-15 it calls `allowReview` once the other side approves; this module never calls `matrimony`.

## Screens

1. **Porondam checker:** bride on one side, groom on the other, stacked on phones. A switch between "I know the birth time" and "I know the nekatha".
2. **Report:** verdict in words first, then the score, then ten rows with outcome, a one-line plain explanation and an icon as well as colour. Rajju and Vedha are marked "important".
3. **Ask an astrologer:** list with fee, language and reply time, then send.
4. **Astrologer desk:** open requests, both charts, write or upload the reply.

## Acceptance criteria

- **Charts:** every row of "Test birth charts" passes, and so does the 1998 time zone case.
- **Matches:** every row of "Test matches" passes, and so does the whole-table check.
- **HOR-3:** Given a birth one minute before the Moon changes star, then the report shows both stars.
- **HOR-7:** Given an unapproved rule set in production, when anyone asks for a match, then the answer is `503` with code `RULE_SET_NOT_APPROVED`, the menu entry is hidden, and the rest of the site works.
- **HOR-12:** Given a match with a partner profile, then the response has no birth date, time or place of the other person.
- **HOR-15:** Given no approved `HOROSCOPE` request, when I send that match to an astrologer, then it is refused and I am offered the request button.

## Build steps

1. `BirthMoment` to UTC, with the clock-change tests.
2. Moon position, ayanamsa, nekatha, pada and rashi, with the chart tests.
3. Rule set as JSON, the ten porondam as small pure functions, then score and verdict, with the match tests.
4. Checker and report screens in both languages, and PDF.
5. Saved horoscopes and matching from a partner profile.
6. Astrologers and review requests.

## Questions for the astrologer

1. Are the ten tables above right for Sinhala practice? Should there be a separate rule set for Tamil families?
2. Nekath: some use the remainder after dividing the count by nine, which would also accept counts 17, 22 and 27. Which do you use?
3. Is five out of ten the right minimum, and do Rajju and Vedha override the score?
4. What are the exact rules for the other ten: Linga, Gothra, Varna, Vruksha, Ayusha, Pakshi, Pancha Maha Bhutha, Dina, Nadi and Graha?
5. Is Lahiri the ayanamsa you use?

Sources: [porutham rule tables](https://github.com/vgnshlvnz/porutham) (BSD licence), [the twenty porondam described](https://www.oocities.org/tharangasujeeva/reportsegments/porondam.htm).

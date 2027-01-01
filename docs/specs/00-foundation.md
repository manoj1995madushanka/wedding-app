# 00 Foundation

Rules that every other spec relies on: architecture, code layout, API style, privacy and testing. Read this before building any feature.

## 1. Architecture

One Spring Boot application split into strict modules (a modular monolith), one PostgreSQL database, one React app. Each module is one DDD bounded context. This keeps domain boundaries without the cost of running many services.

```mermaid
flowchart TD
  matrimony[matrimony<br/>find partner] -->|is this account paid?| membership[membership<br/>plans, payments]
  matrimony -->|match two people| horoscope[horoscope<br/>porondam]
  wedding[wedding<br/>shared budget] -->|listens for bookings| marketplace[marketplace<br/>vendors, enquiries]
  matrimony --> base
  membership --> base
  horoscope --> base
  wedding --> base
  marketplace --> base
  subgraph base[Used by every module]
    accounts --> notification
    media
    shared
  end
```

An arrow means "depends on". It covers both calling the other module's public interface and listening to its events. Arrows never form a circle, and the module test fails the build if they do. Three places need care:

- `marketplace` needs the couple's wedding date but must not depend on `wedding`. It declares an interface `WeddingLookup`, and `wedding` implements it.
- `horoscope` must not depend on `matrimony`. When a partner approves sharing, `matrimony` calls `HoroscopeApi.allowReview(matchReportId)`.
- `notification` depends on nothing. Modules call `NotificationApi.notify(accountId, template, values)`. `accounts` keeps it informed of each person's phone, email and language.

| Module | Owns | Spec |
| --- | --- | --- |
| `accounts` | Login, roles, consent records, data export and deletion | [01](01-accounts.md) |
| `matrimony` | Partner profiles, search, access requests, reports | [02](02-find-partner.md) |
| `membership` | Plans, orders, payments, membership periods | [03](03-membership.md) |
| `horoscope` | Birth charts, porondam rules, match reports, astrologers | [04](04-horoscope.md) |
| `wedding` | Weddings, budget items, payments, activity | [05](05-wedding-budget.md) |
| `marketplace` | Vendors, listings, enquiries, quotes, bookings, reviews | [06](06-vendor-marketplace.md) to [10](10-music-providers.md) |
| `notification` | In-app, email and SMS messages | This file, section 8 |
| `media` | Private file storage and image processing | This file, section 7 |
| `shared` | `Money`, `District`, phone number, ids, clock. No business rules | This file, section 5 |

## 2. Technology

Versions were the newest stable releases on 26 December 2026. Pin exact versions when the project is created.

| Part | Choice |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2, Spring Modulith 2.2, Spring Security, Spring Data JPA, Maven |
| Database | PostgreSQL 17 or newer, Flyway migrations |
| Frontend | React 19, TypeScript, Vite, React Router, TanStack Query, Tailwind CSS, i18next |
| Tests | JUnit, Testcontainers with real PostgreSQL, Vitest, Playwright |
| Local setup | `docker compose up` starts PostgreSQL and a mail catcher |

Do not add Redis, Kafka, Elasticsearch or a second service until a measured need appears.

## 3. Code layout

```
wedding-app/
  GLOSSARY.md
  compose.yaml                   local PostgreSQL and mail catcher
  .github/workflows/tests.yml    runs all tests on GitHub after every push
  docs/specs/  docs/adr/
  backend/
    src/main/java/com/weddingapp/
      matrimony/
        MatrimonyApi.java        public interface for other modules
        events/                  public events
        domain/                  aggregates, value objects, repository interfaces
        application/             use cases, one class each, own the transaction
        infrastructure/          JPA entities, repositories, outside services
        web/                     controllers, request and response records
      (accounts, membership, horoscope, wedding, marketplace, notification, media, shared)
    src/main/resources/db/migration/
    openapi.json                 the API document, saved by ApiDocumentTest
  frontend/
    src/app/                     start page, base layout, routes
    src/features/matrimony/      screens, hooks and components per module
    src/shared/                  API client and types, shared components
    src/i18n/en/  src/i18n/si/   one folder per language
    e2e/                         tests in a real browser
```

`com.weddingapp` is a placeholder until the product has a name.

### Domain rules

- `domain/` has no Spring, JPA or HTTP imports. Business rules live in aggregates, not in controllers or services.
- Aggregates refer to each other by id only. One transaction changes one aggregate.
- A module may use only another module's top-level interface and `events/` package. `ModuleStructureTest` calls `ApplicationModules.of(...).verify()` and fails the build on any breach.
- Each module lists what it may use in its `package-info.java`. `"membership"` allows the top-level interface and `"membership :: *"` allows its `events/` package, which must be marked `@NamedInterface("events")`.
- Each module has its own database schema, for example `matrimony.partner_profile`. No foreign keys or joins across schemas.
- Events are saved in the same transaction with the Spring Modulith event registry and retried until handled: after one minute, then after twice as long each time, up to an hour. Handlers must be safe to run twice. Finished events are deleted.
- An event is saved as JSON, so it holds ids and never contact details or one-time codes.
- A handler that calls an outside service must not keep a transaction open meanwhile. `SendOutsideTheApp` shows how.
- Names in code follow [GLOSSARY.md](../../GLOSSARY.md). If a new concept appears, add it there first.

## 4. API rules

- Base path `/api/v1`. JSON. `camelCase` fields.
- The OpenAPI document is generated from the backend, and the frontend's TypeScript types are generated from it. `npm run api:update` does both, and tests fail when either is out of date. The running application does not publish the document.
- A field in a request or response record is always present unless it is marked `@Nullable`.
- Errors use `application/problem+json` with a stable `code`, for example `MEMBERSHIP_REQUIRED`. The frontend translates codes; the backend never sends text meant for the screen.
- A business rule throws `DomainException` with a kind and its own code. The kind sets the HTTP status:

  | Kind | Status |
  | --- | --- |
  | `INVALID` | 422 |
  | `FORBIDDEN` | 403 |
  | `NOT_FOUND` | 404 |
  | `CONFLICT` | 409 |
  | `TOO_MANY` | 429 |
  | `UNAVAILABLE` | 503 |

- Any other error uses its HTTP status name as the code, such as `NOT_FOUND` or `UNAUTHORIZED`. Three are more specific: `VALIDATION_FAILED` (400) with `errors: [{field, code}]`, `CSRF_INVALID` (403), and `FILE_TOO_LARGE` (413). A value in the body that does not fit its type, such as a phone number that does not exist, is a `VALIDATION_FAILED` with the code `INVALID` for that field.
- Every address needs a login unless `SecurityConfiguration` in `accounts` opens it. Everything under `/api/v1/admin/` also needs the role of an administrator and the second factor.
- Rules about time ask the `Clock` bean from `shared`, never the system time, so that tests can move it.
- A resource the caller may not know about returns `404`, not `403`.
- Lists use cursor paging: `?cursor=&limit=`, default 20, maximum 50.
- Records that two people can edit carry `version`. Saving an old version returns `409` with code `VERSION_CONFLICT` and the current record.
- `POST` calls that create payments, enquiries or access requests accept an `Idempotency-Key` header.
- The server decides what each viewer may see. A hidden field is never sent and then hidden by the browser.

## 5. Data rules

| Kind | Rule |
| --- | --- |
| Ids | UUID version 7, created by the application with `UuidV7`. Each aggregate has its own type, such as `AccountId`, in the module that owns it. It goes in `shared` only if a module that may not depend on the owner needs it |
| Money | `Money(amount, currency)`, `NUMERIC(14,2)`, LKR only in version 1. Never `double`, so JSON sends the amount as text: `{"amount": "1650000.00", "currency": "LKR"}`. Percentages round half a cent away from zero, so 50.005 becomes 50.01. An amount with more than two decimals is refused, not rounded |
| Moments | `timestamptz` in UTC, shown in Asia/Colombo |
| Calendar dates | `date`, for wedding dates and birth dates |
| Phone numbers | E.164, for example `+94771234567`. Accept `077 123 4567` as input. Without a country code a number is Sri Lankan. Each entity chooses how it saves one, because contact details must be encrypted (section 10) |
| Districts | Fixed list of Sri Lanka's 25 districts, with English and Sinhala names. The API and the database use codes such as `KANDY`. The names are in the frontend's `districts.json`, one for each language |
| Countries | ISO 3166-1 alpha-2 code |

Every table has `created_at`, `updated_at` and, for aggregates, `version`.

## 6. Languages

- English and Sinhala at launch. No text is written directly inside a component, and a test fails if a key exists in only one language.
- Tamil must be addable by adding one translation folder in the frontend and one in the backend, which has the texts of emails and SMS. Do not assume two languages anywhere.
- The chosen language is saved on the account and used for SMS and email too.
- People type names and descriptions in any language. Store them as written and do not translate them.
- Use a font with full Sinhala support, such as Noto Sans Sinhala, and check that long Sinhala words do not break buttons at 360 px width.

## 7. Files and photos

- All uploads are private. The browser receives a signed link that lasts five minutes.
- The link itself is the permission. Opening it needs no login, because visitors may see vendors' photos ([VEN-9](06-vendor-marketplace.md)). The module that owns a file checks who may see it, then calls `MediaApi.link`.
- `media` has a storage interface with two versions: local folder for development and S3-compatible storage for production. The S3 version is not built yet, and the site cannot go live without it.
- Accept JPEG, PNG, WebP and HEIC up to 10 MB and 65 million pixels, and PDF for documents. Check the real file content, not the extension.
- Remove all photo metadata on upload. Phone photos can contain the GPS position of someone's home. A PDF is kept as it is, with its metadata.
- Create three sizes (320, 960 and 1600 px wide), always as JPEG. A narrower photo is not enlarged. The original is not kept.
- HEIC is read by the program `heif-convert` from libheif, which must be installed wherever the backend runs. On Debian and Ubuntu the part that reads iPhone photos is a separate package, see the [README](../../README.md). It has had many security holes, so update it often.
- Uploading takes two calls. `MediaApi.preparePhoto` is slow, so call it before the transaction. `MediaApi.save` belongs in the transaction that saves the id.
- A module that deletes a record also calls `MediaApi.delete` for its files, because `media` does not know whose they are.
- `MediaApi.read` gives another module the bytes of a file, for "Download my data".
- A crash while saving can leave content that `media.file` does not list. Every night at 3:00 Colombo time, such content older than one day is deleted.

## 8. Notifications

| Channel | Used for |
| --- | --- |
| In-app | Everything |
| Email | Everything except one-time codes for phone verification; can be switched off per type |
| SMS | One-time codes, candidate confirmation, new access requests (at most one SMS a day). Somebody who signs up with a number that already has an account gets an SMS that says so in place of a code, and so does somebody who resets the password of a number without an account |

SMS costs money, so nothing else uses it. SMS and email never contain a partner's name, photo or religion. They say, for example, "You have a new request" with a link. The SMS sender is an interface; development prints messages to the log.

- Each kind of message is a `Template`, which lists its channels. A new one needs an entry there, texts for email and SMS in `backend/src/main/resources/i18n`, and a text for the app in the frontend.
- The `values` passed to `notify` are only for the app. Emails and SMS can contain nothing but fixed text, a link and a one-time code, so a name cannot slip in.
- `values` hold ids, amounts and dates, never a name or anything else about another person. It would stay after that person's account is erased.
- The daily SMS limit counts calendar days in Colombo time, for each account and template.
- `notify` belongs in the caller's transaction. Email and SMS go out after it. If one fails, it is retried like any event for three days, and then only the app shows the message.
- `sendCode`, `sendAlreadyRegistered`, `sendNoAccount` and `askCandidate` send an SMS to a phone number, not to an account. They send at once and throw if that fails.
- `sendEmailCode` does the same for an email address, which `accounts` confirms before saving it.
- `accounts` calls `saveRecipient` when an account is created or its phone, email or language changes, and `forget` when it is erased. `dataOf` gives it the messages for "Download my data". Only a confirmed email address may be saved.
- The app shows the messages on its own page. `GET /notifications?cursor=&limit=` answers `{items: [{id, template, values, createdAt}], nextCursor}`, newest first. The frontend needs a text for each `Template` in `notifications.json`.
- `GET /notifications/emails` lists every `Template` that goes out by email and whether it is on. `PUT /notifications/emails/{template}` with `{on}` switches it. The switches are in the [settings](01-accounts.md).
- The log-only SMS sender exists only in the `local` profile, because logs may not contain phone numbers or codes. Without it the backend does not start, so the site cannot go live before an SMS company is connected.

## 9. Privacy and law

Sri Lanka's Personal Data Protection Act No. 9 of 2022, as amended by Act No. 22 of 2025, shapes this product. A lawyer must confirm the final position. This is a developer's reading of the Act.

| The Act says | So the platform must |
| --- | --- |
| Racial or ethnic origin and religious belief are "special categories" (definitions section). Caste is not named; we treat it the same way | Ask for separate, clear consent before saving these, and record it (Schedule II(a), Schedule III) |
| Consent must be provable, and people must be told they can withdraw it (Schedule III) | Store who agreed, to which text version, when, and for what purpose |
| People may withdraw consent (s.14) and ask for erasure after that (s.16) | Offer "download my data" and "delete my account" in settings |
| Requests are answered within one month, extendable to three months in total (s.17 as amended) | Show an administrator queue with due dates |
| Personal data breaches are reported to the Authority (s.23) | Keep an access log and a written breach procedure |
| Extensive evaluation of special-category data needs an impact assessment first (s.24) | Complete one before partner search goes live |
| A data protection officer is needed for large-scale special-category processing (s.20) | Ask the lawyer whether this applies |
| Data may leave Sri Lanka only with safeguards or explicit consent (s.26 as amended) | Decide the hosting country before launch and tell people at sign-up |
| Penalties reach Rs. 10 million for each failure to comply with a directive (s.38) | Treat this section as release-blocking |

The 2025 amendment says the Act's remaining provisions start on dates set by the Minister. No confirmed start date was found, so build as if it applies now.

Retention: deleted accounts are erased after 14 days, in which the person can undo it, and so within the 30 days that we promise. Each module [does its part](01-accounts.md#what-each-later-module-must-do). Only payment records that tax law requires stay. Identity documents are deleted once checked.

## 10. Security

- Login uses a server-side session in an `HttpOnly`, `Secure`, `SameSite=Lax` cookie, with CSRF protection. No tokens in browser storage. A controller gets the account that is logged in with `@AuthenticationPrincipal AccountId`.
- Passwords are saved as Argon2id hashes.
- Some limits count network addresses. If the backend runs behind another server, such as a load balancer, set `server.forward-headers-strategy`. Otherwise all visitors seem to have the same address and share one limit.
- Every use case checks that the caller owns or may see the record. Each endpoint has a test where a different account tries it.
- Contact details, birth time and birth place are encrypted in the database at column level, with the `BytesEncryptor` bean from `shared` (AES-256-GCM). Its key is the setting `ENCRYPTION_KEY`. If the key is lost, so is the data. To find a row by such a value, save the hash from the `KeyedHash` bean in a second column.
- Logs never contain phone numbers, email addresses, one-time codes, birth details or free text.
- Administrators need a second factor before they see more than other members. Every administrator action on personal data is logged with a reason, except opening a list that names nobody ([ACC-16 to ACC-20](01-accounts.md)).
- Partner pages are never shown to visitors without an account and carry `noindex`.

## 11. Quality bar

- Works at 360 px width and on slow mobile data. First screen under 200 KB of compressed JavaScript.
- Meets WCAG 2.2 AA: keyboard use, visible focus, labels, contrast.
- Search and list endpoints answer within 300 ms at the 95th percentile with 100,000 profiles.

A feature is done when:

1. Every acceptance criterion in its spec has an automated test named after the rule id, such as `PAR-12`.
2. Module boundary, translation and "other account cannot access" tests pass.
3. English and Sinhala screens are checked at 360 px and 1280 px.
4. The spec is updated if behaviour changed while building.

## 12. Build steps

1. **Done.** Create the backend with the empty modules, the module test, Flyway, Docker Compose, and problem+json errors.
2. **Done.** Create the frontend with routing, both languages, API type generation, and a base layout.
3. **Done.** Add `shared` types: `Money`, `District`, phone number, ids.
4. **Done.** Add `media` with the local storage version, metadata removal and signed links. Also add the clock to `shared`: links that end after five minutes are the first thing that needs one.
5. **Done.** Add `notification` with in-app messages, the email sender and the log-only SMS sender. Also retry failed events on a schedule: before this step they were retried only when the application restarted. On the same schedule, delete content in the file storage that `media.file` does not list: a crash while saving a file can leave some behind.
6. **Done.** Add a CI job that runs all tests on every push. It is a GitHub Actions workflow, `.github/workflows/tests.yml`.

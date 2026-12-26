# 01 Accounts

Module `accounts`. Lets a person sign up with a phone number, log in, give and withdraw consent, and delete their data. Every other feature needs this first.

## Scope

**In version 1:** sign-up with phone verification, password login, password reset, language choice, consent records, data download, account deletion, administrator roles.

**Later:** Google or Facebook login, passkeys, several people managing one account.

## Domain model

**Account** (aggregate)
- `phone` (verified, unique), `email` (optional, unique once verified), `passwordHash`, `displayName`, `adultConfirmedAt`, `language` (`en`, `si`), `roles`, `status`
- `status`: `ACTIVE`, `SUSPENDED`, `DELETION_REQUESTED`, `DELETED`
- `roles`: `MEMBER` (everyone), `VENDOR`, `ASTROLOGER`, `SUPPORT`, `ADMIN`. One account may hold several.

**ConsentRecord** (append only)
- `accountId`, `purpose`, `textVersion`, `language`, `givenAt`, `withdrawnAt`
- `purpose`: `TERMS`, `SENSITIVE_PROFILE_DATA`, `HOROSCOPE_DATA`, `DATA_ABROAD`, `MARKETING`

**OneTimeCode**
- `destination`, `purpose`, `codeHash`, `expiresAt`, `attempts`

Events: `AccountRegistered`, `ConsentWithdrawn`, `AccountSuspended`, `AccountDeleted`.

## Rules

| Id | Rule |
| --- | --- |
| ACC-1 | Sign-up needs a verified phone number, a password of at least 10 characters, and a tick confirming the person is 18 or older. |
| ACC-2 | Phone numbers from any country are accepted, because many members live abroad. |
| ACC-3 | A one-time code has six digits, lasts five minutes, allows five wrong tries, and is stored only as a hash. |
| ACC-4 | At most three codes per phone number per hour and ten per day; at most twenty per network address per hour. This also protects against SMS cost abuse. |
| ACC-5 | Sign-up, login and reset give the same answer whether or not the number already has an account. |
| ACC-6 | A new device must confirm a one-time code after the password. |
| ACC-7 | Sessions last 30 days, end after a password change, and can be ended from a list of devices. |
| ACC-8 | Each consent purpose has its own unticked box and plain text. `MARKETING` is never required. |
| ACC-9 | Withdrawing `SENSITIVE_PROFILE_DATA` hides the partner profile at once and erases religion, ethnicity and caste. The screen says so before the person confirms. |
| ACC-10 | "Download my data" produces a ZIP of JSON and photos within 24 hours, with a link that works for seven days. |
| ACC-11 | "Delete my account" hides everything at once, can be undone for 14 days, then erases data in every module. Payment records stay without profile data. |
| ACC-12 | If a deleted account shared a wedding, the partner keeps the budget. The deleted person's name becomes "Former member". |
| ACC-13 | Changing the phone number needs a code on the new number and a message to the old one. |

## API

| Call | Purpose |
| --- | --- |
| `POST /auth/codes` | Send a one-time code: `{destination, purpose}` |
| `POST /auth/register` | `{phone, code, password, displayName, language, adult, consents[]}` |
| `POST /auth/login`, `POST /auth/logout` | Start or end a session |
| `POST /auth/password-reset` | `{phone, code, newPassword}` |
| `GET /me`, `PATCH /me` | Own account, language, email |
| `GET /me/devices`, `DELETE /me/devices/{id}` | Sessions |
| `GET /me/consents`, `PUT /me/consents/{purpose}` | Consent history, give or withdraw |
| `POST /me/data-export` | Ask for a data download |
| `POST /me/deletion`, `DELETE /me/deletion` | Delete the account, or undo |
| `GET /admin/data-requests` | Open requests with due dates |

Public interface for other modules: `AccountsApi.findAccount(id)`, `hasConsent(id, purpose)`, `requireRole(id, role)`.

## Screens

1. **Sign up:** phone, code, then name, password, language and consents. Three short steps with a progress bar.
2. **Log in** and **forgot password**.
3. **Home after sign-up:** three clear choices: "Find a partner", "Plan our wedding", "I offer wedding services".
4. **Settings:** language, devices, consents, notifications, download data, delete account.

## Acceptance criteria

- **ACC-1:** Given a verified code but no adult tick, when I submit, then no account is created and the box shows an error.
- **ACC-3:** Given five wrong codes, when I enter the right one, then it is refused and I must ask for a new code.
- **ACC-4:** Given three codes sent this hour, when I ask for a fourth, then I get `429` and no SMS is sent.
- **ACC-5:** Given a number that already has an account, when someone signs up with it, then the screen looks the same as for a new number, and the real owner gets a message.
- **ACC-9:** Given a published profile, when I withdraw consent for sensitive data, then the next search does not contain my profile and the three database fields are empty.
- **ACC-11:** Given deletion was requested 15 days ago, when the nightly job runs, then no table outside `membership` holds my account id, name or phone number.

## Build steps

1. One-time codes with limits, then registration and login. Codes go out through `NotificationApi.sendCode`, and registration calls `saveRecipient`.
2. Sessions, devices and password reset.
3. Consent records and the settings screen, with the switches for emails. Also the list of in-app messages with its calls and texts: `notification` already saves them ([section 8](00-foundation.md)).
4. Data download and deletion through the `AccountDeleted` event. Every later module must add its own handler and test. `notification` cannot listen to `accounts`, so call `NotificationApi.forget`.
5. Administrator role, second factor and the action log.

## Open questions

| Question | Default until answered |
| --- | --- |
| Which SMS company? | Log-only sender in development. The backend starts nowhere else without a real one, so choose before testing with real people |
| Which country hosts the data? | Undecided; affects the `DATA_ABROAD` consent text |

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
| ACC-3 | A one-time code has six digits, lasts five minutes, allows five wrong tries, and is stored only as a hash. Only the newest code works. Once the right code was entered, the number stays confirmed until 30 minutes after the code was sent, so that there is time to fill in the rest. |
| ACC-4 | At most three codes per phone number per hour and ten per day; at most twenty per network address per hour. This also protects against SMS cost abuse. An SMS that could not be sent does not count. With IPv6 the first half of the address counts, which is the same for a whole home. |
| ACC-5 | Sign-up, login and reset give the same answer whether or not the number already has an account. Somebody who signs up with a number that has one gets no code. Its owner gets an SMS instead, which says so and links to the login. |
| ACC-6 | A new device must confirm a one-time code after the password. |
| ACC-7 | Sessions last 30 days, end after a password change, and can be ended from a list of devices. |
| ACC-8 | Each consent purpose has its own unticked box and plain text. `MARKETING` is never required. |
| ACC-9 | Withdrawing `SENSITIVE_PROFILE_DATA` hides the partner profile at once and erases religion, ethnicity and caste. The screen says so before the person confirms. |
| ACC-10 | "Download my data" produces a ZIP of JSON and photos within 24 hours, with a link that works for seven days. |
| ACC-11 | "Delete my account" hides everything at once, can be undone for 14 days, then erases data in every module. Payment records stay without profile data. |
| ACC-12 | If a deleted account shared a wedding, the partner keeps the budget. The deleted person's name becomes "Former member". |
| ACC-13 | Changing the phone number needs a code on the new number and a message to the old one. |
| ACC-14 | After ten wrong passwords in an hour for one phone number, or a hundred from one network address, login is refused until an hour has passed since those tries. The right password starts the count for the number again. |

## API

| Call | Purpose |
| --- | --- |
| `POST /auth/codes` | Send a one-time code: `{destination, purpose, language}` |
| `POST /auth/codes/check` | Confirm the number before the rest is filled in: `{destination, purpose, code}` |
| `POST /auth/register` | `{phone, code, password, displayName, language, adult, consents[]}`. Also logs in. `consents` comes with build step 3 |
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
- **ACC-14:** Given ten wrong passwords this hour, when I enter the right one, then I get `429`, and after an hour it works again.

## Build steps

1. **Done.** One-time codes with limits, then registration and login (ACC-1 to ACC-5 and ACC-14). Codes go out through `NotificationApi.sendCode`, and registration calls `saveRecipient`. The account has only the fields that this step uses. `email`, `status`, `roles`, the events and `AccountsApi` come with the step or module that first needs them.
2. Sessions, devices, the code for a new device (ACC-6) and password reset. Until then the server keeps sessions in memory, so they end after 30 minutes without use and when it restarts.
3. Consent records, first of all the boxes on the last step of the sign-up, and the settings screen, with the language and the switches for emails. Also the list of in-app messages with its calls and texts: `notification` already saves them ([section 8](00-foundation.md)).
4. Data download and deletion through the `AccountDeleted` event. Every later module must add its own handler and test. `notification` cannot listen to `accounts`, so call `NotificationApi.forget`.
5. Administrator role, second factor and the action log.

## Open questions

| Question | Default until answered |
| --- | --- |
| Which SMS company? | Log-only sender in development. The backend starts nowhere else without a real one, so choose before testing with real people |
| Which country hosts the data? | Undecided; affects the `DATA_ABROAD` consent text |
| Are twenty codes an hour enough for one network address? Mobile networks often put many customers behind one | Yes. Watch how often `TOO_MANY_CODES` appears after launch |
| Which pages do the three choices after sign-up open? | None exist yet, so the home page only greets the person. Each feature adds its choice |

# 01 Accounts

Module `accounts`. Lets a person sign up with a phone number, log in, give and withdraw consent, and delete their data. Every other feature needs this first.

## Scope

**In version 1:** sign-up with phone verification, password login, password reset, language choice, consent records, data download, account deletion, administrator roles.

**Later:** Google or Facebook login, passkeys, several people managing one account.

## Domain model

**Account** (aggregate)
- `phone` (verified, unique), `email` (optional, unique once verified), `passwordHash`, `displayName`, `adultConfirmedAt`, `language` (`en`, `si`), `deletionRequestedAt` (empty unless the person is deleting the account), `roles`, `status`
- `status`: `ACTIVE`, `SUSPENDED`. An erased account has no row any more
- `roles`: `MEMBER` (everyone), `VENDOR`, `ASTROLOGER`, `SUPPORT`, `ADMIN`. One account may hold several.

**ConsentRecord** (append only)
- `accountId`, `purpose`, `textVersion`, `language`, `givenAt`, `withdrawnAt`
- `purpose`: `TERMS`, `DATA_ABROAD`, `MARKETING`. `SENSITIVE_PROFILE_DATA` comes with [find partner](02-find-partner.md) and `HOROSCOPE_DATA` with [horoscope](04-horoscope.md), which ask for them when they first save such data
- The texts are in the frontend, in `consents.json`, numbered by version. A text that somebody may have agreed to is never changed or deleted. A new meaning gets the next number there and in `ConsentPurpose`, and a test compares the two

**OneTimeCode**
- `destination`, `purpose`, `codeHash`, `expiresAt`, `attempts`

**DataExport**
- `accountId`, `requestedAt`, `readyAt`, `content`
- At most one for each account. The content is a ZIP, encrypted in the database, because it holds the phone number and email address. It is deleted after seven days

**Device**
- `accountId`, `tokenHash`, `sessionHash`, `browser`, `system`, `loggedInAt`
- A browser in which the person confirmed a code. It has a session while the person is logged in there. Two cookies hold the tokens: `SESSION` and `DEVICE`.

Events: `AccountRegistered`, `ConsentWithdrawn`, `AccountSuspended`, `AccountDeleted`.

## Rules

| Id | Rule |
| --- | --- |
| ACC-1 | Sign-up needs a verified phone number, a password of at least 10 characters, and a tick confirming the person is 18 or older. |
| ACC-2 | Phone numbers from any country are accepted, because many members live abroad. |
| ACC-3 | A one-time code has six digits, lasts five minutes, allows five wrong tries, and is stored only as a hash. Only the newest code works. Once the right code was entered, the number stays confirmed until 30 minutes after the code was sent, so that there is time to fill in the rest. |
| ACC-4 | At most three codes per phone number or email address per hour and ten per day; at most twenty per network address per hour. This also protects against SMS cost abuse. An SMS or email that could not be sent does not count. With IPv6 the first half of the address counts, which is the same for a whole home. |
| ACC-5 | Sign-up, login and reset give the same answer whether or not the number already has an account. Somebody who signs up with a number that has one gets no code. Its owner gets an SMS instead, which says so and links to the login. In the same way, somebody who asks for a reset with a number that has no account gets an SMS that says so and links to the sign-up. |
| ACC-6 | A new device must confirm a one-time code after the password. The code goes out only after the right password, and works once. The device then needs no code until a year after the last login there. The device used for a sign-up or a reset is confirmed too. Each account in a shared browser is confirmed separately. |
| ACC-7 | Sessions last 30 days, counted from the login, end after a password change, and can be ended from a list of devices. A device that was ended in the list, and every device after a password change, needs a code again. A logout only ends the session. |
| ACC-8 | Each consent purpose has its own unticked box and plain text. `MARKETING` is never required. `TERMS` and `DATA_ABROAD` are needed for an account, so they can be withdrawn only by deleting it. Only the newest text can be agreed to. |
| ACC-9 | Withdrawing `SENSITIVE_PROFILE_DATA` hides the partner profile at once and erases religion, ethnicity and caste. The screen says so before the person confirms. |
| ACC-10 | "Download my data" produces a ZIP of JSON and photos within 24 hours, with a link that works for seven days. It is usually ready in seconds, and a notification says so. The link works only for the person who is logged in. Only one is prepared at a time, and a new one replaces the one before. Passwords and login tokens are never in it. |
| ACC-11 | "Delete my account" hides everything at once, can be undone for 14 days, then erases data in every module. Payment records stay without profile data. It needs the password, and wrong ones count for ACC-14. An email warns the owner. During the 14 days the person can log in, but sees only a page to keep the account and to download the data. The erasure runs every night at 3:30 Colombo time. After it the phone number is free for a new account. |
| ACC-12 | If a deleted account shared a wedding, the partner keeps the budget. The deleted person's name becomes "Former member". |
| ACC-13 | Changing the phone number needs a code on the new number and a message to the old one. |
| ACC-14 | After ten wrong passwords in an hour for one phone number, or a hundred from one network address, login is refused until an hour has passed since those tries. The right password or a password reset starts the count for the number again. |
| ACC-15 | An email address is optional. It is saved only after a one-time code that was sent to it, and can be changed or removed at any time. Each address belongs to at most one account, and capital letters make no difference. That another account has it is said only to somebody who entered the right code. |

## API

| Call | Purpose |
| --- | --- |
| `POST /auth/codes` | Send a one-time code: `{destination, purpose, language}` |
| `POST /auth/codes/check` | Confirm the number before the rest is filled in: `{destination, purpose, code}` |
| `POST /auth/register` | `{phone, code, password, displayName, language, adult, consents[]}`. Also logs in. `consents` holds `{purpose, textVersion, language}` for each box that was ticked |
| `POST /auth/login`, `POST /auth/logout` | Start or end a session. Login takes `{phone, password, code?}`. On a new device it sends a code and answers `403` with `CODE_REQUIRED`. Send it again with the code, or without one to get another |
| `POST /auth/password-reset` | `{phone, code, newPassword}`. Also logs in |
| `GET /me`, `PATCH /me` | Own account, and the language of SMS and emails |
| `POST /me/email/code` | Send a code to a new email address: `{email}` |
| `PUT /me/email`, `DELETE /me/email` | Save the address with its code: `{email, code}`, or remove it |
| `GET /me/devices`, `DELETE /me/devices/{id}` | Where the person is logged in, newest first. The list is short, so it has no pages |
| `GET /me/consents` | Everything the person ever agreed to, newest first. The list is short, so it has no pages |
| `PUT /me/consents/{purpose}`, `DELETE /me/consents/{purpose}` | Give: `{textVersion, language}`, or withdraw |
| `POST /me/data-export`, `GET /me/data-export` | Ask for a data download, or see how far it is: `{state, availableUntil}` with `NONE`, `PREPARING` or `READY` |
| `GET /me/data-export/file` | The ZIP |
| `POST /me/deletion`, `DELETE /me/deletion` | Delete the account: `{password}`, or undo. `GET /me` has the end of the 14 days in `deletionAt` |
| `GET /admin/data-requests` | Open requests with due dates. Comes with the administrator role |

The calls for notifications are in [section 8 of the foundation](00-foundation.md).

Public interface for other modules: `AccountsApi.findAccount(id)`, `hasConsent(id, purpose)`, `requireRole(id, role)`.

## Screens

1. **Sign up:** phone, code, then name, password, language and consents. Three short steps with a progress bar.
2. **Log in**, with the code as a second step on a new device, and **forgot password**, with the same three steps as the sign-up.
3. **Home after sign-up:** three clear choices: "Find a partner", "Plan our wedding", "I offer wedding services".
4. **Settings:** language of SMS and emails, email address, switches for emails (once there is an address), consents, devices, data download and account deletion. Every choice is saved at once. While the account is being deleted, one page to keep it replaces this and every other page of the person.
5. **Your devices:** its own page, which the settings link to.
6. **Notifications:** a list, newest first. The feature that sends a message adds the link to its page.
7. **Terms and privacy notice:** open to visitors. A draft until the lawyer has checked it.

## What each later module must do

A module that saves anything about people:

1. Has a Spring bean of the type `PersonalData`. It gives the module's part of the download: data for a JSON file, and the ids of photos and documents. It holds nothing about anybody else.
2. Listens to `AccountDeleted(account)` from `accounts.events` with an `@ApplicationModuleListener`. It deletes everything of that account, calls `MediaApi.delete` for its files, and is safe to run twice. Like every event it is retried until it works.
3. Tests both. `DataDownloadAndDeletionTest` shows how, and searches every table, also new ones, for traces of an erased account. Add the module's data to it.

The first module that shows a person to others also hides them as soon as the deletion is requested, and shows them again if it is undone. It adds what it needs for that to `accounts`.

`notification` may not depend on `accounts`, so `accounts` calls `NotificationApi.dataOf` and `NotificationApi.forget` instead.

## Acceptance criteria

- **ACC-1:** Given a verified code but no adult tick, when I submit, then no account is created and the box shows an error.
- **ACC-3:** Given five wrong codes, when I enter the right one, then it is refused and I must ask for a new code.
- **ACC-4:** Given three codes sent this hour, when I ask for a fourth, then I get `429` and no SMS is sent.
- **ACC-5:** Given a number that already has an account, when someone signs up with it, then the screen looks the same as for a new number, and the real owner gets a message.
- **ACC-6:** Given a device where I never logged in, when I enter the right password, then I am not logged in until I enter the code from the SMS.
- **ACC-7:** Given I am logged in on two devices, when I reset my password on a third, then both are logged out and need the new password and a code.
- **ACC-8:** Given the last step of the sign-up, when I tick everything except the consent to data abroad, then no account is created and that box shows an error. Without the marketing box it works.
- **ACC-9:** Given a published profile, when I withdraw consent for sensitive data, then the next search does not contain my profile and the three database fields are empty.
- **ACC-10:** Given I asked for my data and it is ready, when I open the download seven days later, then I get `404`, and until then I get a ZIP with everything that each module saved about me.
- **ACC-11:** Given deletion was requested 15 days ago, when the nightly job runs, then no table outside `membership` holds my account id, name or phone number.
- **ACC-14:** Given ten wrong passwords this hour, when I enter the right one, then I get `429`, and after an hour it works again.
- **ACC-15:** Given an address that another account uses, when I ask for a code, then the answer is the same as for any address. Only after the right code am I told that it is taken.

## Build steps

1. **Done.** One-time codes with limits, then registration and login (ACC-1 to ACC-5 and ACC-14). Codes go out through `NotificationApi.sendCode`, and registration calls `saveRecipient`. The account has only the fields that this step uses. `status`, `roles`, the events and `AccountsApi` come with the step or module that first needs them.
2. **Done.** Sessions, devices, the code for a new device (ACC-6) and password reset. Sessions are in the database, so they survive a restart.
3. **Done.** Consent records, with the boxes on the last step of the sign-up, and the settings screen, with the language, a confirmed email address (ACC-15) and the switches for emails. Also the list of in-app messages ([section 8](00-foundation.md)). `ConsentWithdrawn` and `hasConsent` come with the first module that needs them, and so does ACC-9.
4. **Done.** Data download (ACC-10), and deletion through the `AccountDeleted` event (ACC-11). Every later module must [add its part](#what-each-later-module-must-do). ACC-12 comes with the wedding.
5. Administrator role, second factor, the action log and `GET /admin/data-requests`.

## Open questions

| Question | Default until answered |
| --- | --- |
| Which SMS company? | Log-only sender in development. The backend starts nowhere else without a real one, so choose before testing with real people |
| Which country hosts the data? | Undecided. The `DATA_ABROAD` text says only "outside Sri Lanka". If the data stays in Sri Lanka, remove the box |
| What do the terms and the privacy notice say? | A short draft, marked as one. A lawyer must write or check the real text, which then gets the next version |
| What happens to people who agreed to an older text? | Nothing: their consent stays valid and they are not asked again. Decide this when a text changes for the first time |
| How does somebody notice a new message in the app? | They open the list. There is no mark for unread ones yet |
| Are twenty codes an hour enough for one network address? Mobile networks often put many customers behind one | Yes. Watch how often `TOO_MANY_CODES` appears after launch |
| Anybody can use up the three codes an hour of somebody else's number, for example with the sign-up. Its owner then cannot reset the password or log in on a new device until the hour is over. Is that acceptable? | Yes. Devices that are already confirmed need no code. Watch how often `TOO_MANY_CODES` appears after launch |
| How can somebody who is logged in change the password? | Log out and use "Forgot your password?". There is no other call yet |
| The download is made in memory. Is that enough once people have many photos? | Yes. Each file is at most 10 MB and is saved smaller. Measure it when the first module adds photos |
| Which pages do the three choices after sign-up open? | None exist yet, so the home page only greets the person. Each feature adds its choice |

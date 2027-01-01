# Wedding Platform

One website for a Sri Lankan wedding: finding a partner, matching horoscopes, planning the budget together, and hiring vendors.

## Language

### People and access

**Account**:
One person's login on the platform, identified by a verified phone number.
_Avoid_: User, customer, login

**Device**:
A browser in which a person confirmed a one-time code for their **Account**. For a year after the last login there, the password is enough.
_Avoid_: Session (that is only one login on a **Device**), client, computer

**Consent**:
An **Account** holder's agreement to one use of their data, such as keeping it abroad. It records which text they read, and when they gave and withdrew it.
_Avoid_: Permission, opt-in

**Data Export**:
A ZIP file with everything saved about one **Account** holder, which they asked for with "Download my data".
_Avoid_: Backup, dump, report

**Data Request**:
A **Data Export** that is still being prepared, or the deletion of an **Account** that has not happened yet. Each has a date by which it must be done.
_Avoid_: Ticket, case, complaint

**Administrator**:
An **Account** holder who also works for the platform and may see what others saved there.
_Avoid_: Admin user, moderator, staff, support

**Second Factor**:
The code from an authenticator app that an **Administrator** enters after the password.
_Avoid_: One-time code (that comes by SMS or email), 2FA, PIN

**Action Log**:
The list of everything that **Administrators** did with other people's data, and why. Nobody can change it.
_Avoid_: Audit trail, history, activity (that belongs to a **Wedding**)

**Paid Member**:
An **Account** holder whose **Membership** is active today.
_Avoid_: Premium user, subscriber

**Free Member**:
An **Account** holder without an active **Membership**.
_Avoid_: Basic user, guest

**Membership**:
A period during which an **Account** has paid access to partner search.
_Avoid_: Subscription, package

**Plan**:
A **Membership** length offered at a set price, such as three months.
_Avoid_: Package, tier

### Messages

**Notification**:
A message from the platform to one **Account** about something that happened. The app always shows it, and some also go out by email or SMS.
_Avoid_: Alert, push, news

**Recipient**:
The phone number, email address and language through which an **Account** gets **Notifications** outside the app.
_Avoid_: Contact (see **Contact Details**)

### Find partner

**Partner Profile**:
The published description of one person who is looking to marry.
_Avoid_: Ad, advertisement, listing, proposal

**Candidate**:
The person a **Partner Profile** describes, who may not be the person who wrote it.
_Avoid_: Subject, member

**Profile Manager**:
The **Account** holder who writes and runs a **Partner Profile**: the **Candidate**, or a parent, sibling, relative or friend.
_Avoid_: Creator, owner, author

**Free Profile**:
A **Partner Profile** whose **Profile Manager** is a **Free Member**.

**Paid Profile**:
A **Partner Profile** whose **Profile Manager** is a **Paid Member**.
_Avoid_: Premium profile

**Contact Details**:
The phone numbers and email through which a **Candidate** or family can be reached.

**Access Request**:
A question from a **Paid Member** to a **Profile Manager** asking to see **Contact Details**, photos or the **Horoscope**.
_Avoid_: Interest, connection, proposal, friend request

**Partner Preferences**:
What a **Candidate** hopes for in a partner, such as an age range or district.

### Horoscope

**Horoscope**:
A person's birth chart facts used for matching: **Nekatha**, **Pada** and **Rashi**.
_Avoid_: Star sign, zodiac

**Handahana**:
The traditional written horoscope document prepared by an **Astrologer**.
_Avoid_: Kendra (that is only the chart drawing)

**Nekatha**:
The birth star: one of 27 equal parts of the sky in which the Moon stood at birth.
_Avoid_: Nakshatra, nakath (that means an auspicious time)

**Pada**:
One of the four equal quarters of a **Nekatha**.

**Rashi**:
The Moon sign: one of 12 equal parts of the sky in which the Moon stood at birth.
_Avoid_: Lagna, zodiac sign

**Lagna**:
The sign rising on the eastern horizon at birth. It is not the **Rashi**.
_Avoid_: Star sign

**Porondam**:
One traditional compatibility check between a bride's and a groom's **Horoscope**.
_Avoid_: Porutham, koota

**Dasa Porondam**:
The set of ten main **Porondam**.

**Visi Porondam**:
The full set of twenty **Porondam**, which contains the **Dasa Porondam**.

**Match Report**:
The result of checking the **Porondam** between one bride and one groom.

**Astrologer**:
A person approved by the platform to review a **Match Report** by hand.

### Wedding budget

**Wedding**:
The shared plan of one bride and one groom.
_Avoid_: Event, project, workspace

**Couple**:
The bride and groom who share a **Wedding**. Each has their own **Account**.

**Function**:
One celebration inside a **Wedding**, such as the engagement, the wedding day or the homecoming.
_Avoid_: Event

**Budget Item**:
One thing the **Couple** expects to pay for.
_Avoid_: Expense, line

**Planned Amount**:
What the **Couple** expects a **Budget Item** to cost before agreeing a price.
_Avoid_: Estimate

**Agreed Amount**:
The final price settled with whoever supplies a **Budget Item**.
_Avoid_: Actual, quoted amount

**Side**:
The bride's family or the groom's family, as a payer.

### Vendors

**Vendor**:
A business that offers wedding services on the platform.
_Avoid_: Supplier, merchant, seller, partner

**Listing**:
One service page of a **Vendor**, in exactly one **Category**.
_Avoid_: Ad, profile

**Category**:
The kind of service a **Listing** offers: hotel, photographer, event coordinator or music provider.

**Vendor Package**:
A fixed offer with a starting price inside a **Listing**.
_Avoid_: Plan (that is for **Membership**)

**Bookable Unit**:
The thing that can be taken only once at a time, such as a hall, a photo team or a band.
_Avoid_: Resource

**Enquiry**:
A **Couple**'s question to one **Listing** about one **Function**.
_Avoid_: Lead, request

**Quote**:
A **Vendor**'s priced offer in answer to an **Enquiry**.
_Avoid_: Estimate, invoice

**Booking**:
A **Quote** the **Couple** accepted and the **Vendor** then confirmed for a date.
_Avoid_: Reservation, order

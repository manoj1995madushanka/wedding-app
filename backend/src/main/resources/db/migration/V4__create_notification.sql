-- How to reach each account by phone and email. The module accounts keeps this up to date.
-- The application encrypts the phone number and email address, so SQL cannot search for them.
-- None of these tables needs a version, because no two people edit the same row.
CREATE TABLE notification.recipient
(
  account_id UUID PRIMARY KEY,
  phone      BYTEA NOT NULL,
  email      BYTEA,
  language   TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL
);

-- Emails that a person does not want. Without a row they are sent.
CREATE TABLE notification.email_switched_off
(
  account_id UUID NOT NULL REFERENCES notification.recipient ON DELETE CASCADE,
  template   TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL,
  PRIMARY KEY (account_id, template)
);

-- One row for each message in the app. The frontend translates the template and its values.
-- The reference makes sure that no message is added after an account was erased.
CREATE TABLE notification.notification
(
  id              UUID PRIMARY KEY,
  account_id      UUID NOT NULL REFERENCES notification.recipient ON DELETE CASCADE,
  template        TEXT NOT NULL,
  template_values JSONB NOT NULL,
  emailed_at      TIMESTAMPTZ,
  sms_on          DATE, -- the day in Colombo whose one SMS is reserved for this message
  sms_sent_at     TIMESTAMPTZ,
  created_at      TIMESTAMPTZ NOT NULL,
  updated_at      TIMESTAMPTZ NOT NULL,
  CONSTRAINT at_most_one_sms_a_day UNIQUE (account_id, template, sms_on)
);

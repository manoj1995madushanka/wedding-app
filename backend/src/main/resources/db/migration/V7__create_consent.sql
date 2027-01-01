-- What a person agreed to. A row is never changed, except that withdrawing fills in withdrawn_at. Agreeing again after
-- that adds a row, so the table is also the proof of what happened before.
CREATE TABLE accounts.consent
(
  id           UUID PRIMARY KEY,
  account_id   UUID NOT NULL REFERENCES accounts.account ON DELETE CASCADE,
  purpose      TEXT NOT NULL,
  text_version INTEGER NOT NULL,
  language     TEXT NOT NULL,
  given_at     TIMESTAMPTZ NOT NULL,
  withdrawn_at TIMESTAMPTZ,
  created_at   TIMESTAMPTZ NOT NULL,
  updated_at   TIMESTAMPTZ NOT NULL
);
-- Agreeing twice to the same text changes nothing.
CREATE UNIQUE INDEX consent_open_idx ON accounts.consent (account_id, purpose, text_version) WHERE withdrawn_at IS NULL;
CREATE INDEX consent_account_idx ON accounts.consent (account_id, given_at);

-- Encrypted like the phone number. It is saved only once it is confirmed, and then belongs to one account.
ALTER TABLE accounts.account ADD COLUMN email BYTEA;
ALTER TABLE accounts.account ADD COLUMN email_hash BYTEA UNIQUE;

-- The list in the app, newest first.
CREATE INDEX notification_account_idx ON notification.notification (account_id, created_at DESC, id DESC);

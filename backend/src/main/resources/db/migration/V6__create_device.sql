-- A browser in which a person confirmed a code for their account. While they are logged in there, session_hash is set.
-- Several accounts can share a browser, and then their rows have the same token_hash. The cookies hold the real tokens.
CREATE TABLE accounts.device
(
  id           UUID PRIMARY KEY,
  account_id   UUID NOT NULL REFERENCES accounts.account ON DELETE CASCADE,
  token_hash   BYTEA NOT NULL,
  session_hash BYTEA UNIQUE,
  browser      TEXT,
  system       TEXT,
  logged_in_at TIMESTAMPTZ NOT NULL,
  created_at   TIMESTAMPTZ NOT NULL,
  updated_at   TIMESTAMPTZ NOT NULL,
  UNIQUE (account_id, token_hash)
);
CREATE INDEX device_token_idx ON accounts.device (token_hash);

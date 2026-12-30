-- One person's login. The application encrypts the phone number. The hash of it finds the account again and keeps the
-- number unique. Nobody can make that hash without the application's key.
CREATE TABLE accounts.account
(
  id                 UUID PRIMARY KEY,
  phone              BYTEA NOT NULL,
  phone_hash         BYTEA NOT NULL UNIQUE,
  password_hash      TEXT NOT NULL,
  display_name       TEXT NOT NULL,
  language           TEXT NOT NULL,
  adult_confirmed_at TIMESTAMPTZ NOT NULL,
  version            INTEGER NOT NULL,
  created_at         TIMESTAMPTZ NOT NULL,
  updated_at         TIMESTAMPTZ NOT NULL
);

-- Every code of the last day, because the limits count them. Rows are deleted after that.
CREATE TABLE accounts.one_time_code
(
  id               UUID PRIMARY KEY,
  destination_hash BYTEA NOT NULL,
  network_hash     BYTEA NOT NULL,
  purpose          TEXT NOT NULL,
  code_hash        BYTEA NOT NULL,
  expires_at       TIMESTAMPTZ NOT NULL,
  wrong_tries      INTEGER NOT NULL,
  created_at       TIMESTAMPTZ NOT NULL,
  updated_at       TIMESTAMPTZ NOT NULL
);
CREATE INDEX one_time_code_destination_idx ON accounts.one_time_code (destination_hash, created_at);
CREATE INDEX one_time_code_network_idx ON accounts.one_time_code (network_hash, created_at);

-- Every wrong password of the last hour, also for phone numbers without an account.
CREATE TABLE accounts.failed_login
(
  id           UUID PRIMARY KEY,
  phone_hash   BYTEA NOT NULL,
  network_hash BYTEA NOT NULL,
  created_at   TIMESTAMPTZ NOT NULL,
  updated_at   TIMESTAMPTZ NOT NULL
);
CREATE INDEX failed_login_phone_idx ON accounts.failed_login (phone_hash, created_at);
CREATE INDEX failed_login_network_idx ON accounts.failed_login (network_hash, created_at);

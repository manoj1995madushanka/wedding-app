-- Set while a person can still undo the deletion of their account. After that the whole row is deleted.
ALTER TABLE accounts.account ADD COLUMN deletion_requested_at TIMESTAMPTZ;
CREATE INDEX account_deletion_idx ON accounts.account (deletion_requested_at) WHERE deletion_requested_at IS NOT NULL;

-- The newest download that each person asked for. The content is a ZIP that the application encrypts, because it holds
-- the contact details. It is empty until the ZIP is ready.
CREATE TABLE accounts.data_export
(
  account_id   UUID PRIMARY KEY REFERENCES accounts.account ON DELETE CASCADE,
  id           UUID NOT NULL,
  requested_at TIMESTAMPTZ NOT NULL,
  ready_at     TIMESTAMPTZ,
  content      BYTEA,
  created_at   TIMESTAMPTZ NOT NULL,
  updated_at   TIMESTAMPTZ NOT NULL
);

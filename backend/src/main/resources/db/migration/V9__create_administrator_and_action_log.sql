-- Only the command on the server writes this. Everybody is a member, so that is not in the list.
ALTER TABLE accounts.account ADD COLUMN roles TEXT[] NOT NULL DEFAULT '{}';

-- When an administrator entered the code of their app in the current session. A new login empties it.
ALTER TABLE accounts.device ADD COLUMN second_factor_at TIMESTAMPTZ;

-- What an authenticator app and the application both know. The application encrypts the key.
CREATE TABLE accounts.second_factor
(
  account_id    UUID PRIMARY KEY REFERENCES accounts.account ON DELETE CASCADE,
  key           BYTEA NOT NULL,
  last_step     BIGINT NOT NULL, -- the half minute of the last code that was used, counted from 1970
  wrong_tries   INTEGER NOT NULL, -- in a row
  last_wrong_at TIMESTAMPTZ,
  created_at    TIMESTAMPTZ NOT NULL,
  updated_at    TIMESTAMPTZ NOT NULL
);

-- What administrators did with the data of others. Without administrator_id it was a command on the server, which the
-- action shows, or that account was erased.
CREATE TABLE accounts.action_log
(
  id               UUID PRIMARY KEY,
  action           TEXT NOT NULL,
  administrator_id UUID REFERENCES accounts.account ON DELETE SET NULL,
  subject_id       UUID REFERENCES accounts.account ON DELETE SET NULL, -- whose data it was about, if it was one person
  reason           TEXT,
  created_at       TIMESTAMPTZ NOT NULL,
  updated_at       TIMESTAMPTZ NOT NULL
);
CREATE INDEX action_log_subject_idx ON accounts.action_log (subject_id, created_at);
CREATE INDEX action_log_administrator_idx ON accounts.action_log (administrator_id);

-- Refuses every change except the two above, which happen when an account is erased. A reason can name the person, so it
-- goes at the same moment.
CREATE FUNCTION accounts.protect_action_log() RETURNS trigger LANGUAGE plpgsql AS
$$
BEGIN
  IF TG_OP = 'UPDATE' THEN
    IF NEW.subject_id IS NULL AND OLD.subject_id IS NOT NULL THEN
      IF EXISTS (SELECT FROM accounts.account WHERE id = OLD.subject_id) THEN
        RAISE EXCEPTION 'The action log cannot be changed';
      END IF;
      OLD.subject_id := NULL;
      OLD.reason := NULL;
      NEW.reason := NULL;
    END IF;
    IF NEW.administrator_id IS NULL AND OLD.administrator_id IS NOT NULL
      AND NOT EXISTS (SELECT FROM accounts.account WHERE id = OLD.administrator_id) THEN
      OLD.administrator_id := NULL;
    END IF;
    IF NEW IS NOT DISTINCT FROM OLD THEN
      RETURN NEW;
    END IF;
  END IF;
  RAISE EXCEPTION 'The action log cannot be changed';
END
$$;
CREATE TRIGGER protect_rows BEFORE UPDATE OR DELETE ON accounts.action_log
  FOR EACH ROW EXECUTE FUNCTION accounts.protect_action_log();
CREATE TRIGGER protect_table BEFORE TRUNCATE ON accounts.action_log
  FOR EACH STATEMENT EXECUTE FUNCTION accounts.protect_action_log();

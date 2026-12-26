-- One row for each photo or document. The content is in the file storage under the same id.
-- A row never changes after it was added, so it needs no version.
CREATE TABLE media.file
(
  id         UUID PRIMARY KEY,
  type       TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL
);

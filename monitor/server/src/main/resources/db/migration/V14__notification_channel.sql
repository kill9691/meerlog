CREATE TABLE notification_channel (
    id             BIGINT  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    type           TEXT    NOT NULL,
    name           TEXT    NOT NULL,
    url            TEXT,
    bot_token      TEXT,
    chat_id        TEXT,
    language       TEXT    NOT NULL,
    enabled        BOOLEAN NOT NULL,
    new_issue      BOOLEAN NOT NULL,
    reopened_issue BOOLEAN NOT NULL,
    collector      BOOLEAN NOT NULL,
    app            BOOLEAN NOT NULL
);

ALTER TABLE setting ADD COLUMN public_url TEXT;
ALTER TABLE setting ALTER COLUMN log_retention_days DROP NOT NULL;

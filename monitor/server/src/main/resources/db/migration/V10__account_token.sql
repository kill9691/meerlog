CREATE TABLE account (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    only_one      BOOLEAN NOT NULL DEFAULT TRUE UNIQUE CHECK (only_one),
    username      TEXT    NOT NULL,
    password_hash TEXT    NOT NULL,
    session_key   UUID    NOT NULL
);

CREATE TABLE token (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name         TEXT        NOT NULL,
    kind         TEXT        NOT NULL,
    hash         TEXT        NOT NULL UNIQUE,
    created_at   TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ
);

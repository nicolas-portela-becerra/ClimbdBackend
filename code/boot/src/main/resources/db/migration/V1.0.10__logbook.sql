CREATE TABLE IF NOT EXISTS ascent (
    id           SERIAL PRIMARY KEY,
    user_id      INT         NOT NULL REFERENCES "user"(id),
    boulder_id   INT         NOT NULL REFERENCES boulder(id),
    climbed_on   TIMESTAMPTZ        NOT NULL,
    attempts     SMALLINT    CHECK (attempts BETWEEN 1 AND 999),
    created_date TIMESTAMPTZ NOT NULL,
    updated_date TIMESTAMPTZ,
    is_deleted   BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX uq_ascent_user_boulder_day
    ON ascent (user_id, boulder_id, climbed_on) WHERE NOT is_deleted;

CREATE INDEX idx_ascent_boulder ON ascent (boulder_id, user_id, climbed_on, id) WHERE NOT is_deleted;

CREATE INDEX idx_ascent_user ON ascent (user_id);

CREATE INDEX idx_ascent_user_boulder ON ascent (user_id, boulder_id);
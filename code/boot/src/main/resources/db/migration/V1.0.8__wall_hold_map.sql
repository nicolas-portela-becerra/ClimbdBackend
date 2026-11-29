CREATE TABLE wall_hold (
    id SERIAL PRIMARY KEY,
    wall_image_id INT NOT NULL REFERENCES wall_image(id) ON DELETE CASCADE,
    polygon JSONB NOT NULL,
    source VARCHAR(10) NOT NULL CHECK (source IN ('MANUAL', 'DETECTED')),
    confidence REAL,
    created_by INT NOT NULL REFERENCES "user"(id),
    created_date TIMESTAMPTZ NOT NULL,
    updated_date TIMESTAMPTZ
);
CREATE INDEX idx_wall_hold_wall_image_id ON wall_hold(wall_image_id);

-- When the map was last saved. NULL: never mapped.
ALTER TABLE wall_image ADD COLUMN holds_updated_date TIMESTAMPTZ;

-- A boulder hold can point at a mapped hold. It keeps its circle as the fallback.
ALTER TABLE hold ADD COLUMN wall_hold_id INT REFERENCES wall_hold(id) ON DELETE SET NULL;
CREATE INDEX idx_hold_wall_hold_id ON hold(wall_hold_id);

-- Editing lock of a wall's hold map: one staff member at a time, until it expires.
ALTER TABLE wall_image ADD COLUMN holds_locked_by INT REFERENCES "user"(id) ON DELETE SET NULL;
ALTER TABLE wall_image ADD COLUMN holds_lock_expires TIMESTAMPTZ;
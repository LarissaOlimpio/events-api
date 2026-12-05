CREATE EXTENSION IF NOT EXISTS unaccent;

ALTER TABLE events ADD COLUMN slug VARCHAR(255);
ALTER TABLE events ADD COLUMN category VARCHAR(32) NOT NULL DEFAULT 'PARTY';

DO $$
DECLARE
    event_row RECORD;
    base_slug TEXT;
    candidate TEXT;
BEGIN
    FOR event_row IN SELECT id, title FROM events ORDER BY id LOOP
        base_slug := trim(both '-' from regexp_replace(lower(unaccent(event_row.title)), '[^a-z0-9]+', '-', 'g'));
        candidate := base_slug;
        WHILE EXISTS (SELECT 1 FROM events WHERE slug = candidate) LOOP
            candidate := base_slug || '-' || substr(encode(gen_random_bytes(4), 'hex'), 1, 5);
        END LOOP;
        UPDATE events SET slug = candidate WHERE id = event_row.id;
    END LOOP;
END $$;

ALTER TABLE events ALTER COLUMN slug SET NOT NULL;
ALTER TABLE events ADD CONSTRAINT uk_events_slug UNIQUE (slug);

ALTER TABLE address ADD COLUMN venue_name VARCHAR(255);
ALTER TABLE address ADD COLUMN address_line VARCHAR(255);

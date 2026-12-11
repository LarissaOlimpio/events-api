CREATE TABLE organization (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR NOT NULL,
    status VARCHAR NOT NULL DEFAULT 'APPROVED',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE users ADD COLUMN organization_id UUID REFERENCES organization(id);
ALTER TABLE events ADD COLUMN organization_id UUID REFERENCES organization(id);

DO $$
DECLARE
    user_row RECORD;
    organization_uuid UUID;
BEGIN
    FOR user_row IN
        SELECT DISTINCT u.id, u.name
        FROM users u JOIN events e ON e.user_id = u.id
        WHERE u.role = 'ORGANIZER'
    LOOP
        INSERT INTO organization (name) VALUES (user_row.name) RETURNING id INTO organization_uuid;
        UPDATE users SET organization_id = organization_uuid WHERE id = user_row.id;
        UPDATE events SET organization_id = organization_uuid WHERE user_id = user_row.id;
    END LOOP;

    IF EXISTS (SELECT 1 FROM events WHERE organization_id IS NULL) THEN
        INSERT INTO organization (name) VALUES ('Legacy Org') RETURNING id INTO organization_uuid;
        UPDATE events SET organization_id = organization_uuid WHERE organization_id IS NULL;
    END IF;
END $$;

ALTER TABLE events ALTER COLUMN organization_id SET NOT NULL;

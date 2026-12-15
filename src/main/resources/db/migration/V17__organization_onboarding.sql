ALTER TABLE organization ADD COLUMN contact_name varchar(100);
ALTER TABLE organization ADD COLUMN contact_email varchar(254);
ALTER TABLE organization ADD COLUMN rejection_reason varchar(500);
ALTER TABLE organization ADD COLUMN reviewed_at timestamptz;

CREATE TABLE organization_invitations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL REFERENCES organization(id),
    name varchar(100) NOT NULL,
    email varchar(254) NOT NULL,
    token_hash varchar(64) NOT NULL UNIQUE,
    expires_at timestamptz NOT NULL,
    accepted_at timestamptz,
    created_at timestamptz NOT NULL
);
CREATE INDEX idx_organization_invitation_org_created ON organization_invitations(organization_id, created_at DESC);

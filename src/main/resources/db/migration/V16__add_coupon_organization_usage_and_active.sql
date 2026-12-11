ALTER TABLE coupon ADD COLUMN organization_id UUID REFERENCES organization(id);
ALTER TABLE coupon ADD COLUMN max_uses INT;
ALTER TABLE coupon ADD COLUMN used_count INT NOT NULL DEFAULT 0 CHECK (used_count >= 0);
ALTER TABLE coupon ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE coupon c
SET organization_id = e.organization_id
FROM events e
WHERE c.event_id = e.id;

ALTER TABLE coupon ALTER COLUMN organization_id SET NOT NULL;
ALTER TABLE coupon ADD CONSTRAINT chk_coupon_max_uses CHECK (max_uses IS NULL OR max_uses > 0);
ALTER TABLE coupon ADD CONSTRAINT chk_coupon_used_count_limit
    CHECK (max_uses IS NULL OR used_count <= max_uses);

CREATE UNIQUE INDEX ux_coupon_organization_lower_code ON coupon (organization_id, lower(code));

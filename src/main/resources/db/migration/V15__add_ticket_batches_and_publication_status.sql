ALTER TABLE events ADD COLUMN publication_status VARCHAR NOT NULL DEFAULT 'DRAFT';
ALTER TABLE events ALTER COLUMN price DROP NOT NULL;

CREATE TABLE ticket_batch (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL REFERENCES events(id),
    name VARCHAR NOT NULL,
    price NUMERIC(10,2) NOT NULL,
    total_quantity INT NOT NULL CHECK (total_quantity > 0),
    available_quantity INT NOT NULL CHECK (available_quantity BETWEEN 0 AND total_quantity),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

UPDATE events SET publication_status = 'PUBLISHED';
INSERT INTO ticket_batch (event_id, name, price, total_quantity, available_quantity)
SELECT id, 'Lote 1', price, 100, 100 FROM events;

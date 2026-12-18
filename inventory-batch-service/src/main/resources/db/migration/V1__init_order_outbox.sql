CREATE TABLE medicine_batches (
    id UUID PRIMARY KEY,
    batch_number VARCHAR(40) NOT NULL UNIQUE,
    medicine_id UUID NOT NULL,
    available_quantity INT NOT NULL CHECK (available_quantity >= 0),
    reserved_quantity INT NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    cold_chain_required BOOLEAN NOT NULL DEFAULT FALSE,
    expiry_date DATE NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_medicine_batches_medicine_expiry
    ON medicine_batches (medicine_id, expiry_date ASC);

CREATE TABLE batch_reservations (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE,
    batch_id UUID NOT NULL REFERENCES medicine_batches (id),
    medicine_id UUID NOT NULL,
    reserved_quantity INT NOT NULL CHECK (reserved_quantity > 0),
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(60) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    correlation_id UUID NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NEW',
    retry_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_outbox_events_new_created
    ON outbox_events (created_at ASC)
    WHERE status = 'NEW';

CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    consumer_name VARCHAR(80) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO medicine_batches (
    id,
    batch_number,
    medicine_id,
    available_quantity,
    reserved_quantity,
    cold_chain_required,
    expiry_date
) VALUES (
    '55555555-5555-4555-8555-555555555555',
    'BATCH-INS-2027-01',
    'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
    100,
    0,
    TRUE,
    '2027-12-31'
);

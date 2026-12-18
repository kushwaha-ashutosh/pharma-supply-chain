ALTER TABLE medicine_batches
    ADD COLUMN recalled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN recall_reason VARCHAR(200),
    ADD COLUMN recalled_at TIMESTAMPTZ;

CREATE INDEX idx_medicine_batches_recalled_expiry
    ON medicine_batches (medicine_id, recalled, expiry_date ASC);
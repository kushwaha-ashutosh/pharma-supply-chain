CREATE TABLE IF NOT EXISTS medicines (
    id UUID PRIMARY KEY,
    sku VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    dosage_form VARCHAR(64) NOT NULL,
    cold_chain_required BOOLEAN NOT NULL DEFAULT FALSE,
    min_temp_celsius NUMERIC(4,1),
    max_temp_celsius NUMERIC(4,1),
    base_unit_price NUMERIC(12,2) NOT NULL,
    bulk_discount_threshold INTEGER NOT NULL DEFAULT 50,
    bulk_unit_price NUMERIC(12,2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

INSERT INTO medicines (
    id, sku, name, dosage_form, cold_chain_required,
    min_temp_celsius, max_temp_celsius,
    base_unit_price, bulk_discount_threshold, bulk_unit_price
) VALUES (
    'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
    'MED-INS-GLARGINE-100',
    'Insulin Glargine 100 IU/mL Pen',
    'INJECTABLE_PEN',
    TRUE,
    2.0,
    8.0,
    125.50,
    50,
    112.00
) ON CONFLICT (id) DO NOTHING;

INSERT INTO medicines (
    id, sku, name, dosage_form, cold_chain_required,
    min_temp_celsius, max_temp_celsius,
    base_unit_price, bulk_discount_threshold, bulk_unit_price
) VALUES (
    'cccccccc-cccc-4ccc-8ccc-cccccccccccc',
    'MED-AMOX-500-CAP',
    'Amoxicillin 500mg Capsule Pack',
    'CAPSULE',
    FALSE,
    15.0,
    25.0,
    18.75,
    100,
    15.25
) ON CONFLICT (id) DO NOTHING;
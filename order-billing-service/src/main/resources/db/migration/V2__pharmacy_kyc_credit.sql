CREATE TABLE pharmacy_accounts (
    id UUID PRIMARY KEY,
    legal_name VARCHAR(140) NOT NULL,
    branch_code VARCHAR(40) NOT NULL UNIQUE,
    drug_license_number VARCHAR(80) NOT NULL UNIQUE,
    gstin VARCHAR(25) NOT NULL,
    kyc_status VARCHAR(24) NOT NULL DEFAULT 'PENDING_KYC',
    credit_limit NUMERIC(14, 2) NOT NULL DEFAULT 0,
    active_credit_hold NUMERIC(14, 2) NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO pharmacy_accounts (
    id, legal_name, branch_code, drug_license_number, gstin, kyc_status, credit_limit, active_credit_hold
) VALUES (
    'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
    'Apex Care Pharmacy',
    'BLR-01',
    'KA-BLR-20B-88412',
    '29AABCA1234F1Z5',
    'ACTIVE',
    50000.00,
    0.00
) ON CONFLICT (id) DO NOTHING;

INSERT INTO pharmacy_accounts (
    id, legal_name, branch_code, drug_license_number, gstin, kyc_status, credit_limit, active_credit_hold
) VALUES (
    '11111111-1111-4111-8111-111111111111',
    'GreenLeaf Medicals',
    'BLR-02',
    'KA-BLR-21B-99204',
    '29AABCG5678K1Z2',
    'PENDING_KYC',
    25000.00,
    0.00
) ON CONFLICT (id) DO NOTHING;
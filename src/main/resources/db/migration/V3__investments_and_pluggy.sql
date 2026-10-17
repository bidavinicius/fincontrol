ALTER TABLE accounts ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'MANUAL';
ALTER TABLE accounts ADD COLUMN external_id VARCHAR(150);
ALTER TABLE accounts ADD COLUMN synced_at TIMESTAMP WITH TIME ZONE;
CREATE UNIQUE INDEX uk_accounts_source_external ON accounts(source, external_id) WHERE external_id IS NOT NULL;

CREATE TABLE investments (
    id UUID PRIMARY KEY,
    name VARCHAR(180) NOT NULL,
    code VARCHAR(80),
    institution VARCHAR(100) NOT NULL,
    type VARCHAR(30) NOT NULL,
    quantity NUMERIC(24,8),
    invested_amount NUMERIC(19,2),
    current_value NUMERIC(19,2) NOT NULL CHECK (current_value >= 0),
    reference_date DATE NOT NULL,
    source VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    external_id VARCHAR(150),
    item_id VARCHAR(150),
    synced_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CHECK (invested_amount IS NULL OR invested_amount >= 0),
    CHECK (quantity IS NULL OR quantity >= 0)
);
CREATE UNIQUE INDEX uk_investments_source_external ON investments(source, external_id) WHERE external_id IS NOT NULL;

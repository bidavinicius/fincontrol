CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    institution VARCHAR(100) NOT NULL,
    type VARCHAR(30) NOT NULL,
    current_balance NUMERIC(19, 2) NOT NULL DEFAULT 0,
    currency CHAR(3) NOT NULL DEFAULT 'BRL',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    type VARCHAR(20) NOT NULL,
    color VARCHAR(7),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_categories_name_type UNIQUE (name, type)
);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL REFERENCES accounts(id),
    category_id UUID REFERENCES categories(id),
    description VARCHAR(180) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    type VARCHAR(20) NOT NULL,
    occurred_on DATE NOT NULL,
    source VARCHAR(20) NOT NULL,
    external_id VARCHAR(150),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE UNIQUE INDEX uk_transactions_source_external_id
    ON transactions (source, external_id)
    WHERE external_id IS NOT NULL;

CREATE INDEX idx_transactions_occurred_on ON transactions (occurred_on);
CREATE INDEX idx_transactions_account_id ON transactions (account_id);
CREATE INDEX idx_transactions_category_id ON transactions (category_id);

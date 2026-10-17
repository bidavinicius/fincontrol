ALTER TABLE transactions
    ADD COLUMN type_manually_adjusted BOOLEAN NOT NULL DEFAULT FALSE;

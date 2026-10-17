ALTER TABLE transactions
    ADD COLUMN payment_method_manually_adjusted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN matched_scheduled_transaction_id UUID,
    ADD COLUMN auto_match_description VARCHAR(180),
    ADD COLUMN auto_match_amount NUMERIC(19, 2);

ALTER TABLE transactions
    ADD CONSTRAINT fk_transactions_matched_scheduled
    FOREIGN KEY (matched_scheduled_transaction_id) REFERENCES transactions(id) ON DELETE SET NULL;

ALTER TABLE transactions
    ADD CONSTRAINT ck_transactions_auto_match_signature
    CHECK ((auto_match_description IS NULL AND auto_match_amount IS NULL)
        OR (auto_match_description IS NOT NULL AND auto_match_amount IS NOT NULL));

CREATE INDEX idx_transactions_auto_match
    ON transactions(auto_match_description, auto_match_amount)
    WHERE scheduled = TRUE AND auto_match_description IS NOT NULL;

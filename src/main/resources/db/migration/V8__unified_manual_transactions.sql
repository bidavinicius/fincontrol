ALTER TABLE transactions
    ADD COLUMN scheduled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN recurrence VARCHAR(20) NOT NULL DEFAULT 'NONE',
    ADD COLUMN payment_method VARCHAR(20),
    ADD COLUMN credit_card_id UUID REFERENCES credit_cards(id);

UPDATE transactions
SET payment_method = CASE WHEN type = 'EXPENSE' THEN 'DEBIT' ELSE 'NONE' END;

ALTER TABLE transactions
    ALTER COLUMN payment_method SET NOT NULL,
    ADD CONSTRAINT chk_transactions_recurrence
        CHECK (recurrence IN ('NONE', 'MONTHLY', 'YEARLY')),
    ADD CONSTRAINT chk_transactions_payment_method
        CHECK (payment_method IN ('NONE', 'DEBIT', 'CREDIT')),
    ADD CONSTRAINT chk_transactions_scheduled_recurrence
        CHECK (scheduled OR recurrence = 'NONE'),
    ADD CONSTRAINT chk_transactions_income_payment
        CHECK (type = 'EXPENSE' OR (payment_method = 'NONE' AND credit_card_id IS NULL)),
    ADD CONSTRAINT chk_transactions_card_payment
        CHECK (credit_card_id IS NULL OR payment_method = 'CREDIT');

CREATE INDEX idx_transactions_schedule ON transactions(scheduled, occurred_on);
CREATE INDEX idx_transactions_credit_card ON transactions(credit_card_id);

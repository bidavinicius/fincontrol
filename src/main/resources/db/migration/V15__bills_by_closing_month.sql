-- Bills now count as an expense in the month they close. When the institution omits the closing date,
-- the synchronization estimates it from the bill's purchases and flags it here.
ALTER TABLE credit_card_bills
    ADD COLUMN closing_date_estimated BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_credit_card_bills_card_closing_date ON credit_card_bills(credit_card_id, closing_date);

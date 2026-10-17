-- Refunds and other credits are stored as negative amounts so a bill is the plain sum of its rows.
-- series_id groups the installments of one manually entered purchase.
ALTER TABLE credit_card_charges DROP CONSTRAINT credit_card_charges_amount_check;
ALTER TABLE credit_card_charges ADD CONSTRAINT credit_card_charges_amount_check CHECK (amount <> 0);
ALTER TABLE credit_card_charges ADD COLUMN series_id UUID;

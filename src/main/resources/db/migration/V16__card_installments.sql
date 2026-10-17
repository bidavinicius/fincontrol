-- Installment purchases: number/total reported by the institution, and rows inferred from earlier installments
-- when the institution does not list the upcoming ones.
ALTER TABLE credit_card_charges
    ADD COLUMN installment_number INTEGER,
    ADD COLUMN total_installments INTEGER,
    ADD COLUMN projected BOOLEAN NOT NULL DEFAULT FALSE;

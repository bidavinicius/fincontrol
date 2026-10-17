ALTER TABLE transactions ADD COLUMN recurrence_end_on DATE;

ALTER TABLE transactions
    ADD CONSTRAINT ck_transactions_recurrence_end
    CHECK (recurrence_end_on IS NULL OR recurrence_end_on >= occurred_on);

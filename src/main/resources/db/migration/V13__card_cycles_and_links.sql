ALTER TABLE credit_cards
    ADD COLUMN closing_day INTEGER,
    ADD COLUMN linked_imported_card_id UUID;

UPDATE credit_cards SET closing_day = 1 WHERE source = 'MANUAL';

ALTER TABLE credit_cards
    ADD CONSTRAINT ck_credit_cards_closing_day
        CHECK (closing_day IS NULL OR closing_day BETWEEN 1 AND 31),
    ADD CONSTRAINT fk_credit_cards_linked_imported
        FOREIGN KEY (linked_imported_card_id) REFERENCES credit_cards(id) ON DELETE SET NULL;

CREATE UNIQUE INDEX uk_credit_cards_linked_imported
    ON credit_cards(linked_imported_card_id)
    WHERE linked_imported_card_id IS NOT NULL;

ALTER TABLE transactions ADD COLUMN charged_on DATE;

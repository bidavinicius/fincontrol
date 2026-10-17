-- excluded: the user took this purchase out of the bill (kept across synchronizations).
ALTER TABLE credit_card_charges ADD COLUMN excluded BOOLEAN NOT NULL DEFAULT FALSE;

-- A manual purchase that looks like one later imported from Meu Pluggy, waiting for the user's decision.
CREATE TABLE card_charge_matches (
    id UUID PRIMARY KEY,
    manual_charge_id UUID NOT NULL REFERENCES credit_card_charges(id) ON DELETE CASCADE,
    imported_charge_id UUID NOT NULL REFERENCES credit_card_charges(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_card_charge_matches_pair UNIQUE (manual_charge_id, imported_charge_id)
);

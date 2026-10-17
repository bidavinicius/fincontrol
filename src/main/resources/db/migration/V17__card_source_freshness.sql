-- When the institution data behind a card was last refreshed in Meu Pluggy (item lastUpdatedAt).
ALTER TABLE credit_cards ADD COLUMN source_updated_at TIMESTAMPTZ;

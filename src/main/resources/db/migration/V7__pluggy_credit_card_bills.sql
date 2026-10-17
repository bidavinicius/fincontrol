create table credit_card_bills (
    id uuid primary key,
    credit_card_id uuid not null references credit_cards(id),
    external_id varchar(150) not null unique,
    due_date date not null,
    closing_date date,
    total_amount numeric(19,2) not null check (total_amount >= 0),
    synced_at timestamptz not null
);

create index idx_credit_card_bills_card_due_date on credit_card_bills(credit_card_id, due_date);

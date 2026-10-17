create table credit_cards (
    id uuid primary key,
    name varchar(100) not null,
    institution varchar(100) not null,
    credit_limit numeric(19,2) not null check (credit_limit >= 0),
    created_at timestamptz not null
);

create table credit_card_charges (
    id uuid primary key,
    credit_card_id uuid not null references credit_cards(id),
    description varchar(180) not null,
    amount numeric(19,2) not null check (amount > 0),
    charged_on date not null,
    created_at timestamptz not null
);
create index idx_credit_card_charges_date on credit_card_charges(charged_on);
create index idx_credit_card_charges_card on credit_card_charges(credit_card_id);

create table planned_entries (
    id uuid primary key,
    description varchar(180) not null,
    amount numeric(19,2) not null check (amount > 0),
    type varchar(20) not null check (type in ('INCOME', 'EXPENSE')),
    scheduled_on date not null,
    credit_card_id uuid references credit_cards(id),
    deduct_from_card_bill boolean not null default false,
    created_at timestamptz not null,
    check ((deduct_from_card_bill = false) or (credit_card_id is not null))
);
create index idx_planned_entries_date on planned_entries(scheduled_on);
create index idx_planned_entries_card on planned_entries(credit_card_id);

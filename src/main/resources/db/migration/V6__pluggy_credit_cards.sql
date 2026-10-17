alter table credit_cards
    add column source varchar(20) not null default 'MANUAL',
    add column external_id varchar(150),
    add column item_id varchar(150),
    add column current_bill numeric(19,2),
    add column available_credit_limit numeric(19,2),
    add column synced_at timestamptz;

create unique index uk_credit_cards_source_external_id
    on credit_cards(source, external_id) where external_id is not null;

alter table credit_card_charges
    add column source varchar(20) not null default 'MANUAL',
    add column external_id varchar(150),
    add column billed_on date;

update credit_card_charges set billed_on = charged_on where billed_on is null;
alter table credit_card_charges alter column billed_on set not null;

create unique index uk_credit_card_charges_source_external_id
    on credit_card_charges(source, external_id) where external_id is not null;
create index idx_credit_card_charges_billed_on on credit_card_charges(billed_on);

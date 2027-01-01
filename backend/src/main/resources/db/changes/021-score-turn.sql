--liquibase formatted sql

--changeset antova:021-score-turn
create table score_turn (
    id uuid primary key,
    company_id uuid not null references company (id),
    bid_id uuid not null references bid (id) on delete cascade,
    status varchar(20) not null,
    ai_mode varchar(10),
    failure_reason varchar(300),
    created_at timestamp with time zone not null,
    running boolean,
    message varchar(1000) not null,
    reply varchar(4000),
    proposed_field varchar(60),
    proposed_value numeric(18, 0),
    proposed_unit varchar(20),
    asked_requirement_id uuid,
    asked_field varchar(60),
    constraint score_turn_one_running unique (bid_id, running)
);
create index score_turn_by_company_bid on score_turn (company_id, bid_id, created_at);

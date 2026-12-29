--liquibase formatted sql

--changeset antova:001-company
create table company (
    id uuid primary key,
    name varchar(200) not null
);

--changeset antova:001-app-user
create table app_user (
    id uuid primary key,
    company_id uuid not null references company (id),
    full_name varchar(100) not null,
    email varchar(254) not null unique,
    password_hash varchar(100) not null
);

--changeset antova:001-tender
create table tender (
    id uuid primary key,
    code varchar(30) not null unique,
    name varchar(500) not null,
    investor varchar(300) not null,
    category varchar(50) not null,
    province varchar(100) not null,
    estimated_price numeric(18, 0) not null,
    closing_at timestamp with time zone not null
);
create index tender_closing_at on tender (closing_at, id);

--changeset antova:001-extraction
create table extraction (
    id uuid primary key,
    company_id uuid not null references company (id),
    tender_id uuid not null references tender (id),
    status varchar(20) not null,
    created_at timestamp with time zone not null
);
create index extraction_by_company_tender on extraction (company_id, tender_id, created_at);

--changeset antova:001-requirement
create table requirement (
    id uuid primary key,
    extraction_id uuid not null references extraction (id),
    name varchar(300) not null,
    condition_text varchar(1000) not null,
    page_number integer not null,
    quote varchar(2000) not null,
    severity varchar(50) not null
);
create index requirement_by_extraction on requirement (extraction_id);

--changeset antova:001-ai-schema dbms:postgresql
--comment Vùng riêng của FastAPI: đoạn văn và vector. Backend không đọc ghi ở đây.
create schema ai;
create extension if not exists vector with schema ai;

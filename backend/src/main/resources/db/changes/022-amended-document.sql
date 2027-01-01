--liquibase formatted sql

--changeset antova:022-amended-document
alter table extraction add column source_content varchar(400000);
alter table extraction add column changes varchar(40000);

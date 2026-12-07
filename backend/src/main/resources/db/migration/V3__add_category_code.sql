-- Business codes for categories, so the API uses the same stable, readable identifiers as cost centers
-- (database ids differ between environments; codes do not).
alter table category add column code varchar(20);

update category set code = 'IT' where id = 1;
update category set code = 'SOFTWARE' where id = 2;
update category set code = 'FACILITIES' where id = 3;
update category set code = 'FLEET' where id = 4;

alter table category alter column code set not null;
alter table category add constraint uq_category_code unique (code);

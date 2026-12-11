-- The optimistic-lock version column never protected the approval flow: decisions lock the
-- application row (SELECT ... FOR UPDATE), and nothing else updates it. See the README.
alter table investment_application drop column version;

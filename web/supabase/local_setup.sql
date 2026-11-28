-- Mimics the Supabase roles and default grants in a plain local Postgres, for test.sql only.
-- Not needed (and not to be run) in a real Supabase project.
create role anon nologin;
create role authenticated nologin;
grant usage on schema public to anon, authenticated;
alter default privileges in schema public grant all on tables to anon, authenticated;
alter default privileges in schema public grant all on sequences to anon, authenticated;
alter default privileges in schema public grant all on functions to anon, authenticated;

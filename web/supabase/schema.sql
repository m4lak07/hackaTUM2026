-- Veila helper sign-up: database schema.
-- Paste the whole file into the Supabase SQL editor and run it. It is safe to run again.
--
-- Security model:
--   * helpers is private. Anonymous visitors (role anon) may only INSERT a pending row for a region
--     that is accepting sign-ups, with consent. They cannot SELECT, UPDATE or DELETE anything.
--   * public_helpers(region) is kept for the team's own use but is not callable from the API.
--   * You verify by hand in the dashboard (Table Editor -> helpers -> status = verified/rejected).
--   * The website only ever uses the anon key. Never put the service_role key in the website.
--
-- Enabling another city later (two small changes):
--   1. here:            update public.helper_regions set accepting = true where code = 'NL';
--   2. web/src/regions.ts: set enabled: true for that region.

-- ---------------------------------------------------------------------------
-- Regions
-- ---------------------------------------------------------------------------
create table if not exists public.helper_regions (
  code      text primary key check (code ~ '^[A-Z]{2}(-[A-Z]{2})?$'),
  city      text not null,
  accepting boolean not null default false
);

insert into public.helper_regions (code, city, accepting) values
  ('DE',    'Munich',    true),
  ('NL',    'Amsterdam', false),
  ('IN',    'Mumbai',    true),
  ('KR',    'Seoul',     false),
  ('US-IL', 'Chicago',   false)
on conflict (code) do nothing;

alter table public.helper_regions enable row level security;
revoke all on public.helper_regions from public, anon, authenticated;

-- Used by the insert policy. Security definer so anon needs no read access to helper_regions.
create or replace function public.helper_region_accepting(p_code text)
returns boolean
language sql stable security definer set search_path = ''
as $$
  select coalesce((select r.accepting from public.helper_regions r where r.code = p_code), false)
$$;

-- ---------------------------------------------------------------------------
-- Helpers
-- ---------------------------------------------------------------------------

-- true when every item is non-blank and at most max_len characters long
create or replace function public.helper_text_items_ok(items text[], max_len int)
returns boolean
language sql immutable set search_path = ''
as $$
  select coalesce(bool_and(char_length(btrim(x)) between 1 and max_len), false)
  from unnest(items) as x
$$;

create table if not exists public.helpers (
  id                    uuid primary key default gen_random_uuid(),
  created_at            timestamptz not null default now(),
  status                text not null default 'pending'
                          check (status in ('pending', 'verified', 'rejected')),
  verified_at           timestamptz,
  region                text not null references public.helper_regions (code),
  full_name             text not null check (char_length(btrim(full_name)) between 2 and 120),
  firm                  text check (firm is null or char_length(firm) <= 160),
  email                 text not null check (
                          char_length(email) <= 254
                          and email ~* '^[^@[:space:]]+@[^@[:space:]]+\.[^@[:space:]]+$'),
  phone                 text not null check (
                          char_length(phone) between 5 and 40
                          and phone ~ '^[0-9 +()./-]+$'),
  registration_number   text not null check (char_length(btrim(registration_number)) between 2 and 60),
  registering_authority text not null check (char_length(btrim(registering_authority)) between 2 and 160),
  -- must match AREAS_OF_LAW in web/src/form.ts
  areas_of_law          text[] not null check (
                          cardinality(areas_of_law) between 1 and 8
                          and areas_of_law <@ array['family', 'criminal', 'protection_orders',
                            'immigration', 'tenancy', 'employment', 'social_benefits', 'victim_support']),
  pro_bono              boolean not null,
  languages             text[] not null check (
                          cardinality(languages) between 1 and 10
                          and public.helper_text_items_ok(languages, 40)),
  consent_publish       boolean not null check (consent_publish),
  privacy_accepted      boolean not null check (privacy_accepted)
);

-- Spam protection 1: one entry per email and per registration.
create unique index if not exists helpers_email_unique
  on public.helpers (lower(email));
create unique index if not exists helpers_registration_unique
  on public.helpers (lower(btrim(registering_authority)), lower(btrim(registration_number)));

-- Spam protection 2: rate limits for anonymous inserts, plus server-set fields.
-- Counting needs to see all rows, so it is a separate security definer function; the trigger itself
-- runs as the inserting role so that current_user really is anon.
create or replace function public.helper_signup_limit_reached()
returns text
language sql stable security definer set search_path = ''
as $$
  select case
    when (select count(*) from public.helpers h
          where h.created_at > now() - interval '10 minutes') >= 20
      then 'too many sign-ups in the last 10 minutes, try again later'
    when (select count(*) from public.helpers h where h.status = 'pending') >= 200
      then 'too many sign-ups waiting for verification, try again later'
  end
$$;

create or replace function public.helpers_before_insert()
returns trigger
language plpgsql set search_path = ''
as $$
declare
  limit_reason text;
begin
  if current_user in ('anon', 'authenticated') then
    new.status      := 'pending';
    new.verified_at := null;
    new.created_at  := now();
    new.id          := gen_random_uuid();
    limit_reason := public.helper_signup_limit_reached();
    if limit_reason is not null then
      raise exception 'rate limit: %', limit_reason using errcode = 'P0001';
    end if;
  end if;
  return new;
end
$$;

drop trigger if exists helpers_before_insert on public.helpers;
create trigger helpers_before_insert
  before insert on public.helpers
  for each row execute function public.helpers_before_insert();

-- Convenience for you in the dashboard: verified_at is filled when you set status = verified.
create or replace function public.helpers_before_update()
returns trigger
language plpgsql set search_path = ''
as $$
begin
  if new.status = 'verified' and old.status is distinct from 'verified' then
    new.verified_at := now();
  elsif new.status <> 'verified' then
    new.verified_at := null;
  end if;
  return new;
end
$$;

drop trigger if exists helpers_before_update on public.helpers;
create trigger helpers_before_update
  before update on public.helpers
  for each row execute function public.helpers_before_update();

-- ---------------------------------------------------------------------------
-- Permissions and Row Level Security
-- ---------------------------------------------------------------------------
alter table public.helpers enable row level security;

-- Supabase grants anon/authenticated everything on new tables by default; take it all back.
revoke all on public.helpers from public, anon, authenticated;

-- anon may insert only the form columns (not id, status, verified_at, created_at).
grant insert (region, full_name, firm, email, phone, registration_number, registering_authority,
              areas_of_law, pro_bono, languages, consent_publish, privacy_accepted)
  on public.helpers to anon;

drop policy if exists helpers_anon_insert on public.helpers;
create policy helpers_anon_insert on public.helpers
  for insert to anon
  with check (
    status = 'pending'
    and verified_at is null
    and consent_publish
    and privacy_accepted
    and public.helper_region_accepting(region)
  );
-- No SELECT, UPDATE or DELETE policies: with RLS on, anon can do none of those.

-- ---------------------------------------------------------------------------
-- Public read: verified + consenting helpers, public fields only
-- (never status, registration number, ids or timestamps)
-- ---------------------------------------------------------------------------
create or replace function public.public_helpers(p_region text)
returns table (
  region                text,
  full_name             text,
  firm                  text,
  email                 text,
  phone                 text,
  registering_authority text,
  areas_of_law          text[],
  pro_bono              boolean,
  languages             text[]
)
language sql stable security definer set search_path = ''
as $$
  select h.region, h.full_name, h.firm, h.email, h.phone, h.registering_authority,
         h.areas_of_law, h.pro_bono, h.languages
  from public.helpers h
  where h.region = p_region
    and h.status = 'verified'
    and h.consent_publish
  order by h.full_name
$$;

-- Functions are executable by everyone by default; be explicit.
revoke all on function public.helper_region_accepting(text) from public, anon, authenticated;
revoke all on function public.helper_text_items_ok(text[], int) from public, anon, authenticated;
revoke all on function public.helpers_before_insert() from public, anon, authenticated;
revoke all on function public.helper_signup_limit_reached() from public, anon, authenticated;
revoke all on function public.helpers_before_update() from public, anon, authenticated;
revoke all on function public.public_helpers(text) from public, anon, authenticated;
-- The insert policy, check constraints and insert trigger run as the inserting role, so anon needs these.
grant execute on function public.helper_signup_limit_reached() to anon;
grant execute on function public.helper_region_accepting(text) to anon;
grant execute on function public.helper_text_items_ok(text[], int) to anon;
-- public_helpers is not granted to anyone: the app never shows lawyers to users
-- (see revoke_public_helpers.sql for existing projects).

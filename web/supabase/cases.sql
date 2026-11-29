-- Veila legal-advice cases: encrypted cases from the app, read and answered by one demo lawyer.
-- Run in the Supabase SQL editor after schema.sql. Safe to run again.
--
-- What the database ever holds: ciphertext only. The app encrypts each case with the lawyer's
-- public key (LegalAdviceEnvelope in the app); the private key lives only in the lawyer's browser.
-- The reply is encrypted with a key that only the app and the case's ciphertext contain.
--
-- Who can do what:
--   anon (the app, publishable key): no table access at all. Only three functions:
--     lawyer_public_key()  -> the current public key to encrypt for
--     submit_case(...)      -> stores an encrypted case, returns its case code
--     get_reply(code, secret) -> the encrypted reply, only with the case's secret
--   authenticated + listed in public.lawyers: read cases encrypted for their own key, write the
--     reply column only, publish their own public key.
--   any other signed-in account: nothing.
--
-- One-off setup (by you, in the dashboard / SQL editor):
--   1. Authentication: create the lawyer account, turn "Allow new users to sign up" off.
--   2. insert into public.lawyers (user_id) values ('<the lawyer account user id>');

-- ---------------------------------------------------------------------------
-- Tables
-- ---------------------------------------------------------------------------
create table if not exists public.lawyers (
  user_id    uuid primary key references auth.users (id) on delete cascade,
  created_at timestamptz not null default now()
);

create table if not exists public.lawyer_keys (
  id         uuid primary key default gen_random_uuid(),
  lawyer_id  uuid not null references public.lawyers (user_id) on delete cascade,
  -- RSA-2048 public key, base64 X.509 SubjectPublicKeyInfo
  spki       text not null check (char_length(spki) between 300 and 1000 and spki ~ '^[A-Za-z0-9+/=]+$'),
  created_at timestamptz not null default now()
);

create table if not exists public.cases (
  id               uuid primary key default gen_random_uuid(),
  case_code        text not null unique check (case_code ~ '^VC-[0-9A-F]{4}-[0-9A-F]{4}$'),
  key_id           uuid not null references public.lawyer_keys (id),
  ciphertext       text not null check (char_length(ciphertext) between 40 and 400000 and ciphertext ~ '^[A-Za-z0-9+/=]+$'),
  wrapped_key      text not null check (char_length(wrapped_key) between 300 and 700 and wrapped_key ~ '^[A-Za-z0-9+/=]+$'),
  -- sha-256 (hex) of the app's random per-case secret; the secret itself is never stored
  secret_hash      text not null check (secret_hash ~ '^[0-9a-f]{64}$'),
  created_at       timestamptz not null default now(),
  reply_ciphertext text check (reply_ciphertext is null or (char_length(reply_ciphertext) between 40 and 100000
                                                             and reply_ciphertext ~ '^[A-Za-z0-9+/=]+$')),
  replied_at       timestamptz,
  replied_by       uuid
);

alter table public.lawyers enable row level security;
alter table public.lawyer_keys enable row level security;
alter table public.cases enable row level security;

revoke all on public.lawyers, public.lawyer_keys, public.cases from public, anon, authenticated;

-- ---------------------------------------------------------------------------
-- Helpers
-- ---------------------------------------------------------------------------
create or replace function public.is_lawyer()
returns boolean
language sql stable security definer set search_path = ''
as $$
  select exists (select 1 from public.lawyers l where l.user_id = auth.uid())
$$;

create or replace function public.owns_key(p_key_id uuid)
returns boolean
language sql stable security definer set search_path = ''
as $$
  select exists (select 1 from public.lawyer_keys k where k.id = p_key_id and k.lawyer_id = auth.uid())
$$;

-- ---------------------------------------------------------------------------
-- Lawyer access (authenticated + listed in lawyers)
-- ---------------------------------------------------------------------------
grant select (id, lawyer_id, spki, created_at) on public.lawyer_keys to authenticated;
grant insert (lawyer_id, spki) on public.lawyer_keys to authenticated;

drop policy if exists lawyer_keys_own_select on public.lawyer_keys;
create policy lawyer_keys_own_select on public.lawyer_keys
  for select to authenticated using (lawyer_id = auth.uid() and public.is_lawyer());
drop policy if exists lawyer_keys_own_insert on public.lawyer_keys;
create policy lawyer_keys_own_insert on public.lawyer_keys
  for insert to authenticated with check (lawyer_id = auth.uid() and public.is_lawyer());

-- Cases: read without the secret hash, write only the reply.
grant select (id, case_code, key_id, ciphertext, wrapped_key, created_at, reply_ciphertext, replied_at)
  on public.cases to authenticated;
grant update (reply_ciphertext) on public.cases to authenticated;

drop policy if exists cases_lawyer_select on public.cases;
create policy cases_lawyer_select on public.cases
  for select to authenticated using (public.is_lawyer() and public.owns_key(key_id));
drop policy if exists cases_lawyer_reply on public.cases;
create policy cases_lawyer_reply on public.cases
  for update to authenticated
  using (public.is_lawyer() and public.owns_key(key_id))
  with check (public.is_lawyer() and public.owns_key(key_id));

create or replace function public.cases_before_reply()
returns trigger
language plpgsql set search_path = ''
as $$
begin
  new.replied_at := case when new.reply_ciphertext is null then null else now() end;
  new.replied_by := case when new.reply_ciphertext is null then null else auth.uid() end;
  return new;
end
$$;
drop trigger if exists cases_before_reply on public.cases;
create trigger cases_before_reply
  before update of reply_ciphertext on public.cases
  for each row execute function public.cases_before_reply();

-- ---------------------------------------------------------------------------
-- App access (anon): three functions, no tables
-- ---------------------------------------------------------------------------
create or replace function public.lawyer_public_key()
returns table (key_id uuid, spki text)
language sql stable security definer set search_path = ''
as $$
  select k.id, k.spki from public.lawyer_keys k
  join public.lawyers l on l.user_id = k.lawyer_id
  order by k.created_at desc
  limit 1
$$;

create or replace function public.submit_case(p_ciphertext text, p_wrapped_key text, p_key_id uuid, p_secret_hash text)
returns text
language plpgsql volatile security definer set search_path = ''
as $$
declare
  v_code text;
  v_hex  text;
begin
  if not exists (select 1 from public.lawyer_keys k where k.id = p_key_id) then
    raise exception 'unknown key' using errcode = 'P0001';
  end if;
  if (select count(*) from public.cases c where c.created_at > now() - interval '10 minutes') >= 20 then
    raise exception 'rate limit: too many cases right now, try again later' using errcode = 'P0001';
  end if;
  if (select count(*) from public.cases c where c.reply_ciphertext is null) >= 200 then
    raise exception 'rate limit: too many open cases' using errcode = 'P0001';
  end if;
  loop
    v_hex := upper(replace(gen_random_uuid()::text, '-', ''));
    v_code := 'VC-' || substr(v_hex, 1, 4) || '-' || substr(v_hex, 13, 4);
    exit when not exists (select 1 from public.cases c where c.case_code = v_code);
  end loop;
  insert into public.cases (case_code, key_id, ciphertext, wrapped_key, secret_hash)
  values (v_code, p_key_id, p_ciphertext, p_wrapped_key, lower(p_secret_hash));
  return v_code;
end
$$;

-- Same empty answer for an unknown code, a wrong secret and "no reply yet".
create or replace function public.get_reply(p_case_code text, p_secret text)
returns table (reply_ciphertext text, replied_at timestamptz)
language sql stable security definer set search_path = ''
as $$
  select c.reply_ciphertext, c.replied_at
  from public.cases c
  where c.case_code = upper(p_case_code)
    and c.secret_hash = encode(sha256(convert_to(coalesce(p_secret, ''), 'UTF8')), 'hex')
    and c.reply_ciphertext is not null
$$;

-- ---------------------------------------------------------------------------
-- Function grants: explicit, minimal
-- ---------------------------------------------------------------------------
revoke all on function public.is_lawyer() from public, anon, authenticated;
revoke all on function public.owns_key(uuid) from public, anon, authenticated;
revoke all on function public.cases_before_reply() from public, anon, authenticated;
revoke all on function public.lawyer_public_key() from public, anon, authenticated;
revoke all on function public.submit_case(text, text, uuid, text) from public, anon, authenticated;
revoke all on function public.get_reply(text, text) from public, anon, authenticated;
-- used inside RLS policies, which run as the signed-in user
grant execute on function public.is_lawyer() to authenticated;
grant execute on function public.owns_key(uuid) to authenticated;
-- the app
grant execute on function public.lawyer_public_key() to anon;
grant execute on function public.submit_case(text, text, uuid, text) to anon;
grant execute on function public.get_reply(text, text) to anon;

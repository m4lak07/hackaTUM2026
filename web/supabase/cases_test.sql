-- Security tests for cases.sql with fake data. Throwaway local database only (run_local_tests.sh).
\set ON_ERROR_STOP on
\o /dev/null

create function pg_temp.expect_fail(label text, q text) returns void language plpgsql as $$
declare failed boolean := false;
begin
  begin execute q; exception when others then
    failed := true; raise notice 'PASS  %  (blocked: %)', label, sqlerrm;
  end;
  if not failed then raise exception 'FAIL  % was allowed', label; end if;
end $$;
create function pg_temp.expect_true(label text, ok boolean) returns void language plpgsql as $$
begin
  if ok is not true then raise exception 'FAIL  %', label; end if;
  raise notice 'PASS  %', label;
end $$;
create function pg_temp.rows_changed(q text) returns int language plpgsql as $$
declare n int; begin execute q; get diagnostics n = row_count; return n; end $$;
-- act as a signed-in user (what Supabase does from the user's JWT)
create function pg_temp.as_user(uid text) returns void language sql as $$
  select set_config('request.jwt.claim.sub', uid, false); $$;

-- fake accounts: lawyer, a second lawyer, and an ordinary other account
insert into auth.users (id, email) values
  ('11111111-1111-1111-1111-111111111111', 'lawyer@example.invalid'),
  ('22222222-2222-2222-2222-222222222222', 'lawyer2@example.invalid'),
  ('33333333-3333-3333-3333-333333333333', 'other@example.invalid');
insert into public.lawyers (user_id) values
  ('11111111-1111-1111-1111-111111111111'), ('22222222-2222-2222-2222-222222222222');

create temp table t (k text primary key, v text);
grant all on t to anon, authenticated;

-- ---------------------------------------------------------------- keys
set role authenticated;
select pg_temp.as_user('33333333-3333-3333-3333-333333333333');
select pg_temp.expect_fail('a non-lawyer account cannot publish a key',
  format('insert into public.lawyer_keys (lawyer_id, spki) values (%L, %L)', '33333333-3333-3333-3333-333333333333', repeat('M', 392)));
select pg_temp.as_user('11111111-1111-1111-1111-111111111111');
select pg_temp.expect_fail('a lawyer cannot publish a key for another lawyer',
  format('insert into public.lawyer_keys (lawyer_id, spki) values (%L, %L)', '22222222-2222-2222-2222-222222222222', repeat('M', 392)));
insert into public.lawyer_keys (lawyer_id, spki) values ('11111111-1111-1111-1111-111111111111', repeat('M', 392));
select pg_temp.expect_true('the lawyer can publish their own key', true);
reset role;
insert into t select 'key1', id::text from public.lawyer_keys where lawyer_id = '11111111-1111-1111-1111-111111111111';

-- ---------------------------------------------------------------- app (anon)
set role anon;
select pg_temp.as_user('');
select pg_temp.expect_true('anon gets the lawyer public key',
  (select key_id::text = (select v from t where k = 'key1') from public.lawyer_public_key()));
insert into t values ('case1', public.submit_case(repeat('QUJD', 20), repeat('A', 344), (select v from t where k = 'key1')::uuid,
  encode(sha256('secret-one'::bytea), 'hex')));
select pg_temp.expect_true('anon can submit an encrypted case and gets a case code',
  (select v ~ '^VC-[0-9A-F]{4}-[0-9A-F]{4}$' from t where k = 'case1'));
insert into t values ('case2', public.submit_case(repeat('REVG', 20), repeat('B', 344), (select v from t where k = 'key1')::uuid,
  encode(sha256('secret-two'::bytea), 'hex')));
select pg_temp.expect_fail('anon cannot read cases', 'select * from public.cases');
select pg_temp.expect_fail('anon cannot read lawyer keys', 'select * from public.lawyer_keys');
select pg_temp.expect_fail('anon cannot read the lawyers list', 'select * from public.lawyers');
select pg_temp.expect_fail('anon cannot insert into cases directly',
  'insert into public.cases (case_code, key_id, ciphertext, wrapped_key, secret_hash) values (''VC-0000-0000'', gen_random_uuid(), ''x'', ''x'', ''x'')');
select pg_temp.expect_fail('anon cannot write a reply',
  'update public.cases set reply_ciphertext = repeat(''QUJD'', 20)');
select pg_temp.expect_fail('anon cannot delete cases', 'delete from public.cases');
select pg_temp.expect_fail('submit_case rejects an unknown key',
  format('select public.submit_case(%L, %L, gen_random_uuid(), %L)', repeat('QUJD', 20), repeat('A', 344), repeat('a', 64)));
select pg_temp.expect_fail('submit_case rejects a malformed secret hash',
  format('select public.submit_case(%L, %L, %L, ''nothex'')', repeat('QUJD', 20), repeat('A', 344), (select v from t where k = 'key1')));
select pg_temp.expect_fail('submit_case rejects non-base64 ciphertext',
  format('select public.submit_case(%L, %L, %L, %L)', 'plain text, not encrypted <script>', repeat('A', 344), (select v from t where k = 'key1'), repeat('a', 64)));
select pg_temp.expect_fail('anon cannot call is_lawyer', 'select public.is_lawyer()');
select pg_temp.expect_true('no reply yet: get_reply returns nothing',
  (select count(*) = 0 from public.get_reply((select v from t where k = 'case1'), 'secret-one')));
reset role;

-- ---------------------------------------------------------------- other accounts
set role authenticated;
select pg_temp.as_user('33333333-3333-3333-3333-333333333333');
select pg_temp.expect_true('a non-lawyer account sees no cases', (select count(*) = 0 from public.cases));
select pg_temp.expect_true('a non-lawyer account cannot reply (no rows changed)',
  pg_temp.rows_changed('update public.cases set reply_ciphertext = repeat(''QUJD'', 20)') = 0);
select pg_temp.expect_true('a non-lawyer account sees no lawyer keys', (select count(*) = 0 from public.lawyer_keys));
select pg_temp.as_user('22222222-2222-2222-2222-222222222222');
select pg_temp.expect_true('a different lawyer sees no cases encrypted for someone else', (select count(*) = 0 from public.cases));
select pg_temp.expect_true('a different lawyer cannot reply to them',
  pg_temp.rows_changed('update public.cases set reply_ciphertext = repeat(''QUJD'', 20)') = 0);

-- ---------------------------------------------------------------- the lawyer
select pg_temp.as_user('11111111-1111-1111-1111-111111111111');
select pg_temp.expect_true('the lawyer sees both cases', (select count(*) = 2 from public.cases));
select pg_temp.expect_fail('the lawyer cannot read the reply secret hash', 'select secret_hash from public.cases');
select pg_temp.expect_fail('the lawyer cannot change the case content',
  'update public.cases set ciphertext = repeat(''WFla'', 20)');
select pg_temp.expect_fail('the lawyer cannot delete cases', 'delete from public.cases');
select pg_temp.expect_fail('the lawyer cannot insert cases',
  'insert into public.cases (case_code, key_id, ciphertext, wrapped_key, secret_hash) values (''VC-0000-0000'', gen_random_uuid(), ''x'', ''x'', ''x'')');
update public.cases set reply_ciphertext = repeat('UkVQ', 20) where case_code = (select v from t where k = 'case1');
select pg_temp.expect_true('the lawyer can reply, and replied_at is set',
  (select replied_at is not null from public.cases where case_code = (select v from t where k = 'case1')));
reset role;

-- ---------------------------------------------------------------- app fetches the reply
set role anon;
select pg_temp.as_user('');
select pg_temp.expect_true('get_reply returns the reply with the right secret',
  (select reply_ciphertext = repeat('UkVQ', 20) from public.get_reply((select v from t where k = 'case1'), 'secret-one')));
select pg_temp.expect_true('get_reply accepts a lower-case case code',
  (select count(*) = 1 from public.get_reply(lower((select v from t where k = 'case1')), 'secret-one')));
select pg_temp.expect_true('get_reply returns nothing with a wrong secret',
  (select count(*) = 0 from public.get_reply((select v from t where k = 'case1'), 'secret-two')));
select pg_temp.expect_true('another case''s secret does not unlock this reply',
  (select count(*) = 0 from public.get_reply((select v from t where k = 'case1'), 'secret-two')));
select pg_temp.expect_true('an unknown case code returns nothing',
  (select count(*) = 0 from public.get_reply('VC-0000-0000', 'secret-one')));
select pg_temp.expect_true('the unanswered case still has no reply',
  (select count(*) = 0 from public.get_reply((select v from t where k = 'case2'), 'secret-two')));
reset role;

-- ---------------------------------------------------------------- stored data
select pg_temp.expect_true('the database stores the hash, not the secret',
  (select bool_and(secret_hash ~ '^[0-9a-f]{64}$' and secret_hash <> 'secret-one') from public.cases));

\echo 'ALL CASES TESTS PASSED'

-- Security tests for schema.sql, with obviously fake data. For a throwaway local database only
-- (see web/README.md); do NOT run this in your real Supabase project.
-- Every check prints PASS; the first failure stops the script with FAIL.
\set ON_ERROR_STOP on
\o /dev/null

create function pg_temp.expect_fail(label text, q text) returns void language plpgsql as $$
declare failed boolean := false;
begin
  begin
    execute q;
  exception when others then
    failed := true;
    raise notice 'PASS  %  (blocked: %)', label, sqlerrm;
  end;
  if not failed then raise exception 'FAIL  % was allowed', label; end if;
end $$;

create function pg_temp.expect_true(label text, ok boolean) returns void language plpgsql as $$
begin
  if ok is not true then raise exception 'FAIL  %', label; end if;
  raise notice 'PASS  %', label;
end $$;

-- a valid fake Munich row as an INSERT statement, with overrides
create function pg_temp.row_sql(email text, extra_cols text default '', extra_vals text default '',
                                region text default 'DE', consent text default 'true',
                                full_name text default 'Test Person') returns text
language sql as $$
  select format(
    'insert into public.helpers (region, full_name, firm, email, phone, registration_number,
       registering_authority, areas_of_law, pro_bono, languages, consent_publish, privacy_accepted %s)
     values (%L, %L, ''Fake Firm'', %L, ''+49 000 0000000'', %L, ''Fake Bar Association'',
       array[''family''], true, array[''English''], %s, true %s)',
    extra_cols, region, full_name, email, 'REG-' || md5(email), consent, extra_vals)
$$;

-- ------------------------------------------------------------------ as anon
set role anon;

do $$ begin
  execute pg_temp.row_sql('valid@example.invalid');
  raise notice 'PASS  anon can submit a valid pending Munich entry';
  execute pg_temp.row_sql('mumbai@example.invalid', region => 'IN');
  raise notice 'PASS  anon can submit a valid pending Mumbai entry';
end $$;

select pg_temp.expect_fail('anon cannot read the helpers table',
  'select * from public.helpers');
select pg_temp.expect_fail('anon cannot read helper_regions',
  'select * from public.helper_regions');
select pg_temp.expect_fail('anon cannot call public_helpers (no lawyer directory in the API)',
  'select * from public.public_helpers(''DE'')');
select pg_temp.expect_fail('anon cannot insert status = verified',
  pg_temp.row_sql('verified@example.invalid', ', status', ', ''verified'''));
select pg_temp.expect_fail('anon cannot set verified_at',
  pg_temp.row_sql('verifiedat@example.invalid', ', verified_at', ', now()'));
select pg_temp.expect_fail('anon cannot choose its own id',
  pg_temp.row_sql('id@example.invalid', ', id', ', gen_random_uuid()'));
select pg_temp.expect_fail('anon cannot update an entry to verified',
  'update public.helpers set status = ''verified''');
select pg_temp.expect_fail('anon cannot delete',
  'delete from public.helpers');
select pg_temp.expect_fail('anon cannot submit Amsterdam (NL)',
  pg_temp.row_sql('nl@example.invalid', region => 'NL'));
select pg_temp.expect_fail('anon cannot submit Seoul (KR)',
  pg_temp.row_sql('kr@example.invalid', region => 'KR'));
select pg_temp.expect_fail('anon cannot submit Chicago (US-IL)',
  pg_temp.row_sql('us@example.invalid', region => 'US-IL'));
select pg_temp.expect_fail('anon cannot submit an unknown region',
  pg_temp.row_sql('xx@example.invalid', region => 'XX'));
select pg_temp.expect_fail('anon cannot submit without consent',
  pg_temp.row_sql('noconsent@example.invalid', consent => 'false'));
select pg_temp.expect_fail('over-long name is rejected',
  pg_temp.row_sql('long@example.invalid', full_name => repeat('x', 121)));
select pg_temp.expect_fail('bad email is rejected',
  pg_temp.row_sql('not-an-email'));
select pg_temp.expect_fail('duplicate email is rejected',
  pg_temp.row_sql('VALID@example.invalid'));
select pg_temp.expect_fail('unknown area of law is rejected',
  replace(pg_temp.row_sql('area@example.invalid'), 'array[''family'']', 'array[''tax'']'));
select pg_temp.expect_fail('anon cannot open sign-ups for another city',
  'update public.helper_regions set accepting = true');
reset role;

-- ------------------------------------------------- admin verifies one entry
update public.helpers set status = 'verified' where email = 'valid@example.invalid';
select pg_temp.expect_true('verified_at is filled when you verify',
  (select verified_at is not null from public.helpers where email = 'valid@example.invalid'));

set role anon;
select pg_temp.expect_fail('anon still cannot call public_helpers after a verification',
  'select * from public.public_helpers(''DE'')');
reset role;
-- the function itself is kept for the team (run as admin):
select pg_temp.expect_true('public_helpers (admin) shows the verified entry',
  (select count(*) = 1 from public.public_helpers('DE')));
select pg_temp.expect_true('public_helpers hides registration number, status, id, timestamps',
  (select not (to_jsonb(p) ?| array['registration_number', 'status', 'id', 'created_at', 'verified_at'])
   from public.public_helpers('DE') p));
select pg_temp.expect_true('public_helpers returns nothing for other regions',
  (select count(*) = 0 from public.public_helpers('NL')));
select pg_temp.expect_true('the pending Mumbai entry is not in public_helpers',
  (select count(*) = 0 from public.public_helpers('IN')));

-- --------------------------------------------------------- rate limits
set role anon;
do $$ begin
  for i in 1..18 loop  -- 2 rows so far; 18 more makes 20 in the window
    execute pg_temp.row_sql('burst' || i || '@example.invalid');
  end loop;
end $$;
reset role;
select pg_temp.expect_true('20 sign-ups in 10 minutes are accepted', (select count(*) = 20 from public.helpers where created_at > now() - interval '10 minutes'));
set role anon;
select pg_temp.expect_fail('the 21st sign-up within 10 minutes is rejected',
  pg_temp.row_sql('burst21@example.invalid'));
reset role;

-- pending cap: move the burst out of the window, then fill up to 200 pending as admin
update public.helpers set created_at = now() - interval '1 hour';
insert into public.helpers (region, full_name, email, phone, registration_number, registering_authority,
  areas_of_law, pro_bono, languages, consent_publish, privacy_accepted, created_at)
select 'DE', 'Bulk Person', 'bulk' || g || '@example.invalid', '+49 000 0000000', 'BULK-' || g,
  'Fake Bar Association', array['family'], false, array['German'], true, true, now() - interval '1 hour'
from generate_series(1, 200 - (select count(*) from public.helpers where status = 'pending')) g;
set role anon;
select pg_temp.expect_fail('no new sign-ups while 200 are pending',
  pg_temp.row_sql('overcap@example.invalid'));
reset role;

\echo 'ALL TESTS PASSED'

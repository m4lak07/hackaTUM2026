-- Removes the lawyer directory from the public API: the app never shows lawyers to users.
-- Run once in the Supabase SQL editor. Keeps the function and the helpers table.
revoke all on function public.public_helpers(text) from public, anon, authenticated;

-- Check: should list no anon / authenticated rows.
select grantee, privilege_type
from information_schema.routine_privileges
where routine_schema = 'public' and routine_name = 'public_helpers';

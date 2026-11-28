-- Opens helper sign-ups for Mumbai. Run once in the Supabase SQL editor.
update public.helper_regions set accepting = true where code = 'IN';

-- Check: DE and IN should say true, the other three false.
select code, city, accepting from public.helper_regions order by code;

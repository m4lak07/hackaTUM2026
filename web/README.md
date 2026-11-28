# Veila helper sign-up

A small website where lawyers sign up to be listed as contacts in the Veila app.
Vite + TypeScript, data in Supabase. Munich and Mumbai accept sign-ups; Amsterdam, Seoul and Chicago
are shown as "Coming soon".

## Setup

1. In the Supabase dashboard, open **SQL Editor**, paste all of `supabase/schema.sql` and run it.
   It is safe to run again after changes.
2. Copy `.env.example` to `.env.local` (git ignores it) and fill in the project URL and the
   **publishable** key (Project Settings → API Keys). Never use a secret / service_role key here;
   the site refuses to start with one.
3. `npm install`, then `npm run dev` and open the printed URL.

## Verifying sign-ups

Supabase dashboard → **Table Editor** → `helpers`. New rows have `status = pending`.
Check the registration with the registering authority, then set `status` to `verified` or
`rejected`. `verified_at` fills in automatically. Only verified rows whose owner consented are
returned by `public_helpers(region)`, and only the public fields (no registration number).

## Opening another city

1. `src/regions.ts`: set `enabled: true` for the region and check its wording (registration
   label, authority example, languages).
2. Supabase SQL editor: `update public.helper_regions set accepting = true where code = 'NL';`

## Security model

- `helpers` has Row Level Security on and all default grants revoked.
- Anonymous visitors may only INSERT the form columns (not `status`, `id`, `verified_at`,
  `created_at`), and the policy only allows pending rows with consent for an accepting region.
- They cannot SELECT, UPDATE or DELETE `helpers`, or read or change `helper_regions`.
- Spam protection: one sign-up per email and per authority + registration number, at most 20
  sign-ups per 10 minutes and 200 pending in total (database trigger), length and format checks,
  and a hidden honeypot field in the form. A CAPTCHA would need an extra service; not added.

## Tests

- `npm run test:db`: runs `schema.sql` plus `supabase/test.sql` in a throwaway local Postgres
  container (needs Docker). Fake data only; nothing touches Supabase.
- `npm run test:remote`: tries the same anonymous attacks against your real project with the
  key from `.env.local`. It leaves two fake pending rows (Munich and Mumbai) named
  "TEST - delete me"; delete them in the Table Editor afterwards.

## Third-party code

`src/background/fluid.ts` is adapted from
[WebGL-Fluid-Simulation](https://github.com/PavelDoGreat/WebGL-Fluid-Simulation) by Pavel Dobryakov
(MIT licence, kept at the top of the file). The gradient blobs in `src/background/blobs.ts` are our own.

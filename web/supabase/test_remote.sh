#!/bin/sh
# Tries what an anonymous visitor could do against your real Supabase project, using only the
# publishable/anon key from web/.env.local. Leaves TWO fake pending rows (Munich and Mumbai,
# "TEST - delete me", @example.invalid) that you can delete in the Table Editor.
cd "$(dirname "$0")/.."
set -a; . ./.env.local; set +a
KEY="${VITE_SUPABASE_PUBLISHABLE_KEY:-$VITE_SUPABASE_ANON_KEY}"
API="$VITE_SUPABASE_URL/rest/v1"
TS=$(date +%s)
FAILS=0

call() { # method path body -> prints "<http code> <body>"
  curl -s -w '\n%{http_code}' -X "$1" "$API/$2" -H "apikey: $KEY" -H "Authorization: Bearer $KEY" \
    -H "Content-Type: application/json" -H "Prefer: return=minimal" ${3:+--data "$3"} \
    | awk 'NR>1{print prev} {prev=$0} END{code=prev} END{printf "CODE=%s\n", code}'
}
row() { # email region status_json consent
  printf '{"region":"%s","full_name":"TEST - delete me","firm":"Fake Firm","email":"%s","phone":"+49 000 0000000","registration_number":"TEST-%s","registering_authority":"Fake Bar Association","areas_of_law":["family"],"pro_bono":true,"languages":["English"],"consent_publish":%s,"privacy_accepted":true%s}' \
    "$2" "$1" "$1" "$4" "$3"
}
expect() { # label want(ok|blocked) output
  code=$(printf '%s' "$3" | sed -n 's/^CODE=//p')
  body=$(printf '%s' "$3" | grep -v '^CODE=' | tr -d '\n' | cut -c1-110)
  case "$code" in 2*) got=ok ;; *) got=blocked ;; esac
  if [ "$got" = "$2" ]; then echo "PASS  $1  ($code $body)"; else echo "FAIL  $1  ($code $body)"; FAILS=$((FAILS+1)); fi
}

# Stop early if schema.sql has not been run: a missing table would otherwise look like "blocked".
probe=$(curl -s "$API/helpers?select=id" -H "apikey: $KEY" -H "Authorization: Bearer $KEY")
case "$probe" in *PGRST205*) echo "SETUP: schema.sql has not been run in this Supabase project yet (SQL Editor). No checks run."; exit 2;; esac

expect "anon can submit a valid pending Munich entry" ok \
  "$(call POST helpers "$(row "test-$TS@example.invalid" DE '' true)")"
out=$(call POST helpers "$(row "test-$TS-in@example.invalid" IN '' true)")
case "$out" in *"row-level security"*)
  echo "SETUP: Mumbai is still closed in Supabase. Run supabase/enable_mumbai.sql in the SQL editor first."; exit 2;; esac
expect "anon can submit a valid pending Mumbai entry" ok "$out"
expect "anon cannot read the helpers table" blocked "$(call GET 'helpers?select=*')"
expect "anon cannot read helper_regions" blocked "$(call GET 'helper_regions?select=*')"
expect "anon cannot call public_helpers (lawyer directory removed)" blocked \
  "$(call POST rpc/public_helpers '{"p_region":"DE"}')"
expect "anon cannot insert status = verified" blocked \
  "$(call POST helpers "$(row "test-$TS-v@example.invalid" DE ',"status":"verified"' true)")"
expect "anon cannot update entries to verified" blocked \
  "$(call PATCH "helpers?email=eq.test-$TS@example.invalid" '{"status":"verified"}')"
expect "anon cannot delete entries" blocked "$(call DELETE "helpers?email=eq.test-$TS@example.invalid")"
for r in NL KR US-IL; do
  expect "anon cannot submit region $r" blocked "$(call POST helpers "$(row "test-$TS-$r@example.invalid" "$r" '' true)")"
done
expect "anon cannot submit without consent" blocked \
  "$(call POST helpers "$(row "test-$TS-c@example.invalid" DE '' false)")"
expect "anon cannot open another city" blocked "$(call PATCH 'helper_regions?code=eq.NL' '{"accepting":true}')"

[ "$FAILS" = 0 ] && echo "ALL REMOTE CHECKS PASSED" || { echo "$FAILS CHECK(S) FAILED"; exit 1; }

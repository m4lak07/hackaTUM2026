#!/bin/sh
# Checks cases.sql against your real Supabase project.
#   - anonymous (publishable key): can get the public key and nothing else
#   - the "other" account: signs in, must see no cases and be unable to reply or publish a key
#   - the lawyer account (optional): sees cases but not the secret hash, can't change case content
# Run it yourself: it asks for the account passwords without showing them. Passwords are never
# printed, saved or put on a command line; they go to Supabase's sign-in endpoint via stdin only.
# Changes nothing in the database (the reply/key attempts are expected to be refused).
cd "$(dirname "$0")/.."
set -a; . ./.env.local; set +a
KEY="${VITE_SUPABASE_PUBLISHABLE_KEY:-$VITE_SUPABASE_ANON_KEY}"
BASE="$VITE_SUPABASE_URL"
FAILS=0

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; FAILS=$((FAILS+1)); }

# call METHOD PATH TOKEN [BODY] -> "<http code> <body>"
call() {
  curl -s -w '\n%{http_code}' -X "$1" "$BASE/rest/v1/$2" -H "apikey: $KEY" -H "Authorization: Bearer $3" \
    -H "Content-Type: application/json" -H "Prefer: return=representation" ${4:+--data "$4"} \
    | awk '{lines[NR]=$0} END{printf "%s ", lines[NR]; for(i=1;i<NR;i++) printf "%s", lines[i]; print ""}'
}
code() { printf '%s' "$1" | cut -d' ' -f1; }
body() { printf '%s' "$1" | cut -d' ' -f2-; }

# sign_in EMAIL -> access token (asks for the password, hidden)
sign_in() {
  printf 'Password for %s (hidden): ' "$1" >&2
  stty -echo; read -r pw; stty echo; printf '\n' >&2
  printf '%s\n%s' "$1" "$pw" | node -e '
    const [email, password] = require("fs").readFileSync(0, "utf8").split("\n");
    process.stdout.write(JSON.stringify({ email, password }));' \
  | curl -s "$BASE/auth/v1/token?grant_type=password" -H "apikey: $KEY" -H "Content-Type: application/json" --data @- \
  | node -e 'const j = JSON.parse(require("fs").readFileSync(0, "utf8")); process.stdout.write(j.access_token || "");'
  pw=""
}

probe=$(call POST rpc/lawyer_public_key "$KEY" '{}')
case "$(body "$probe")" in *PGRST202*) echo "SETUP: cases.sql has not been run yet."; exit 2;; esac

echo "--- anonymous (the app's key)"
[ "$(code "$probe")" = 200 ] && pass "anon can call lawyer_public_key" || fail "lawyer_public_key: $probe"
case "$(body "$probe")" in *spki*) pass "a lawyer key is published";; *) echo "NOTE  no lawyer key yet (create one on lawyer.html)";; esac
for t in cases lawyer_keys lawyers; do
  r=$(call GET "$t?select=*" "$KEY"); [ "$(code "$r")" -ge 400 ] && pass "anon cannot read $t ($(code "$r"))" || fail "anon read $t: $r"
done
r=$(call PATCH "cases?id=not.is.null" "$KEY" '{"reply_ciphertext":"QUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJD"}')
[ "$(code "$r")" -ge 400 ] && pass "anon cannot write replies" || fail "anon reply: $r"
r=$(call POST rpc/get_reply "$KEY" '{"p_case_code":"VC-0000-0000","p_secret":"wrong"}')
[ "$(body "$r")" = "[]" ] && pass "get_reply with a wrong code/secret returns nothing" || fail "get_reply: $r"
r=$(call POST rpc/public_helpers "$KEY" '{"p_region":"DE"}')
[ "$(code "$r")" -ge 400 ] && pass "anon cannot call public_helpers ($(code "$r"))" || fail "public_helpers still callable: run revoke_public_helpers.sql"

echo "--- the other (non-lawyer) account"
printf 'Email of the OTHER account (Enter to skip): '; read -r other
if [ -n "$other" ]; then
  T=$(sign_in "$other")
  if [ -z "$T" ]; then fail "sign-in failed for the other account"; else
    r=$(call GET "cases?select=id,case_code" "$T"); [ "$(body "$r")" = "[]" ] && pass "other account sees no cases" || fail "other account read cases: $r"
    r=$(call PATCH "cases?id=not.is.null" "$T" '{"reply_ciphertext":"QUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJDQUJD"}')
    [ "$(body "$r")" = "[]" ] || [ "$(code "$r")" -ge 400 ] && pass "other account cannot reply (nothing changed)" || fail "other account replied: $r"
    r=$(call GET "lawyer_keys?select=id" "$T"); [ "$(body "$r")" = "[]" ] && pass "other account sees no lawyer keys" || fail "other account read keys: $r"
    uid=$(printf '%s' "$T" | cut -d. -f2 | node -e 'const s=require("fs").readFileSync(0,"utf8").trim(); process.stdout.write(JSON.parse(Buffer.from(s,"base64url")).sub)')
    r=$(call POST lawyer_keys "$T" "{\"lawyer_id\":\"$uid\",\"spki\":\"$(printf 'M%.0s' $(seq 1 392))\"}")
    [ "$(code "$r")" -ge 400 ] && pass "other account cannot publish a key ($(code "$r"))" || fail "other account published a key: $r"
    T=""
  fi
fi

echo "--- the lawyer account (optional)"
printf 'Email of the LAWYER account (Enter to skip): '; read -r lawyer
if [ -n "$lawyer" ]; then
  T=$(sign_in "$lawyer")
  if [ -z "$T" ]; then fail "sign-in failed for the lawyer account"; else
    r=$(call GET "cases?select=case_code" "$T"); [ "$(code "$r")" = 200 ] && pass "lawyer can list cases: $(body "$r" | tr -cd ',' | wc -c | awk '{print $1+1}') row(s) or none" || fail "lawyer list: $r"
    r=$(call GET "cases?select=secret_hash" "$T"); [ "$(code "$r")" -ge 400 ] && pass "lawyer cannot read secret hashes ($(code "$r"))" || fail "lawyer read secret_hash: $r"
    r=$(call PATCH "cases?id=not.is.null" "$T" '{"ciphertext":"WFlaWFlaWFlaWFlaWFlaWFlaWFlaWFlaWFlaWFlaWFla"}')
    [ "$(code "$r")" -ge 400 ] && pass "lawyer cannot change case content ($(code "$r"))" || fail "lawyer changed ciphertext: $r"
    r=$(call DELETE "cases?id=not.is.null" "$T"); [ "$(code "$r")" -ge 400 ] && pass "lawyer cannot delete cases ($(code "$r"))" || fail "lawyer delete: $r"
    T=""
  fi
fi

[ "$FAILS" = 0 ] && echo "ALL REMOTE CASE CHECKS PASSED" || { echo "$FAILS CHECK(S) FAILED"; exit 1; }

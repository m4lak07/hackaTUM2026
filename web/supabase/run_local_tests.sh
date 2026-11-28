#!/bin/sh
# Runs schema.sql + test.sql in a throwaway Postgres container (needs Docker). Nothing touches Supabase.
set -e
cd "$(dirname "$0")"
NAME=veila-helpers-test
docker rm -f "$NAME" >/dev/null 2>&1 || true
docker run -d --name "$NAME" -e POSTGRES_PASSWORD=test postgres:16-alpine >/dev/null
trap 'docker rm -f "$NAME" >/dev/null' EXIT
until docker exec "$NAME" pg_isready -U postgres >/dev/null 2>&1; do sleep 1; done
sleep 2
# schema.sql and cases.sql run twice to prove it is safe to re-run
for f in local_setup.sql schema.sql schema.sql revoke_public_helpers.sql test.sql cases.sql cases.sql cases_test.sql; do
  docker exec -i "$NAME" psql -q -U postgres -v ON_ERROR_STOP=1 < "$f"
done

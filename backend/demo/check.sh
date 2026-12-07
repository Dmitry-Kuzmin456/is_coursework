#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."
export REMKOMSTROY_PORT=$((21000 + $$ % 10000))
demo_project="remkomstroy-full-$$"
compose() { docker compose -p "$demo_project" -f backend/demo/compose.yaml "$@"; }
trap 'compose down --volumes >/dev/null 2>&1' EXIT
compose up -d
for attempt in {1..40}; do
  if curl -fsS -u contractor@example.test:Local-demo-only-42 "http://127.0.0.1:$REMKOMSTROY_PORT/remkomstroy/api/projects/1/ready-works" >/dev/null 2>&1; then
    break
  fi
  sleep 1
done
python3 backend/tools/generate_openapi.py --check
web="http://127.0.0.1:$REMKOMSTROY_PORT/remkomstroy"
curl -fsS "$web/openapi.json" | cmp - backend/src/main/webapp/openapi.json
curl -fsS "$web/swagger.html" >/dev/null
curl -fsS "$web/webjars/swagger-ui/5.17.14/swagger-ui-bundle.js" >/dev/null
if ! python3 backend/demo/check.py; then
  compose logs app --tail=120
  exit 1
fi

compose exec -T db psql -v ON_ERROR_STOP=1 -At -U remkomstroy -d remkomstroy   -c "SELECT operation, count(*) FROM s466402.c_workflow_audit GROUP BY operation ORDER BY operation"

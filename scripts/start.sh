#!/usr/bin/env bash
# Usage: scripts/start.sh [dev|test|prod]
source "$(dirname "$0")/lib.sh"

if [ ! -f "$ENV_FILE" ]; then
  [ "$ENV_NAME" = dev ] || { echo "Create $ENV_FILE from $ENV_FILE.example first." >&2; exit 1; }
  cp "$ENV_FILE.example" "$ENV_FILE"
fi
load_env

if [ "$ENV_NAME" != dev ]; then
  need docker
  secret="${JWT_SECRET:-}" password="${DB_PASSWORD:-}"
  [ "${#secret}" -ge 32 ] || { echo "JWT_SECRET must be at least 32 characters." >&2; exit 1; }
  [ "${#password}" -ge 16 ] || { echo "DB_PASSWORD must be at least 16 characters." >&2; exit 1; }
  compose up -d --build --wait
  echo "Running at ${PUBLIC_URL:-}"
  exit 0
fi

need java; need mvn; need npm; need curl
for service in backend web; do
  if running "$service"; then echo "$service is already running. Run scripts/stop.sh dev first." >&2; exit 1; fi
done
if [ -z "${JWT_SECRET:-}" ]; then
  need openssl
  export JWT_SECRET="$(openssl rand -hex 32)"
  updated="$(sed "s/^JWT_SECRET=.*/JWT_SECRET=$JWT_SECRET/" "$ENV_FILE")"
  printf '%s\n' "$updated" > "$ENV_FILE"
fi
mkdir -p "$RUN"
if [ "${SKIP_DB:-0}" != 1 ]; then need docker; compose up -d --wait; fi

echo "Building the API..."
(cd "$ROOT/backend" && mvn -q -B -DskipTests package)
DB_URL="jdbc:postgresql://localhost:${DB_PORT:-5432}/my365days" DB_USER=my365days \
  nohup java -jar "$ROOT"/backend/target/backend-0.1.0.jar > "$RUN/backend.log" 2>&1 &
echo $! > "$RUN/backend.pid"

[ -d "$ROOT/web/node_modules" ] || (cd "$ROOT/web" && npm ci)
cd "$ROOT/web"
nohup node node_modules/vite/bin/vite.js --strictPort > "$RUN/web.log" 2>&1 &
echo $! > "$RUN/web.pid"

for _ in $(seq 60); do
  if curl -fsS http://localhost:8080/api/health >/dev/null 2>&1; then
    echo "Running at http://localhost:5173 (logs in .run/)"; exit 0
  fi
  sleep 1
done
echo "The API did not start. See $RUN/backend.log" >&2
exit 1

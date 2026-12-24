#!/usr/bin/env bash
# Usage: scripts/stop.sh [dev|test|prod]. Data volumes are kept.
source "$(dirname "$0")/lib.sh"
[ -f "$ENV_FILE" ] || { echo "Nothing to stop: $ENV_FILE does not exist."; exit 0; }
load_env
if [ "$ENV_NAME" = dev ]; then
  for service in web backend; do
    if [ -f "$RUN/$service.pid" ]; then
      kill "$(cat "$RUN/$service.pid")" 2>/dev/null || true
      rm -f "${RUN:?}/${service:?}.pid"
      echo "Stopped $service"
    fi
  done
  if [ "${SKIP_DB:-0}" != 1 ] && command -v docker >/dev/null; then compose stop; fi
else
  compose down
fi

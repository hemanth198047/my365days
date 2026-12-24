#!/usr/bin/env bash
# Usage: scripts/backup.sh [dev|test|prod]. Writes backups/<env>-<time>.dump (contains personal data).
source "$(dirname "$0")/lib.sh"
load_env
umask 077
mkdir -p "$ROOT/backups"
out="$ROOT/backups/$ENV_NAME-$(date +%Y%m%d-%H%M%S).dump"
compose exec -T db pg_dump -U my365days -Fc my365days > "$out.partial"
mv "$out.partial" "$out"
echo "Saved $out"

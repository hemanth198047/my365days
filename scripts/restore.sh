#!/usr/bin/env bash
# Usage: scripts/restore.sh <dev|test|prod> <file.dump>. Replaces the current database contents.
source "$(dirname "$0")/lib.sh"
file="${2:?Usage: $0 <dev|test|prod> <file.dump>}"
[ -f "$file" ] || { echo "No such file: $file" >&2; exit 1; }
load_env
read -r -p "This replaces all data in '$ENV_NAME'. Type the environment name to continue: " answer
[ "$answer" = "$ENV_NAME" ] || { echo "Cancelled."; exit 1; }
compose exec -T db pg_restore -U my365days -d my365days --clean --if-exists --single-transaction < "$file"
echo "Restored."

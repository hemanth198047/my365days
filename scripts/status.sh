#!/usr/bin/env bash
# Usage: scripts/status.sh [dev|test|prod]
source "$(dirname "$0")/lib.sh"
if [ "$ENV_NAME" = dev ]; then
  for service in backend web; do
    if running "$service"; then echo "$service: running"; else echo "$service: stopped"; fi
  done
else
  compose ps
fi

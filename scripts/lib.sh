# Shared by the other scripts.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_NAME="${1:-dev}"
case "$ENV_NAME" in dev|test|prod) ;; *) echo "Usage: $0 [dev|test|prod]" >&2; exit 2 ;; esac
ENV_FILE="$ROOT/deploy/env/$ENV_NAME.env"
RUN="$ROOT/.run"

compose() {
  local files=()
  case "$ENV_NAME" in
    dev) files=(-f "$ROOT/deploy/compose.dev.yml") ;;
    *) files=(-f "$ROOT/deploy/compose.yml" -f "$ROOT/deploy/compose.$ENV_NAME.yml") ;;
  esac
  docker compose -p "my365days-$ENV_NAME" --env-file "$ENV_FILE" "${files[@]}" "$@"
}

need() { command -v "$1" >/dev/null || { echo "Missing required tool: $1" >&2; exit 1; }; }

# Reads KEY=value lines without executing the file.
load_env() {
  local key value
  while IFS='=' read -r key value || [ -n "$key" ]; do
    value="${value%$'\r'}"
    if [[ "$key" =~ ^[A-Z_]+$ ]]; then export "$key=$value"; fi
  done < "$ENV_FILE"
}

running() { [ -f "$RUN/$1.pid" ] && kill -0 "$(cat "$RUN/$1.pid")" 2>/dev/null; }

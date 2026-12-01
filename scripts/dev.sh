#!/usr/bin/env bash
# Starts the Java backend (:8080) and the Vite dev server (:5173, proxies /api); Ctrl-C stops both.
set -euo pipefail
cd "$(dirname "$0")/.."

# Each background job gets its own process group so cleanup can stop its whole tree.
set -m
pids=()
cleanup() {
  trap - INT TERM EXIT
  for pid in "${pids[@]}"; do kill -TERM -- "-$pid" 2>/dev/null || true; done
  wait 2>/dev/null || true
}
trap cleanup INT TERM EXIT

(cd java_target && exec ./mvnw spring-boot:run) & pids+=($!)
(cd react_frontend && exec npm run dev) & pids+=($!)
wait -n

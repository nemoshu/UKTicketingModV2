#!/usr/bin/env bash
# Run ./gradlew with the given arguments. Retry only transient dependency-download failures
# (HTTP 429 rate limiting, timeouts, connection resets), up to three attempts with back-off.
# Any other failure, such as a compile error or a failing test, fails at once.
set -uo pipefail
log=$(mktemp)
status=1
for attempt in 1 2 3; do
  ./gradlew "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  [ "$status" -eq 0 ] && exit 0
  grep -q -E 'status code 429|Request timeout|Read timed out|Connect timed out|Connection reset' "$log" || exit "$status"
  if [ "$attempt" -lt 3 ]; then
    echo "::warning::Transient dependency download failure (attempt $attempt of 3); retrying in $((attempt * 60)) s"
    sleep $((attempt * 60))
  fi
done
exit "$status"

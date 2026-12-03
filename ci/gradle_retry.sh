#!/usr/bin/env bash
# Run ./gradlew with the given arguments. Retry only a transient dependency-download failure, up to
# three attempts with back-off. A retry needs all three of:
#   - Gradle's dependency-resolution failure line (Could not GET/HEAD/download/resolve);
#   - a transient network marker (HTTP 429, timeout, connection reset);
#   - no test-failure marker, so real test failures that print network errors are never retried.
# Any other failure, such as a compile error or a failing test, fails at once with Gradle's exit code.
set -uo pipefail
log=$(mktemp)
status=1
transient() {
  grep -q -E 'Could not (GET|HEAD|download|resolve)' "$log" \
    && grep -q -E 'status code 429|Request timeout|Read timed out|Connect timed out|Connection reset' "$log" \
    && ! grep -q -E 'There were failing tests|tests completed, [0-9]+ failed|Task :[^ ]*:test FAILED' "$log"
}
for attempt in 1 2 3; do
  ./gradlew "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  [ "$status" -eq 0 ] && exit 0
  transient || exit "$status"
  if [ "$attempt" -lt 3 ]; then
    echo "::warning::Transient dependency download failure (attempt $attempt of 3); retrying in $((attempt * 60)) s"
    sleep $((attempt * 60))
  fi
done
exit "$status"

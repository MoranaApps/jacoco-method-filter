#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Integration test helpers — sourced by every test script.
# ---------------------------------------------------------------------------
set -euo pipefail

# Colours (disabled when not a terminal)
if [[ -t 1 ]]; then
  RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[0;33m'; NC='\033[0m'
else
  RED=''; GREEN=''; YELLOW=''; NC=''
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

# Create a temporary work directory that is cleaned up on exit.
WORK_DIR="$(mktemp -d)"
cleanup() { rm -rf "$WORK_DIR"; }
trap cleanup EXIT

pass() { echo -e "${GREEN}PASS${NC}: $1"; }
fail() { echo -e "${RED}FAIL${NC}: $1"; exit 1; }
info() { echo -e "${YELLOW}INFO${NC}: $1"; }

# Path of the log file written by the most recent run_cmd call.
LAST_CMD_LOG=""

# ---------------------------------------------------------------------------
# run_cmd <label> <cmd> [args...]
# Runs a command, captures stdout+stderr, and always prints the output so it
# is visible before the temp directory is cleaned up. The captured log path
# is exposed as $LAST_CMD_LOG for follow-up assertions.
# ---------------------------------------------------------------------------
run_cmd() {
  local label="$1"; shift
  # Normalize label to safe filename: replace non-alphanumerics with underscores
  local safe_label
  safe_label="$(printf '%s' "$label" | LC_ALL=C tr -c 'A-Za-z0-9' '_')"
  local log="$WORK_DIR/${safe_label}.log"
  LAST_CMD_LOG="$log"
  info "$label"
  local rc=0
  "$@" > "$log" 2>&1 || rc=$?
  echo "─── output: $label ───"
  cat "$log"
  echo "─── end output (exit code $rc) ───"
  if [[ $rc -ne 0 ]]; then
    fail "$label"
  fi
}

# ---------------------------------------------------------------------------
# assert_file_exists <path> <label>
# ---------------------------------------------------------------------------
assert_file_exists() {
  local path="$1" label="${2:-$1}"
  [[ -f "$path" ]] || fail "$label — file not found: $path"
}

# ---------------------------------------------------------------------------
# assert_dir_not_empty <path> <label>
# ---------------------------------------------------------------------------
assert_dir_not_empty() {
  local path="$1" label="${2:-$1}"
  [[ -d "$path" ]] || fail "$label — directory not found: $path"
  local count
  count=$(find "$path" -type f | wc -l | tr -d ' ')
  [[ "$count" -gt 0 ]] || fail "$label — directory is empty: $path"
}

# ---------------------------------------------------------------------------
# assert_file_contains <path> <pattern> <label>
# ---------------------------------------------------------------------------
assert_file_contains() {
  local path="$1" pattern="$2" label="${3:-$1 contains $2}"
  grep -q "$pattern" "$path" || fail "$label — pattern '$pattern' not found in $path"
}

# ---------------------------------------------------------------------------
# java_releases
# Prints the `--release` values the *-java-release tests should compile for:
# 25 and 27 when the current JDK supports them, otherwise the JDK's own release.
# ---------------------------------------------------------------------------
java_releases() {
  local current release found=""
  current="$(javac -version 2>&1 | sed -n 's/^javac \([0-9]*\).*/\1/p')"
  [[ -n "$current" ]] || fail "cannot determine the javac version"
  for release in 25 27; do
    if [[ "$release" -le "$current" ]]; then
      found="$found $release"
    fi
  done
  echo "${found:-$current}"
}

# ---------------------------------------------------------------------------
# assert_class_release <class-file> <java-release> <label>
# The class file major version is the Java release + 44.
# ---------------------------------------------------------------------------
assert_class_release() {
  local path="$1" release="$2" label="$3"
  assert_file_exists "$path" "$label"
  local major
  major="$(od -An -j7 -N1 -tu1 "$path" | tr -d ' ')"
  [[ "$major" -eq $((release + 44)) ]] || \
    fail "$label — expected class file major version $((release + 44)), got $major: $path"
}

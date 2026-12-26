#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Test: CLI --verify mode — read-only scan shows methods that would be filtered.
#
# Prerequisite: rewriter-core published locally.
# ---------------------------------------------------------------------------
source "$(dirname "$0")/helpers.sh"

TEST_NAME="cli-verify"
info "Running: $TEST_NAME"

# Use the CI fixture (plugin already enabled) + overlay source/rules from the example.
cp -R "$REPO_ROOT/integration-tests/fixtures/sbt-basic" "$WORK_DIR/project"
cp -R "$REPO_ROOT/examples/sbt-basic/src" "$WORK_DIR/project/src"
cp    "$REPO_ROOT/examples/sbt-basic/jmf-rules.txt" "$WORK_DIR/project/"
cd "$WORK_DIR/project"

# Compile the project to get .class files
run_cmd "$TEST_NAME — compiling project" sbt compile

# Verify classes directory exists
assert_dir_not_empty "target/scala-2.12/classes" \
  "$TEST_NAME — compiled classes exist"

# ── Build CLI classpath: published core JAR + the dependencies in its POM ────
CP="$(published_cli_classpath 2.12)"

# Run CLI verify mode
info "$TEST_NAME — running CLI verify"
OUTPUT=$(java -cp "$CP" io.moranaapps.jacocomethodfilter.CoverageRewriter \
  --verify \
  --in target/scala-2.12/classes \
  --local-rules jmf-rules.txt 2>&1)
CLI_STATUS=$?

echo "─── CLI verify output ───"
echo "$OUTPUT"
echo "─── end CLI verify output ───"

if [[ $CLI_STATUS -ne 0 ]]; then
  fail "$TEST_NAME — CLI verify exited with status $CLI_STATUS"
fi

# Check that output contains expected markers
echo "$OUTPUT" | grep -q "\[verify\]" || \
  fail "$TEST_NAME — output missing [verify] prefix"

echo "$OUTPUT" | grep -q "Active rules" || \
  fail "$TEST_NAME — output missing 'Active rules'"

echo "$OUTPUT" | grep -q "Verification complete" || \
  fail "$TEST_NAME — output missing 'Verification complete'"

# Check that it mentions scanning class files
echo "$OUTPUT" | grep -q "scanned [0-9]* class file" || \
  fail "$TEST_NAME — output missing scan summary"

# Calculator (case class) should appear — it has boilerplate methods matching rules
echo "$OUTPUT" | grep -q "example.Calculator" || \
  fail "$TEST_NAME — output should mention Calculator (has matched methods)"

# StringFormatter (plain class) should NOT appear — none of its methods match rules
if echo "$OUTPUT" | grep -q "StringFormatter"; then
  fail "$TEST_NAME — output should NOT mention StringFormatter (no methods match rules)"
fi

# Verify that no output directory was created (read-only mode)
[[ ! -d "target/classes-filtered" ]] || \
  fail "$TEST_NAME — verify should not create output directory"

pass "$TEST_NAME"

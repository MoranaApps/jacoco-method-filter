#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Test: CLI rewrites and verifies classes compiled with `--release 25` / `27`
# (issue #81). On older JDKs it uses the JDK's own release instead.
#
# Runs the CLI on rewriter-core's own runtime classpath, so the ASM version
# declared in build.sbt is the one under test.
# ---------------------------------------------------------------------------
source "$(dirname "$0")/helpers.sh"

TEST_NAME="cli-java-release"
info "Running: $TEST_NAME"

FIXTURE_DIR="$REPO_ROOT/integration-tests/fixtures/jacoco-compat"
RULES="$FIXTURE_DIR/jmf-rules.txt"
CLI_MAIN="io.moranaapps.jacocomethodfilter.CoverageRewriter"

cd "$REPO_ROOT"
run_cmd "$TEST_NAME — exporting CLI classpath" sbt "export rewriterCore/Runtime/fullClasspath"
CP="$(grep 'rewriter-core' "$LAST_CMD_LOG" | tail -1)"
[[ "$CP" == *asm* ]] || fail "$TEST_NAME — could not read the CLI classpath"
cd "$WORK_DIR"

RELEASES="$(java_releases)"
for release in $RELEASES; do
  label="$TEST_NAME (--release $release)"
  in_dir="$WORK_DIR/classes-$release"
  out_dir="$WORK_DIR/filtered-$release"
  mkdir -p "$in_dir" "$out_dir"

  run_cmd "$label — javac" \
    javac --release "$release" -d "$in_dir" "$FIXTURE_DIR"/src/example/*.java
  assert_class_release "$in_dir/example/FilterDemo.class" "$release" "$label — compiled class"

  run_cmd "$label — verify" \
    java -cp "$CP" "$CLI_MAIN" --verify --in "$in_dir" --local-rules "$RULES"
  assert_file_contains "$LAST_CMD_LOG" "example.FilterDemo" "$label — verify lists FilterDemo"

  run_cmd "$label — rewrite" \
    java -cp "$CP" "$CLI_MAIN" --in "$in_dir" --out "$out_dir" --local-rules "$RULES"
  assert_class_release "$out_dir/example/FilterDemo.class" "$release" "$label — rewritten class"
  assert_file_contains "$out_dir/example/FilterDemo.class" "CoverageGenerated" \
    "$label — annotation injected"

  # The JVM must still load and run the rewritten classes.
  run_cmd "$label — run rewritten classes" java -ea -cp "$out_dir" example.FilterDemoTest

  pass "$label"
done

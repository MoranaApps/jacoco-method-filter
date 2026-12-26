#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Test: the CLI runs with only the published core JAR and the dependencies in
# its POM, for every published Scala version (issue #91).
#
# Prerequisite: rewriter-core published locally for all Scala versions
# (run 'sbt "project rewriterCore" +publishLocal' first).
# ---------------------------------------------------------------------------
source "$(dirname "$0")/helpers.sh"

TEST_NAME="cli-published-classpath"
info "Running: $TEST_NAME"

FIXTURE_DIR="$REPO_ROOT/integration-tests/fixtures/jacoco-compat"
RULES="$FIXTURE_DIR/jmf-rules.txt"
CLI_MAIN="io.moranaapps.jacocomethodfilter.CoverageRewriter"
IN_DIR="$WORK_DIR/classes"

mkdir -p "$IN_DIR"
run_cmd "$TEST_NAME — javac" javac -d "$IN_DIR" "$FIXTURE_DIR"/src/example/*.java

for scala in 2.11 2.12 2.13; do
  label="$TEST_NAME (Scala $scala)"
  out_dir="$WORK_DIR/filtered-$scala"
  cp="$(published_cli_classpath "$scala")"
  info "$label — classpath: $cp"

  # ASM must be shaded, so that it cannot clash with the ASM of the user's build.
  jar tf "${cp%%:*}" > "$WORK_DIR/entries-$scala.txt"
  assert_file_contains "$WORK_DIR/entries-$scala.txt" "^jmf/shaded/asm/ClassVisitor.class" \
    "$label — shaded ASM in the core JAR"
  if grep -qE '^(org/objectweb|scala|scopt)/' "$WORK_DIR/entries-$scala.txt"; then
    fail "$label — core JAR bundles unshaded ASM, scala-library or scopt"
  fi

  run_cmd "$label — verify" \
    java -cp "$cp" "$CLI_MAIN" --verify --in "$IN_DIR" --local-rules "$RULES"
  assert_file_contains "$LAST_CMD_LOG" "example.FilterDemo" "$label — verify lists FilterDemo"

  run_cmd "$label — rewrite" \
    java -cp "$cp" "$CLI_MAIN" --in "$IN_DIR" --out "$out_dir" --local-rules "$RULES"
  assert_file_contains "$out_dir/example/FilterDemo.class" "CoverageGenerated" \
    "$label — annotation injected"

  pass "$label"
done

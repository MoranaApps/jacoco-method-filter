#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Test: Maven plugin processes classes compiled with `--release 25` / `27`
# (issue #81). On older JDKs it uses the JDK's own release instead.
#
# Prerequisite: Maven plugin published locally (mvn install).
# ---------------------------------------------------------------------------
source "$(dirname "$0")/helpers.sh"

TEST_NAME="maven-java-release"
info "Running: $TEST_NAME"

cp -R "$REPO_ROOT/examples/maven-basic" "$WORK_DIR/project"
cd "$WORK_DIR/project"

RELEASES="$(java_releases)"
for release in $RELEASES; do
  label="$TEST_NAME (--release $release)"

  run_cmd "$label — mvn clean verify -Pcode-coverage" \
    mvn -B clean verify -Pcode-coverage "-Dmaven.compiler.release=$release"

  filtered="target/classes-filtered/example/DataPoint.class"
  assert_class_release "$filtered" "$release" "$label — rewritten class"
  assert_file_contains "$filtered" "CoverageGenerated" "$label — annotation injected"

  assert_file_exists "target/jacoco.xml" "$label — XML report generated"
  assert_file_contains "target/jacoco.xml" 'class name="example/DataPoint"' \
    "$label — report has DataPoint"
  if grep -q 'name="hashCode"' target/jacoco.xml; then
    fail "$label — hashCode should be filtered out of the report"
  fi

  pass "$label"
done

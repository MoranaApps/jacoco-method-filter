#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Test: sbt plugin processes Java classes compiled with `--release 25` / `27`
# (issue #81). On older JDKs it uses the JDK's own release instead.
#
# Prerequisite: sbt plugin published locally.
# ---------------------------------------------------------------------------
source "$(dirname "$0")/helpers.sh"

TEST_NAME="sbt-java-release"
info "Running: $TEST_NAME"

COMPAT_FIXTURE="$REPO_ROOT/integration-tests/fixtures/jacoco-compat"

# sbt-basic CI fixture (plugin already enabled) + Java sources from jacoco-compat.
cp -R "$REPO_ROOT/integration-tests/fixtures/sbt-basic" "$WORK_DIR/project"
cd "$WORK_DIR/project"
mkdir -p src/main/java/example src/test/scala/example
cp "$COMPAT_FIXTURE"/src/example/{BaseContainer,FilterDemo,StringContainer}.java src/main/java/example/
cp "$COMPAT_FIXTURE/jmf-rules.txt" .
cat > src/test/scala/example/FilterDemoSpec.scala <<'SCALA'
package example

import org.scalatest.funsuite.AnyFunSuite

class FilterDemoSpec extends AnyFunSuite {
  test("computeValue") { assert(new FilterDemo().computeValue(5) == 11) }
}
SCALA
cp build.sbt build.sbt.orig

RELEASES="$(java_releases)"
for release in $RELEASES; do
  label="$TEST_NAME (--release $release)"
  cp build.sbt.orig build.sbt
  printf '\nThisBuild / javacOptions := Seq("--release", "%s")\n' "$release" >> build.sbt

  # The jacoco alias starts with `clean`, so nothing is reused between releases.
  run_cmd "$label — sbt jacoco" sbt jacoco

  filtered="target/scala-2.12/classes-filtered/example/FilterDemo.class"
  assert_class_release "$filtered" "$release" "$label — rewritten class"
  assert_file_contains "$filtered" "CoverageGenerated" "$label — annotation injected"

  report="target/scala-2.12/jacoco-report/jacoco.xml"
  assert_file_exists "$report" "$label — XML report generated"
  assert_file_contains "$report" 'name="computeValue"' "$label — report has computeValue"
  if grep -q 'name="hashCode"' "$report"; then
    fail "$label — hashCode should be filtered out of the report"
  fi

  pass "$label"
done

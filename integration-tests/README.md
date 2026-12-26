# Integration Tests

Shell-based integration tests that verify the published sbt and Maven plugins
work end-to-end with the example projects.

## Prerequisites

- JDK 17+ to build the project and run this suite (CI uses 17, 21, 25 and 27).
  The plugins and the CLI themselves still run on Java 8+; the `java-8-runtime` CI job checks this.
- sbt (for sbt plugin tests)
- Maven 3.6+ (for Maven plugin tests)

## Quick Start

Run all tests (publishes plugins locally first):

```bash
./integration-tests/run-all.sh
```

Skip the local-publish step (if you already published):

```bash
./integration-tests/run-all.sh --skip-publish
```

Only publish locally, without running tests:

```bash
./integration-tests/run-all.sh --publish-only
```

Run a single test:

```bash
bash integration-tests/test-sbt-init-rules.sh
```

## Test Matrix

| Script | What it verifies |
|--------|------------------|
| `test-sbt-init-rules.sh` | `sbt jmfInitRules` creates `jmf-rules.txt` from scratch |
| `test-mvn-init-rules.sh` | `mvn jacoco-method-filter:init-rules` creates `jmf-rules.txt` |
| `test-sbt-verify.sh` | `sbt jmfVerify` shows methods that would be filtered (read-only scan) |
| `test-mvn-verify.sh` | `mvn jacoco-method-filter:verify` shows methods that would be filtered |
| `test-cli-verify.sh` | CLI `--verify` mode shows methods that would be filtered |
| `test-cli-verify-unmatched.sh` | CLI `--verify` UNMATCHED RULES report and `--error-on-unmatched` flag |
| `test-cli-published-classpath.sh` | CLI runs with only the published core JAR and the dependencies in its POM, for Scala 2.11, 2.12 and 2.13 (issue #91) |
| `test-sbt-basic.sh` | `examples/sbt-basic` passes tests without filtering, then with filtering + report generation |
| `test-sbt-scala211.sh` | Plugin works on a Scala 2.11 cross-build project (no `NoSuchMethodError`) |
| `test-sbt-19x.sh` | Plugin loads and `jacocoReportAll` runs on sbt 1.9.x — regression guard for the 3-arg `Command.process` (issue #76) |
| `test-sbt-report-custom.sh` | sbt plugin with custom report settings (formats, title, encoding) verifies only specified formats are generated |
| `test-maven-basic.sh` | `examples/maven-basic` (Java) passes tests without and with `-Pcode-coverage` |
| `test-maven-report-custom.sh` | Maven plugin with custom report settings (formats, title, encoding) verifies only specified formats are generated |
| `test-maven-scala.sh` | `examples/maven-scala` (Scala) passes tests without and with `-Pcode-coverage` |
| `test-cli-java-release.sh` | CLI rewrites and verifies classes compiled with `--release 25` and `27` |
| `test-sbt-java-release.sh` | sbt plugin processes Java classes compiled with `--release 25` and `27` |
| `test-maven-java-release.sh` | Maven plugin processes classes compiled with `--release 25` and `27` |
| `test-jacoco-compat.sh` | End-to-end JaCoCo compatibility — generates coverage, rewrites classes, verifies filtering works across JaCoCo versions |

The `test-*-java-release.sh` scripts only compile for releases the current JDK supports: 25 and 27 on
JDK 27, 25 on JDK 25 and 26. On older JDKs they use the JDK's own release.

## How It Works

1. `run-all.sh` publishes `rewriter-core`, `sbt-plugin`, and `maven-plugin` to the local repository
2. Each `test-*.sh` script copies an example project to a temp directory
3. The test runs the build with and without coverage filtering
4. Assertions check that expected outputs (rules files, reports, filtered classes) exist
5. Temp directories are cleaned up automatically

### sbt fixture

The sbt integration tests copy a dedicated CI fixture (`fixtures/sbt-basic/`)
that has the plugin already enabled, then overlay the source and rules files
from the example. This avoids fragile `sed` edits and ensures dependency
resolution works cleanly in CI.

`fixtures/sbt-scala211/` and `fixtures/sbt-19x/` are self-contained variants
(own source + rules) that pin a specific Scala or sbt version.

## CI Integration

The `integration` job in `.github/workflows/ci.yml` runs `./integration-tests/run-all.sh`,
which publishes both the sbt plugin and Maven plugin locally (no remote resolution) and then
exercises every `test-*.sh` script. This covers the full sbt plugin lifecycle end-to-end:

- `publishLocal` → `test-sbt-init-rules.sh` (creates rules file)
- `publishLocal` → `test-sbt-verify.sh` (read-only scan)
- `publishLocal` → `test-sbt-basic.sh` (compile → rewrite → test → report)

All tests are deterministic: they copy fixtures into temp directories, rely only on
locally-published artifacts, and clean up on exit.

Add to your CI workflow:

```yaml
- name: Integration tests
  run: ./integration-tests/run-all.sh
```

Or to skip the publish step when it's done in a prior step:

```yaml
- name: Publish locally
  run: |
    sbt "project rewriterCore" +publishLocal
    sbt "project rewriterCore" ++2.12.21 publishM2
    sbt "project sbtPlugin" publishLocal
    cd maven-plugin && mvn -B install -DskipTests

- name: Integration tests
  run: ./integration-tests/run-all.sh --skip-publish
```

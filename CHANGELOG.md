# Changelog

All notable user-facing changes to **jacoco-method-filter** are documented here.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
This project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [2.5.1] — 2026-12-26

### Fixed

- **Java 25 and 27 class files are supported.** The rewriter failed with
  `Unsupported class file major version 69` on classes compiled for Java 25 or newer.
  Updated ASM from 9.7.1 to **9.11.1**.
  ([#81](https://github.com/MoranaApps/jacoco-method-filter/issues/81))
- **The published core JAR contains ASM again.** In 2.0.0 – 2.5.0 neither the JAR nor its POM
  provided ASM, so the CLI failed with `NoClassDefFoundError: org/objectweb/asm/ClassVisitor`
  when run with only its declared dependencies. ASM is now shaded into the JAR
  (`jmf.shaded.asm`) for Scala 2.11, 2.12 and 2.13.
  ([#91](https://github.com/MoranaApps/jacoco-method-filter/issues/91))
- **The default rules template no longer hides hand-written methods.** Global rules for `equals`,
  `hashCode`, `toString`, `copy`, `apply` and `unapply` are now commented out, and the ones for
  `name`, `groups` and `optionalAttributes` are removed. The other case class rules match only
  compiler-generated signatures.
  **Existing `jmf-rules.txt` files are not changed.** To get the fix, update the file by hand or
  regenerate it with `jmfInitRules` / `init-rules`, which overwrites it when forced. Reported
  coverage can drop, because these methods are counted again.
  ([#84](https://github.com/MoranaApps/jacoco-method-filter/issues/84))

## [2.5.0] — 2026-09-01

### Fixed

- **sbt plugin restored to sbt 1.x compatibility.** v2.4.0 used the 3-arg
  `Command.process` overload (added in sbt 1.10.0), so `jacocoCleanAll` /
  `jacocoReportAll` failed on sbt 1.9.x with
  `java.lang.NoSuchMethodError: sbt.Command$.process(...)`. Switched back to the
  2-arg overload and pinned `pluginCrossBuild / sbtVersion` to `1.9.0` so the
  plugin can no longer compile against newer-than-1.9 sbt APIs.
  ([#76](https://github.com/MoranaApps/jacoco-method-filter/issues/76),
  [#77](https://github.com/MoranaApps/jacoco-method-filter/pull/77))

## [2.4.0] — 2026-09-01

### Changed

- Lowered the Scala 2.13 cross-build target from `2.13.16` to `2.13.13`; published
  artifacts are now compatible with Scala 2.13.13+.

## [2.3.0] — 2026-08-28

### Added

- **`--require-rules` CLI flag / `jmf.requireRules` Maven property / `jmfRequireRules` sbt setting**
  (all default `false`) — fail the build when no rules source is configured. Use in CI to enforce
  that every project provides a rules file.

### Changed

- **`rewrite` and `verify` no longer fail when no rules file is present.** With neither a global
  nor a local rules source, every class now passes through unchanged and a normal (unfiltered)
  JaCoCo report is produced — restoring the v1.0.0 *"Quiet-exit mode for builds without a rules
  file"*. This makes it safe to wire the Maven plugin into a shared parent POM before every child
  project has authored its own `jmf-rules.txt`. Opt back into strict enforcement with
  `--require-rules` / `-Djmf.requireRules=true` / `jmfRequireRules := true`.
- A missing `--local-rules` file now emits `[warn] local rules file not found: … — proceeding with
  0 local rules` and is treated as empty, instead of aborting. The Maven plugin passes
  `--local-rules` to the CLI only when the file exists.

### Fixed

- Maven `rewrite` / `verify` goals aborted the build in projects without a `jmf-rules.txt`
  (regression introduced in 2.0.0).
  ([#69](https://github.com/MoranaApps/jacoco-method-filter/issues/69))

## [2.2.0] — 2026-06-08

### Changed

- Update JaCoCo compatibility to **0.8.15**.
- Extend integration test suite coverage to include JaCoCo 0.8.15.

## [2.1.1] — 2026-06-08

### Fixed

- Fixed issue in the JaCoCo version check workflow.
- Updated bundled JaCoCo version references to the latest supported release.

## [2.1.0]

### Added

- **Unmatched rules report** in `--verify` mode — after scanning, prints an `UNMATCHED RULES`
  section listing every rule that matched zero methods in the scanned class directory.
  Covers both exclusion and include rules.
- **`--error-on-unmatched` CLI flag** — when combined with `--verify`, exits with code `1` if
  any rules are unmatched. Enables CI enforcement of rule hygiene.
- **`forward-compat` rule marker** — annotate a rule with `forward-compat` to exempt it from
  the unmatched-rule warning. Use for rules targeting classes present in production builds
  but absent from the current module's test classpath. Forward-compat rules are labelled
  `(forward-compat)` in the `--verify` active-rules listing for easy identification.
- Report formats (txt, json, csv) include unmatched rule information: txt/printReport add an
  `UNMATCHED RULES` block, JSON adds an `unmatchedRules` array, CSV adds `UNMATCHED_RULE` rows.

## [2.0.1] — 2026-02-14

### Fixed

- Release workflow now cross-publishes core library for **all three** Scala versions (2.11, 2.12, 2.13).
 Previously only the 2.12 artifact was published to Maven Central.

## [2.0.0] — 2025-02-14

### Added

- **Include rules** — rescue specific methods from broad exclusions (`+include` mode).
- **Global and local rules** — load shared team rules from a URL or path (`--global-rules` / `--local-rules`).
- **Verify mode** — preview which methods would be excluded without modifying classes (`--verify`).
- **Maven plugin goals** — `rewrite`, `report`, `verify`, and `init-rules`.
- **sbt `jmfInitRules` task** — bootstrap a default `jmf-rules.txt` with Scala-friendly templates.
- **sbt `jmfVerify` task** — on-demand scan showing rule impact.
- **Fat JAR packaging** — core library ships ASM shaded (`jmf.shaded.asm`) to avoid classpath conflicts.
- Integration test suite for JaCoCo compatibility (0.8.7 – 0.8.14).

### Changed

- Maven plugin parameters aligned: `globalRules` / `localRules` replace the legacy `rulesFile` parameter.
- `localRules` defaults to `${project.basedir}/jmf-rules.txt` (same behavior, consistent naming).
- Collection converters replaced with a cross-version compat shim (no more `JavaConverters`
 deprecation warnings on Scala 2.13).
- Core library cross-published for Scala 2.11, 2.12, and 2.13 (fat JAR with shaded ASM).
- Standardized output directories across sbt and Maven plugins.
- Updated ASM to **9.7.1** (supports JDK 24 class files; was 9.6 / JDK 22).
- Integration tests for sbt examples use a dedicated CI fixture instead of `sed`-based uncommenting.

### Removed

- `jmf.rulesFile` Maven property removed from `rewrite`, `verify`, and `init-rules` goals (use `jmf.localRules`).

## [1.1.0] — 2024-09-14

### Added

- Scala 2.11 cross-build support.

### Changed

- Updated ASM to 9.6, scopt to 3.7.1.

## [1.0.0] — 2024-08-24

### Added

- Versioned rules file format (`[jmf:1.0.0]` header).
- Maven integration support (CLI-based workflow).
- Quiet-exit mode for builds without a rules file.

### Changed

- Renamed from internal prototype to `jacoco-method-filter`.

## [0.1.7] — 2024-08-10

### Added

- Sample rules file and dev-run helper script.
- GitHub Actions CI setup.

## [0.1.0] — 2024-07-28

### Added

- Initial release: sbt plugin with bytecode rewriter for JaCoCo method-level coverage filtering.
- Rule syntax: `<class>#<method>(<descriptor>)` with glob patterns.
- `@CoverageGenerated` annotation injection.

[Unreleased]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.5.1...HEAD
[2.5.1]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.5.0...v2.5.1
[2.5.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.4.0...v2.5.0
[2.4.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.3.0...v2.4.0
[2.3.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.2.0...v2.3.0
[2.2.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.1.1...v2.2.0
[2.1.1]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.1.0...v2.1.1
[2.1.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.0.1...v2.1.0
[2.0.1]: https://github.com/MoranaApps/jacoco-method-filter/compare/v2.0.0...v2.0.1
[2.0.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v1.1.0...v2.0.0
[1.1.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/MoranaApps/jacoco-method-filter/compare/v0.1.7...v1.0.0
[0.1.7]: https://github.com/MoranaApps/jacoco-method-filter/compare/0.1.0...v0.1.7
[0.1.0]: https://github.com/MoranaApps/jacoco-method-filter/releases/tag/0.1.0

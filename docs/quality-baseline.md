# Final release: quality baseline before style cleanup

Measured after installing the final release kit and before applying the report-driven Java style cleanup. These are actual baseline results from the full Gradle test report, Checkstyle 10.21.4, JaCoCo XML and the source-level architecture audit.

## Baseline results

- JUnit: 821 tests, 0 failures, 0 skipped.
- Checkstyle: 109 findings across 71 of 484 Java source files (62 production, 47 test).
- JaCoCo line coverage: 8,828/10,101 (87.40%).
- JaCoCo branch coverage: 2,435/3,250 (74.92%).
- JaCoCo method coverage: 1,721/1,975 (87.14%).
- Architecture audit: 391 production Java files, zero outward dependency candidates; three adapter/framework coupling notes.

| Checkstyle rule | Production | Tests | Total |
|---|---:|---:|---:|
| AvoidStarImport | 6 | 35 | 41 |
| NewlineAtEndOfFile | 33 | 4 | 37 |
| OneStatementPerLine | 12 | 4 | 16 |
| LineLength | 11 | 4 | 15 |
| Total | 62 | 47 | 109 |

No findings were reported by the other enabled Checkstyle checks. This is evidence about the configured checks, not a claim that every possible Java style rule was evaluated.

| Production layer | Line coverage | Branch coverage |
|---|---:|---:|
| Use cases | 97.61% | 87.84% |
| Entities | 95.34% | 84.85% |
| Data access | 91.17% | 76.80% |
| Interface adapters | 88.11% | 66.20% |
| Application wiring | 85.21% | 75.81% |
| Swing views | 80.07% | 60.73% |

## Architecture audit notes

The three framework-coupling notes concern Swing imports in `FlagRainRiskController`, `ViewAddressWeatherController` and `ViewEventWeatherController`. Retaining this limited outer-layer coupling is a deliberate trade-off to keep network operations asynchronous and avoid changing already tested UI-thread handling. The audit is a source-level heuristic, not a proof of architectural correctness.

## Follow-up

The planned cleanup replaces wildcard imports with explicit imports, adds missing final newlines, separates multi-statement lines and wraps long lines. It does not weaken Checkstyle rules, suppress findings, alter tests' assertions or change business behaviour. Final results must be measured again after applying the changes; this baseline does not establish that the cleanup has passed.

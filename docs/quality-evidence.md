# Final verification evidence

JUnit: 821 tests, 0 failures, 0 errors, 0 skipped (87 XML suites).

| Source set | Java files in report | Findings |
|---|---:|---:|
| main | 391 | 0 |
| test | 93 | 0 |

Checkstyle findings by rule (all findings remain visible; this is a report-only style baseline):

- None.

JaCoCo coverage (whole production source set):

- Line: 8843/10116 (87.4%)
- Branch: 2435/3250 (74.9%)
- Method: 1721/1975 (87.1%)

Reproduce with `bash ./gradlew clean build jacocoTestReport` and `python3 scripts/quality_summary.py`. Network-tagged tests are not part of the default suite.
Style findings are not test failures; the report is not a claim of zero style defects.

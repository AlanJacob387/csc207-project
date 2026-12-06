#!/usr/bin/env python3
"""Summarize actual JUnit, Checkstyle and JaCoCo XML output; never invent counts."""
import argparse
from collections import Counter
from pathlib import Path
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true', help='Write a short tracked evidence snapshot')
    args = parser.parse_args()
    tests = sorted((ROOT / 'build/test-results/test').glob('TEST-*.xml'))
    if not tests:
        raise SystemExit('No JUnit reports. Run the full build first.')
    totals = Counter()
    for path in tests:
        suite = ET.parse(path).getroot()
        for key in ('tests', 'failures', 'errors', 'skipped'):
            totals[key] += int(suite.get(key, 0))
    if totals['tests'] < 700:
        raise SystemExit(f'Only {totals["tests"]} tests reported; likely a targeted run. Run the full suite.')
    lines = ['# Final verification evidence', '',
             f'JUnit: {totals["tests"]} tests, {totals["failures"]} failures, '
             f'{totals["errors"]} errors, {totals["skipped"]} skipped ({len(tests)} XML suites).', '',
             '| Source set | Java files in report | Findings |', '|---|---:|---:|']
    rules = Counter()
    for source_set in ('main', 'test'):
        path = ROOT / f'build/reports/checkstyle/{source_set}.xml'
        if not path.is_file():
            raise SystemExit(f'Missing {path.relative_to(ROOT)}. Run Checkstyle first.')
        root = ET.parse(path).getroot()
        files = root.findall('file')
        if not files:
            raise SystemExit(f'No source files in {path.relative_to(ROOT)}.')
        findings = root.findall('.//error')
        for finding in findings:
            rules[finding.get('source', 'unknown').split('.')[-1]] += 1
        lines.append(f'| {source_set} | {len(files)} | {len(findings)} |')
    lines += ['', 'Checkstyle findings by rule (all findings remain visible; this is a report-only style baseline):', '']
    lines += [f'- {rule}: {count}' for rule, count in rules.most_common()] or ['- None.']
    coverage = ROOT / 'build/reports/jacoco/test/jacocoTestReport.xml'
    if not coverage.is_file():
        raise SystemExit('Missing JaCoCo XML report. Run jacocoTestReport first.')
    report = ET.parse(coverage).getroot()
    lines += ['', 'JaCoCo coverage (whole production source set):', '']
    for kind in ('LINE', 'BRANCH', 'METHOD'):
        counter = report.find(f"counter[@type='{kind}']")
        if counter is not None:
            covered = int(counter.get('covered', 0))
            missed = int(counter.get('missed', 0))
            percent = 100 * covered / (covered + missed) if covered + missed else 0
            lines.append(f'- {kind.title()}: {covered}/{covered + missed} ({percent:.1f}%)')
    lines += ['', 'Reproduce with `bash ./gradlew clean build jacocoTestReport` and '
              '`python3 scripts/quality_summary.py`. Network-tagged tests are not part of the default suite.',
              'Style findings are not test failures; the report is not a claim of zero style defects.']
    summary = '\n'.join(lines) + '\n'
    print(summary)
    if totals['failures'] or totals['errors']:
        raise SystemExit('The test suite did not pass.')
    if args.write:
        destination = ROOT / 'docs/quality-evidence.md'
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(summary, encoding='utf-8')
        print(f'Wrote {destination.relative_to(ROOT)}. Review before committing.')


if __name__ == '__main__':
    main()

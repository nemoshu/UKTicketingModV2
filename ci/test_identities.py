#!/usr/bin/env python3
"""Collect JUnit test identities from Gradle results and compare them with the retained baseline.

Usage:
  test_identities.py collect MOD_DIR OUT_FILE      write "project:class#name" lines for every executed case
  test_identities.py compare BASELINE ACTUAL       fail if a baseline identity is missing, failed or skipped

Totals alone can hide a lost test behind an added one (Plan 018 section 7.1), so identities are compared.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def collect(mod_dir, out_file):
    rows, problems = [], []
    for results in sorted(Path(mod_dir).glob('*/build/test-results/test')):
        project = results.parent.parent.parent.name
        for report in sorted(results.glob('TEST-*.xml')):
            for case in ET.parse(report).getroot().iter('testcase'):
                identity = f"{project}:{case.get('classname')}#{case.get('name')}"
                if case.find('failure') is not None or case.find('error') is not None:
                    problems.append('FAILED ' + identity)
                elif case.find('skipped') is not None:
                    problems.append('SKIPPED ' + identity)
                rows.append(identity)
    duplicates = sorted({row for row in rows if rows.count(row) > 1})
    Path(out_file).write_text(''.join(row + '\n' for row in sorted(set(rows))))
    print(f'{len(rows)} executed cases, {len(set(rows))} distinct identities')
    for line in problems + ['DUPLICATE ' + d for d in duplicates]:
        print(line)
    return 1 if problems or not rows else 0


def compare(baseline_file, actual_file):
    baseline = {line for line in Path(baseline_file).read_text().splitlines() if line and not line.startswith('#')}
    actual = set(Path(actual_file).read_text().splitlines())
    missing, added = sorted(baseline - actual), sorted(actual - baseline)
    print(f'baseline {len(baseline)}, actual {len(actual)}, missing {len(missing)}, added {len(added)}')
    for identity in missing:
        print('MISSING ' + identity)
    for identity in added:
        print('ADDED ' + identity)
    return 1 if missing else 0


if __name__ == '__main__':
    command, *args = sys.argv[1:]
    sys.exit({'collect': collect, 'compare': compare}[command](*args))

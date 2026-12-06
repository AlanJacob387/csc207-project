#!/usr/bin/env python3
"""A transparent source-level audit, not a full Java dependency analyzer."""
import re
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'src/main/java'
# Preserve line numbers while discarding comments and literal content.
LITERALS = re.compile(r'//[^\n]*|/\*.*?\*/|""".*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', re.S)
REFERENCES = re.compile(r'(?<![\w.])(?:app|view|data_access|interface_adapter|use_case|entity)\.(?:[A-Za-z_]\w*|\*)')
FRAMEWORKS = re.compile(r'(?<![\w.])(?:javax\.swing|java\.awt|java\.sql|org\.json|okhttp3)\b')
PACKAGE = re.compile(r'^\s*package\s+([\w.]+)\s*;', re.M)
OUTER = {
    'entity': {'app', 'view', 'data_access', 'interface_adapter', 'use_case'},
    'use_case': {'app', 'view', 'data_access', 'interface_adapter'},
    'interface_adapter': {'app', 'view', 'data_access'},
    'data_access': {'app', 'view'},
    'view': {'app', 'data_access'},
    'app': set(),
}


def mask(match):
    return ''.join('\n' if c == '\n' else ' ' for c in match.group())


def main():
    sources = sorted(SOURCE.rglob('*.java'))
    if not sources:
        raise SystemExit('No production Java files found.')
    hard, notes = set(), set()
    for path in sources:
        source = LITERALS.sub(mask, path.read_text(encoding='utf-8'))
        package = PACKAGE.search(source)
        if not package:
            hard.add((str(path.relative_to(ROOT)), 1, 'missing package declaration'))
            continue
        layer = package.group(1).split('.')[0]
        if layer not in OUTER:
            hard.add((str(path.relative_to(ROOT)), 1, 'unclassified package: ' + layer))
            continue
        for match in REFERENCES.finditer(source):
            target = match.group().split('.')[0]
            if target in OUTER[layer]:
                # Only report package-qualified names, not common local variables named "view".
                line = source.count('\n', 0, match.start()) + 1
                reference = match.group()
                rest = source[match.end():]
                imported = bool(re.search(r'\bimport\s+(?:static\s+)?$', source[:match.start()].split('\n')[-1]))
                looks_qualified = reference.split('.')[-1][:1].isupper() or bool(re.match(r'\.\w+\.', rest))
                if imported or looks_qualified:
                    hard.add((str(path.relative_to(ROOT)), line, reference))
        if layer in {'entity', 'use_case', 'interface_adapter'}:
            for match in FRAMEWORKS.finditer(source):
                line = source.count('\n', 0, match.start()) + 1
                target = hard if layer in {'entity', 'use_case'} else notes
                target.add((str(path.relative_to(ROOT)), line, match.group()))
    print(f'Architecture scan: {len(sources)} production Java files')
    print(f'Outward dependency candidates: {len(hard)}')
    for path, line, item in sorted(hard):
        print(f'REVIEW {path}:{line}: {item}')
    print(f'Adapter/framework coupling notes: {len(notes)}')
    for path, line, item in sorted(notes):
        print(f'NOTE {path}:{line}: {item}')
    print('Source-level heuristic only; review matches and document intentional framework coupling.')
    return 1 if hard else 0


if __name__ == '__main__':
    sys.exit(main())

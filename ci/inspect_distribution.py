#!/usr/bin/env python3
"""Inspect one target's final distributable (Plan 018 section 7.1).

Usage: inspect_distribution.py REPO_ROOT PROJECT

Checks the exact fabric.mod.json metadata and entry points, that each expected library and the common jar
are nested exactly once, that no class is duplicated across the outer and nested jars, that common carries
no game/loader references, that no test-clock, testing, fixture or evidence content is packaged, that the
third-party notices are complete and match their sources, that the minimum loader and Fabric API versions are the
ones the installed checks use, and that the packaged manual matches user-manual/site byte for byte.
"""
import hashlib
import io
import json
import os
import re
import sys
import zipfile
from pathlib import Path

MODULE_INFO = re.compile(r'(^|/)module-info\.class$')
FORBIDDEN_PATHS = re.compile(r'(round_c_clock|RoundCClock|/testing/|testFixtures|^working/|^evidence/)')
GAME_REFERENCES = (b'net/minecraft/', b'net/fabricmc/', b'com/mojang/')
MANUAL_FILES = ('index.html', 'style.css', 'manual.js')
OUTER_NOTICE = 'META-INF/UKTM-THIRD-PARTY.txt'
COMMON_NOTICES = 'META-INF/uktm-third-party/'
LOADER_URL = re.compile(r'/versions/loader/[^/]+/([^/]+)/')
FABRIC_API_URL = re.compile(r'/fabric-api-([0-9.]+)%2B[^/]*\.jar$')


def main(root, project):
    root = Path(root)
    target = next(t for t in json.loads((root / 'ci/targets.json').read_text())['implemented'] if t['project'] == project)
    version = re.search(r'^mod_version=(.+)$', (root / 'mod/gradle.properties').read_text(), re.M).group(1).strip()
    # UKTM_DISTRIBUTION substitutes another jar for negative controls only; CI never sets it.
    jar_path = Path(os.environ.get('UKTM_DISTRIBUTION') or root / target['distribution'])
    errors, report = [], {'project': project, 'jar': str(target['distribution']),
                          'sha256': hashlib.sha256(jar_path.read_bytes()).hexdigest()}
    outer = zipfile.ZipFile(jar_path)
    names = outer.namelist()

    own_notices = {'META-INF/uktm-own-work/LICENSE.txt': root / 'LICENSE',
                   'META-INF/uktm-own-work/COPYRIGHT-SCOPE.md': root / 'COPYRIGHT-SCOPE.md'}

    def check_own_notices(archive, label):
        for packaged, source in own_notices.items():
            if not source.is_file():
                errors.append(f'{label}: own-work source notice {source.name} is missing')
            elif archive.namelist().count(packaged) != 1:
                errors.append(f'{label}: own-work notice {packaged} must occur exactly once')
            elif archive.read(packaged) != source.read_bytes():
                errors.append(f'{label}: own-work notice {packaged} differs from source')

    check_own_notices(outer, 'outer')
    meta = json.loads(outer.read('fabric.mod.json'))
    if meta.get('license') != 'MIT':
        errors.append(f"fabric.mod.json licence is {meta.get('license')!r}, expected MIT for own work")
    if meta.get('id') != 'uk-ticketing-mod':
        errors.append(f"fabric.mod.json id is {meta.get('id')!r}")
    if meta.get('version') != version:
        errors.append(f"fabric.mod.json version {meta.get('version')!r} differs from mod_version {version!r}")
    if meta.get('depends', {}).get('minecraft') != target['minecraft_dependency']:
        errors.append(f"minecraft dependency is {meta.get('depends', {}).get('minecraft')!r}")
    if meta.get('depends', {}).get('java') != '>=' + target['java']:
        errors.append(f"java dependency is {meta.get('depends', {}).get('java')!r}")
    for dependency, pattern, url in (('fabricloader', LOADER_URL, target['server']['launcher_url']),
                                     ('fabric-api', FABRIC_API_URL, target['server']['fabric_api_url'])):
        tested = pattern.search(url)
        declared_minimum = meta.get('depends', {}).get(dependency)
        if tested is None:
            errors.append(f'no {dependency} version can be read from {url}')
        elif declared_minimum != '>=' + tested.group(1):
            errors.append(f"{dependency} dependency is {declared_minimum!r}, expected '>={tested.group(1)}'")
    for side in ('main', 'client'):
        for entry in meta.get('entrypoints', {}).get(side, []):
            if entry.replace('.', '/') + '.class' not in names:
                errors.append(f'{side} entry point {entry} is not in the outer jar')
    report['entrypoints'] = meta.get('entrypoints')

    def check_third_party(archive, label, folder, expected):
        """The packaged files under folder must be exactly the expected ones, once each, byte for byte."""
        packaged = [n for n in archive.namelist() if n.startswith(folder) and not n.endswith('/')]
        for name in sorted(set(packaged) - set(expected)):
            errors.append(f'{label}: unexpected third-party notice {name}')
        for name, source in sorted(expected.items()):
            if packaged.count(name) != 1:
                errors.append(f'{label}: third-party notice {name} must occur exactly once')
            elif archive.read(name) != source.read_bytes():
                errors.append(f'{label}: third-party notice {name} differs from source')

    check_third_party(outer, 'outer', OUTER_NOTICE,
                      {OUTER_NOTICE: root / 'mod' / project / 'src/main/resources' / OUTER_NOTICE})

    declared = [j['file'].rsplit('/', 1)[-1] for j in meta.get('jars', [])]
    present = [n.rsplit('/', 1)[-1] for n in names if n.startswith('META-INF/jars/') and n.endswith('.jar')]
    report['nested_jars'] = sorted(present)
    for label, listed in (('declared', declared), ('present', present)):
        if sorted(listed) != sorted(target['nested_jars']):
            errors.append(f'{label} nested jars {sorted(listed)} differ from expected {sorted(target["nested_jars"])}')

    owners, nested = {}, {}
    for name in names:
        if name.endswith('.class') and not MODULE_INFO.search(name):
            owners.setdefault(name, []).append('outer')
        if FORBIDDEN_PATHS.search(name):
            errors.append(f'forbidden packaged path in outer jar: {name}')
    for jar_name in present:
        inner = zipfile.ZipFile(io.BytesIO(outer.read('META-INF/jars/' + jar_name)))
        nested[jar_name] = inner
        for name in inner.namelist():
            if name.endswith('.class') and not MODULE_INFO.search(name) and not name.startswith('META-INF/versions/'):
                owners.setdefault(name, []).append(jar_name)
    duplicates = {name: jars for name, jars in owners.items() if len(jars) > 1}
    for name, jars in sorted(duplicates.items())[:20]:
        errors.append(f'duplicate class {name} in {jars}')
    report['duplicate_classes'] = len(duplicates)

    common_name = next((n for n in present if n.startswith('uk-ticketing-common-')), None)
    if common_name is None:
        errors.append('common jar is not nested')
    else:
        common = nested[common_name]
        check_own_notices(common, 'common')
        notices = root / 'mod/common/src/main/resources' / COMMON_NOTICES
        sources = {COMMON_NOTICES + f.relative_to(notices).as_posix(): f for f in notices.rglob('*') if f.is_file()}
        if not sources:
            errors.append('common: no third-party notice sources found')
        check_third_party(common, 'common', COMMON_NOTICES, sources)
        report['third_party_notices'] = len(sources)
        classes = [n for n in common.namelist() if n.endswith('.class')]
        report['common_classes'] = len(classes)
        for name in common.namelist():
            if FORBIDDEN_PATHS.search(name):
                errors.append(f'forbidden packaged path in common: {name}')
        for name in classes:
            data = common.read(name)
            for reference in GAME_REFERENCES:
                if reference in data:
                    errors.append(f'common class {name} references {reference.decode()}')
        manual = {}
        for file in MANUAL_FILES:
            packaged = f'assets/uk-ticketing-mod/web/manual/{file}'
            source = (root / 'user-manual/site' / file).read_bytes()
            if packaged not in common.namelist():
                errors.append(f'manual resource {packaged} is missing from common')
                continue
            same = common.read(packaged) == source
            manual[file] = 'identical' if same else 'DIFFERENT'
            if not same:
                errors.append(f'packaged manual {file} differs from user-manual/site/{file}')
        report['manual'] = manual
        if any(n.startswith('assets/uk-ticketing-mod/web/manual/') for n in names):
            errors.append('manual resources are also packaged in the outer jar')

    report['errors'] = errors
    print(json.dumps(report, indent=1))
    return 1 if errors else 0


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))

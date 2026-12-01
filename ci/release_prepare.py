#!/usr/bin/env python3
"""Release preflight and asset assembly for a tag build (Plan 019 19.5). Standard library only.

  release_prepare.py preflight ROOT TAG
      Checks that TAG is v<mod_version> from mod/gradle.properties, and that release/<version>/ holds RELEASE-NOTES.md
      and shipped-targets.json naming only implemented targets, plus accepted-candidates.json giving, for every
      shipped target, the SHA-256 of the exact jar accepted on an installed client. Both are written after
      installed-client acceptance, so nothing ships by default. Prints the shipped projects as JSON.

  release_prepare.py assemble ROOT TAG DOWNLOADS OUT
      DOWNLOADS holds the distribution-<project> artifacts from the build matrix. For each shipped target, copies
      exactly the jar named by ci/targets.json `distribution` into OUT and refuses if it is missing, misnamed or does not
      carry the version. Adds the pinned example asset from release/<version>/example-bundle-source.json only if
      its bytes and SHA-256 match, adds the own-work licence/scope companions, then writes OUT/SHA256SUMS over every asset.

The ancestry check (the tag must be on main) is done by the workflow with git."""
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path


def fail(message):
    raise SystemExit('release: ' + message)


def version_of(root):
    match = re.search(r'^mod_version=(.+)$', (root / 'mod/gradle.properties').read_text(), re.M)
    if not match:
        fail('mod_version not found in mod/gradle.properties')
    return match[1].strip()


def preflight(root, tag):
    version = version_of(root)
    if tag != 'v' + version:
        fail(f'tag {tag} does not match mod_version {version} (expected v{version})')
    for name in ('LICENSE', 'COPYRIGHT-SCOPE.md'):
        if not (root / name).is_file():
            fail(f'{name} is missing; own-work notices are required before building a release')
    folder = root / 'release' / version
    for name in ('RELEASE-NOTES.md', 'shipped-targets.json', 'accepted-candidates.json'):
        if not (folder / name).is_file():
            fail(f'release/{version}/{name} is missing; nothing ships without it')
    shipped = json.loads((folder / 'shipped-targets.json').read_text())
    implemented = {t['project'] for t in json.loads((root / 'ci/targets.json').read_text())['implemented']}
    if not isinstance(shipped, list) or not shipped or len(set(shipped)) != len(shipped):
        fail('shipped-targets.json must be a non-empty list of distinct projects')
    unknown = sorted(set(shipped) - implemented)
    if unknown:
        fail(f'shipped targets are not implemented in ci/targets.json: {unknown}')
    # Release condition (AS 6975471791): each shipped jar must be byte-identical to the jar accepted on a client.
    accepted = json.loads((folder / 'accepted-candidates.json').read_text())
    if not isinstance(accepted, dict):
        fail('accepted-candidates.json must map each shipped project to the SHA-256 of its accepted candidate jar')
    for project in shipped:
        if not re.fullmatch(r'[0-9a-f]{64}', str(accepted.get(project, ''))):
            fail(f'accepted-candidates.json has no accepted candidate SHA-256 for shipped target {project}')
    return version, shipped


def sha256(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def assemble(root, tag, downloads, out):
    version, shipped = preflight(root, tag)
    accepted = json.loads((root / 'release' / version / 'accepted-candidates.json').read_text())
    targets = {t['project']: t for t in json.loads((root / 'ci/targets.json').read_text())['implemented']}
    out.mkdir(parents=True, exist_ok=False)
    for project in shipped:
        name = Path(targets[project]['distribution']).name
        if version not in name:
            fail(f'{project}: distribution {name} does not carry version {version}')
        found = sorted((downloads / f'distribution-{project}').glob('*.jar'))
        if [p.name for p in found] != [name]:
            fail(f'{project}: expected exactly {name} from the build, found {[p.name for p in found]}')
        built = sha256(found[0])
        if built != accepted[project]:
            fail(f'{project}: built {name} SHA-256 {built} is not the installed-client accepted candidate '
                 f'{accepted[project]}; compare entries (including nested jars) and obtain an explicit '
                 f're-acceptance decision before releasing')
        shutil.copyfile(found[0], out / name)
    pin_file = root / 'release' / version / 'example-bundle-source.json'
    if pin_file.is_file():
        pin = json.loads(pin_file.read_text())
        source = root / pin['source_path']
        data = source.read_bytes()
        if len(data) != pin['bytes'] or hashlib.sha256(data).hexdigest() != pin['sha256']:
            fail(f'example asset {pin["source_path"]} does not match its pinned size and SHA-256')
        (out / pin['asset_name']).write_bytes(data)
    shutil.copyfile(root / 'LICENSE', out / 'LICENSE-UKTM.txt')
    shutil.copyfile(root / 'COPYRIGHT-SCOPE.md', out / 'COPYRIGHT-SCOPE.md')
    assets = sorted(p.name for p in out.iterdir())
    (out / 'SHA256SUMS').write_text(''.join(f'{sha256(out / n)}  {n}\n' for n in assets))
    print(json.dumps({'version': version, 'shipped': shipped, 'assets': assets + ['SHA256SUMS']}, indent=1))


if __name__ == '__main__':
    command, args = sys.argv[1], sys.argv[2:]
    if command == 'preflight':
        print(json.dumps(preflight(Path(args[0]).resolve(), args[1])[1]))
    elif command == 'assemble':
        assemble(Path(args[0]).resolve(), args[1], Path(args[2]).resolve(), Path(args[3]).resolve())
    else:
        fail('usage: release_prepare.py preflight ROOT TAG | assemble ROOT TAG DOWNLOADS OUT')

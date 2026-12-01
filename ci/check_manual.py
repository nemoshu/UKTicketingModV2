#!/usr/bin/env python3
"""In-tree user-manual synchronization check (Plan 019 19.5; replaces the cross-branch manifest comparison).

Run from the repository root: python3 ci/check_manual.py .   (needs markdown-it-py, as user-manual/build_manual.py does)

1. Freshness: rebuilding the manual from user-manual/content into a scratch copy reproduces the committed
   user-manual/site/index.html and manifest.sha256 byte for byte. The working tree is never written.
2. Manifest: user-manual/site/manifest.sha256 equals the payload hash of the committed site files.
3. Links into the manual: every `manual/#anchor` in the web templates and servlet names an id that exists in the
   committed manual page, so in-game web pages cannot link to a missing section.

The packaged copy of the site inside every jar is checked separately by ci/inspect_distribution.py and the installed
smoke in the build matrix. Standard library apart from what the manual build itself imports."""
import hashlib
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

LINK_SOURCES = ('mod/common/src/main/resources/assets/uk-ticketing-mod/web/templates',
                'mod/common/src/main/java/uk/co/nemoshu/uk_ticketing_mod/web')
MANUAL_LINK = re.compile(r'manual/#([A-Za-z0-9_-]+)')


def payload_hash(site, names):
    digest = hashlib.sha256()
    for name in names:
        digest.update(name.encode('utf-8'))
        digest.update(b'\0')
        digest.update((site / name).read_bytes())
        digest.update(b'\0')
    return digest.hexdigest()


def main(root):
    root = Path(root).resolve()
    manual, errors = root / 'user-manual', []
    site = manual / 'site'

    with tempfile.TemporaryDirectory() as scratch:
        copy = Path(scratch) / 'user-manual'
        shutil.copytree(manual, copy, ignore=shutil.ignore_patterns('__pycache__'))
        build = subprocess.run([sys.executable, str(copy / 'build_manual.py')], capture_output=True, text=True)
        if build.returncode:
            errors.append('manual build failed: ' + (build.stderr or build.stdout).strip()[-2000:])
        else:
            for name in ('index.html', 'manifest.sha256'):
                if (copy / 'site' / name).read_bytes() != (site / name).read_bytes():
                    errors.append(f'user-manual/site/{name} is stale: rebuild with python3 user-manual/build_manual.py and commit')
        names = re.search(r'PAYLOAD_FILES\s*=\s*\(([^)]*)\)', (manual / 'build_manual.py').read_text())
        payload = tuple(re.findall(r'"([^"]+)"', names[1])) if names else ()

    if not payload:
        errors.append('could not read PAYLOAD_FILES from user-manual/build_manual.py')
    else:
        recorded = (site / 'manifest.sha256').read_text(encoding='ascii').strip()
        if recorded != payload_hash(site, payload):
            errors.append('user-manual/site/manifest.sha256 does not match the committed site payload')

    page = (site / 'index.html').read_text(encoding='utf-8')
    ids = set(re.findall(r'\bid="([^"]+)"', page))
    links = 0
    for base in LINK_SOURCES:
        for path in sorted((root / base).rglob('*')):
            if path.is_file() and path.suffix in ('.html', '.java'):
                for anchor in MANUAL_LINK.findall(path.read_text(encoding='utf-8')):
                    links += 1
                    if anchor not in ids:
                        errors.append(f'{path.relative_to(root)} links to manual/#{anchor}, which the manual does not define')

    print(f'manual: payload {", ".join(payload)}; {len(ids)} ids; {links} links from web templates/servlet checked')
    for error in errors:
        print('ERROR: ' + error)
    return 1 if errors else 0


if __name__ == '__main__':
    raise SystemExit(main(sys.argv[1] if len(sys.argv) > 1 else '.'))

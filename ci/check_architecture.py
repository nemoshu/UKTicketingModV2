#!/usr/bin/env python3
"""Direct source check of the Architecture Specification (area 10): modules, layers and test placement.

Usage: python3 ci/check_architecture.py MOD_DIR [--targets PATH] [--json]

Scans the Java sources of mod/common (main, test, testFixtures) and of each adapter listed under
`implemented` in ci/targets.json (main, test); the target list defaults to MOD_DIR/../ci/targets.json.
Membership is by Gradle project and source set, and the layer of shared production code is by package.
It resolves direct references only: imports, static and wildcard imports, fully qualified names and
same-package simple names. It is not a dependency-closure test and cannot see runtime lookup or resources.

The test clock agent sets (roundCClock, roundCClockPackaging) are reported separately and their internals
are not scanned; references into their reserved packages are checked. Any other source set, such as
testPlayer, and any mc-* directory that is not an implemented target, is reported and not scanned.

Exit status: 0 pass; 1 violations; 2 incomplete check (a supported module or implemented adapter is
missing, a scanned set is below its minimum size, or the target list, a source or a source directory
cannot be read or decoded, or a directory the scan depends on cannot be listed).
"""
import json
import os
import re
import sys
from pathlib import Path

BASE = 'uk.co.nemoshu.uk_ticketing_mod'
LAYERS = ('core', 'presentation', 'minecraft', 'web')
SUPPORTED = ()  # implemented adapters, set by check() from ci/targets.json
ADAPTER_NAME = re.compile(r'^mc-[0-9][0-9.]*$')
GAME = re.compile(r'\b(?:net\.minecraft|net\.fabricmc|com\.mojang|org\.spongepowered)\.[A-Za-z_]')

COMMON_ALLOWED = {
    'core': {'core'},
    'presentation': {'core', 'presentation'},
    'minecraft': {'core', 'presentation', 'minecraft'},
    'web': {'core', 'presentation', 'minecraft', 'web'},
}
COMMON_EXCEPTIONS = {
    ('minecraft.service.PomJourneyHistoryProjector', 'web.display.DisplaySurface'),
    ('minecraft.service.PomJourneyHistoryProjector', 'web.display.LocationDisplayNameResolver'),
}
ADAPTER_WEB_EXCEPTIONS = {
    ('minecraft.web.MinecraftWebServerLifecycle', 'web.WebTicketingServer'),
    ('minecraft.service.ServerTicketingServices', 'web.service.WebTicketingServices'),
    ('minecraft.service.ServerTicketingServices', 'web.display.FareDataLocationDisplayNameResolver'),
    ('minecraft.service.MinecraftPomService', 'web.display.LocationDisplayNameResolver'),
    ('minecraft.network.DeviceConfigurationPayloads', 'web.service.AdminPublishedFareDataReferences'),
}
CLOCK_SETS = ('roundCClock', 'roundCClockPackaging')
RESERVED = {'uk.co.nemoshu.uktm_round_c_clock': 'roundCClock',
            'uk.co.nemoshu.uktm_round_c_packaging': 'roundCClockPackaging'}
RESERVED_REF = re.compile(r'\b(uk\.co\.nemoshu\.uktm_round_c_(?:clock|packaging))\b(?:\.([A-Z]\w*))?')
SCANNED_SETS = {'common': ('main', 'test', 'testFixtures'), 'adapter': ('main', 'test')}
# Minimum file counts per scanned source set: a smaller set means the scan is not trustworthy.
MIN_FILES = {('common', 'main'): 50, ('common', 'test'): 20, ('common', 'testFixtures'): 1,
             ('adapter', 'main'): 10, ('adapter', 'test'): 5}

EDGES = []  # (module, source set, source class, target class) for every resolved project reference

IMPORT = re.compile(r'^\s*import\s+(static\s+)?([\w.]+?)(\.\*)?\s*;', re.M)
PACKAGE = re.compile(r'^\s*package\s+([\w.]+)\s*;', re.M)
FQN = re.compile(r'\b' + re.escape(BASE) + r'((?:\.[a-z_][a-z0-9_]*)+)\.([A-Z]\w*)')
IDENT = re.compile(r'\b[A-Z]\w*\b')


def strip(text):
    """Blank out comments, string/char literals and text blocks, keeping line structure."""
    out, i, n = [], 0, len(text)
    while i < n:
        c = text[i]
        if text.startswith('//', i):
            j = text.find('\n', i)
            i = n if j < 0 else j
        elif text.startswith('/*', i):
            j = text.find('*/', i + 2)
            j = n if j < 0 else j + 2
            out.append(re.sub(r'[^\n]', ' ', text[i:j]))
            i = j
        elif text.startswith('"""', i):
            j = text.find('"""', i + 3)
            j = n if j < 0 else j + 3
            out.append(re.sub(r'[^\n]', ' ', text[i:j]))
            i = j
        elif c in '"\'':
            j = i + 1
            while j < n and text[j] != c and text[j] != '\n':
                j += 2 if text[j] == '\\' else 1
            out.append(' ' * (j + 1 - i))
            i = j + 1
        else:
            out.append(c)
            i += 1
    return ''.join(out)


def rel(fqcn):
    return fqcn[len(BASE) + 1:] if fqcn.startswith(BASE + '.') else fqcn


def layer_of(relname):
    head = relname.split('.', 1)[0]
    return head if head in LAYERS else None


def kind(module):
    return 'common' if module == 'common' else 'adapter'


def visible(module, sset):
    """Source sets a source in (module, sset) compiles against."""
    if module == 'common':
        return {'main': {('common', 'main')},
                'testFixtures': {('common', 'main'), ('common', 'testFixtures')},
                'test': {('common', 'main'), ('common', 'testFixtures'), ('common', 'test')}}[sset]
    return {'main': {('common', 'main'), (module, 'main')},
            'test': {('common', 'main'), ('common', 'testFixtures'), (module, 'main'), (module, 'test'),
                     (module, 'roundCClock')}}[sset]


def reserved_prefix(name):
    return next((p for p in RESERVED if name == p or name.startswith(p + '.')), None)


def java_files(root, mod_dir, unreadable):
    """All .java files under root; a directory that cannot be listed is recorded, not skipped."""
    if not root.is_dir():
        return []
    found = []

    def failed(e):
        where = Path(e.filename).relative_to(mod_dir) if e.filename else root.relative_to(mod_dir)
        unreadable.append(f'{where} (directory): {type(e).__name__}')
    for d, _, names in os.walk(root, onerror=failed):
        found += [Path(d) / n for n in names if n.endswith('.java')]
    return sorted(found)


def listing(path, mod_dir, unreadable):
    """Entries of a directory the scan depends on; a directory that cannot be listed is recorded, not skipped."""
    try:
        return sorted(path.iterdir())
    except FileNotFoundError:
        return []
    except OSError as e:
        unreadable.append(f'{path.relative_to(mod_dir) if path != mod_dir else "mod"} (directory): {type(e).__name__}')
        return []


def is_dir(path, mod_dir, unreadable):
    try:
        path.stat()
    except FileNotFoundError:
        return False
    except OSError as e:
        unreadable.append(f'{path.relative_to(mod_dir)} (directory): {type(e).__name__}')
        return False
    return path.is_dir()


def scan(mod_dir, unreadable):
    mod_dir = Path(mod_dir)
    sets, skipped = {}, []
    present = {d.name for d in listing(mod_dir, mod_dir, unreadable) if d.is_dir()} if mod_dir.is_dir() else set()
    for name in sorted(present):
        d = mod_dir / name
        if name == 'common' or name in SUPPORTED:
            listing(d, mod_dir, unreadable)  # the module root itself must be listable
            src = d / 'src'
            for ss_dir in listing(src, mod_dir, unreadable) if is_dir(src, mod_dir, unreadable) else []:
                java = ss_dir / 'java'
                if ss_dir.name in SCANNED_SETS[kind(name)] or (kind(name) == 'adapter' and ss_dir.name in CLOCK_SETS):
                    sets[(name, ss_dir.name)] = java_files(java, mod_dir, unreadable)
                elif not os.access(ss_dir, os.R_OK | os.X_OK):
                    unreadable.append(f'{ss_dir.relative_to(mod_dir)} (source set): cannot be identified')
                elif next(ss_dir.rglob('*.java'), None) is not None:
                    skipped.append(f'{name}/src/{ss_dir.name}')
        elif name.startswith('mc-'):
            skipped.append(f'{name} (not an implemented target)')
        elif next(d.rglob('*.java'), None) is not None:
            skipped.append(name)
    files, classes = {}, {}
    for key, paths in sets.items():
        for p in paths:
            try:
                raw = p.read_text(encoding='utf-8')
            except (OSError, UnicodeDecodeError) as e:
                unreadable.append(f'{p.relative_to(mod_dir)}: {type(e).__name__}')
                continue
            pk = PACKAGE.search(raw)
            pkg = pk.group(1) if pk else ''
            r = rel(f'{pkg}.{p.stem}' if pkg else p.stem)
            files[key + (r,)] = (p, pkg, raw)
            classes.setdefault(r, set()).add(key)
    return present, sets, skipped, files, classes


def crosses(module, src_layer, package, classes):
    """Whether a production wildcard import of a project package crosses a layer or module boundary (s.3(4))."""
    if module == 'common':
        return layer_of(package) != src_layer
    members = [owners for name, owners in classes.items()
               if name.rsplit('.', 1)[0] == package and name.count('.') == package.count('.') + 1]
    modules = {om for owners in members for om, _ in owners}
    return module not in modules or 'common' in modules  # not its own package, or one shared with common


def describe(owners):
    return sorted(f'{m}:{s}' for m, s in owners)


def implemented_targets(path, shown):
    """Implemented and planned adapter projects from ci/targets.json; raises ValueError if unusable."""
    try:
        data = json.loads(Path(path).read_text(encoding='utf-8'))
    except (OSError, UnicodeDecodeError, ValueError) as e:
        raise ValueError(f'target list {shown} cannot be read ({type(e).__name__})')
    impl = data.get('implemented') if isinstance(data, dict) else None
    if not isinstance(impl, list) or not impl:
        raise ValueError(f'target list {shown} has no implemented targets')
    names = []
    for t in impl:
        n = t.get('project') if isinstance(t, dict) else None
        if not isinstance(n, str) or not ADAPTER_NAME.match(n):
            raise ValueError(f'target list {shown} has an implemented entry without a valid adapter project: {t!r:.80}')
        names.append(n)
    if len(set(names)) != len(names):
        raise ValueError(f'target list {shown} lists an implemented project twice')
    planned = [t.get('project') for t in data.get('planned') or [] if isinstance(t, dict)]
    return tuple(sorted(names)), planned


def check(mod_dir, targets=None):
    global SUPPORTED
    mod_dir = Path(mod_dir)
    targets = Path(targets) if targets else mod_dir.parent / 'ci' / 'targets.json'
    shown = 'ci/targets.json' if targets == mod_dir.parent / 'ci' / 'targets.json' else targets.name
    errors, notes, adapter_web, common_web = [], [], {}, []
    EDGES.clear()
    try:
        SUPPORTED, planned = implemented_targets(targets, shown)
    except ValueError as e:
        SUPPORTED = ()
        return 2, [f'control: {e}'], notes, {}, []
    notes.append(f'implemented (scanned): {", ".join(SUPPORTED)}; planned (not scanned): {", ".join(planned) or "none"}')
    unreadable = []
    present, sets, skipped, files, classes = scan(mod_dir, unreadable)
    for u in unreadable:
        errors.append(f'control: unreadable or undecodable input {u}')
    for m in ('common',) + SUPPORTED:
        if m not in present:
            errors.append(f'control: {"shared module" if m == "common" else "implemented adapter"} mod/{m} is missing'
                          + ('' if m == 'common' else ' from the source check'))
            continue
        for ss in SCANNED_SETS[kind(m)]:
            n = len(sets.get((m, ss), []))
            need = MIN_FILES[(kind(m), ss)]
            if n < need:
                errors.append(f'control: {m}/src/{ss} has {n} Java files (< {need}); scan is not trustworthy')
    if errors:
        return 2, errors, notes, {}, []
    by_pkg = {}
    for (m, ss, r) in files:
        by_pkg.setdefault((m, ss, r.rsplit('.', 1)[0] if '.' in r else ''), set()).add(r.rsplit('.', 1)[-1])

    for (m, ss, r), (p, pkg, raw) in sorted(files.items()):
        if ss in CLOCK_SETS:
            continue  # area 7 internals: reported separately, not scanned
        where = f'{m}/src/{ss}:{p.relative_to(mod_dir / m / "src" / ss / "java")}'
        body = strip(raw)
        vis = visible(m, ss)
        production = ss == 'main'
        src_layer = layer_of(r) if m == 'common' else 'adapter'
        if m == 'common' and production and src_layer is None:
            errors.append(f'{where}: common production class outside the layers {LAYERS}: {r}')
            continue
        refs = set()
        wild_pkgs, single_names = set(), set()
        own_ok = m != 'common' and ss == 'test'  # only a target's own src/test may use its clock agent
        res_body = PACKAGE.sub('', body, count=1)
        if reserved_prefix(pkg) and not own_ok:
            errors.append(f'{where}: declared in reserved test-agent package {pkg}')
        for st, name, wild in IMPORT.findall(body):
            rp = reserved_prefix(name)
            if rp:
                if wild and not (own_ok and RESERVED[rp] == 'roundCClock'):
                    errors.append(f'{where}: wildcard import of reserved package {name}.*')
                elif not wild:
                    parts = name.split('.')
                    idx = next((i for i, x in enumerate(parts) if x[:1].isupper()), None)
                    refs.add('.'.join(parts[:idx + 1]) if idx is not None else name)
                continue
            if not name.startswith(BASE + '.'):
                continue
            rn = rel(name)
            if wild and rn.split('.')[-1][:1].islower():
                if production and crosses(m, src_layer, rn, classes):
                    errors.append(f'{where}: wildcard import of project package {rn}.* crosses a boundary')
                wild_pkgs.add(rn)
                continue
            if not st and not wild:
                single_names.add(rn.rsplit('.', 1)[-1])
            parts = rn.split('.')
            idx = next((i for i, s in enumerate(parts) if s[:1].isupper()), None)
            if idx is not None:
                refs.add('.'.join(parts[:idx + 1]))
        for pk2, cls in FQN.findall(body):
            refs.add(pk2[1:] + '.' + cls)
        for rp, cls2 in RESERVED_REF.findall(res_body):
            refs.add(f'{rp}.{cls2}' if cls2 else rp)
        own_pkg = rel(pkg) if pkg.startswith(BASE) else pkg
        visible_names = set().union(*(by_pkg.get((vm, vs, own_pkg), set()) for vm, vs in vis))
        idents = set(IDENT.findall(body))
        own_names = by_pkg.get((m, ss, own_pkg), set())
        for (om, oss) in sets:
            if (om, oss) == (m, ss):
                continue
            # Same-package simple names: from another visible source set (recorded as an edge and
            # checked), or declared only in a source set this one cannot see (a violation).
            names = by_pkg.get((om, oss, own_pkg), set()) - own_names
            if (om, oss) not in vis:
                names -= visible_names
            for name in names:
                if name in idents:
                    refs.add(f'{own_pkg}.{name}')
        # Names brought in by a project wildcard import: a single-type import or a visible class of the
        # same package takes precedence (JLS 6.4.1); otherwise every wildcard match is a reference.
        for wp in wild_pkgs:
            declared = set().union(*(names for (om, oss, pk), names in by_pkg.items() if pk == wp))
            for name in (declared & idents) - single_names - visible_names - own_names:
                refs.add(f'{wp}.{name}')
        if m == 'common' and GAME.search(body):
            errors.append(f'{where}: common {"production" if production else ss} code references a game/loader '
                          f'class ({GAME.search(body).group(0)}…)')
        for t in sorted(refs):
            rp = reserved_prefix(t)
            if rp:
                owners = classes.get(t, set())
                EDGES.append((m, ss, r, t))
                if own_ok and RESERVED[rp] == 'roundCClock' and (not owners or (m, 'roundCClock') in owners):
                    continue
                why = ('the packaging helper is only for preparing the test agent' if RESERVED[rp] == 'roundCClockPackaging'
                       else 'only the target\'s own src/test may use its clock agent')
                errors.append(f'{where}: references reserved {t} ({describe(owners) or "package"}): {why}')
                continue
            owners = classes.get(t)
            if not owners:
                continue
            EDGES.append((m, ss, r, t))
            if not owners & vis:
                if production and any(s in ('test', 'testFixtures') for _, s in owners):
                    why = 'production code uses test code'
                elif all(om != 'common' for om, _ in owners):
                    why = 'common code uses adapter code' if m == 'common' else 'requires another adapter'
                else:
                    why = 'not visible to this source set'
                errors.append(f'{where}: references {t} ({describe(owners)}): {why}')
                continue
            if not production or ('common', 'main') not in owners:
                continue
            tl = layer_of(t)
            if m == 'common':
                if tl in COMMON_ALLOWED[src_layer]:
                    continue
                if (r, t) in COMMON_EXCEPTIONS:
                    common_web.append((r, t))
                    continue
                errors.append(f'{where}: {src_layer} -> {tl} ({t}) is not an allowed direction')
            elif tl == 'web':
                if (r, t) in ADAPTER_WEB_EXCEPTIONS:
                    adapter_web.setdefault(m, set()).add((r, t))
                    continue
                errors.append(f'{where}: adapter -> web ({t}) is not a named exception')
    baseline = {m: {'web_files': len({a for a, _ in adapter_web.get(m, set())}),
                    'web_pairs': len(adapter_web.get(m, set()))} for m in SUPPORTED}
    notes.append('scanned ' + ', '.join(f'{m}/{s}={len(v)}' for (m, s), v in sorted(sets.items()) if s not in CLOCK_SETS))
    notes.append('test clock agent (area 7), reported, not scanned: ' + ', '.join(
        f'{m}/{s}={len(v)}' for (m, s), v in sorted(sets.items()) if s in CLOCK_SETS))
    if skipped:
        notes.append(f'not scanned: {", ".join(skipped)}')
    return (1 if errors else 0), errors, notes, baseline, sorted(set(common_web))


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    targets = argv[argv.index('--targets') + 1] if '--targets' in argv else None
    code, errors, notes, baseline, common_web = check(argv[1], targets)
    if '--json' in argv:
        print(json.dumps({'status': code, 'errors': errors, 'notes': notes,
                          'adapter_web': baseline, 'common_minecraft_to_web': common_web}, indent=1))
    else:
        for n in notes:
            print('note:', n)
        for m, b in baseline.items():
            print(f'baseline: {m}: {b["web_files"]} files, {b["web_pairs"]} named adapter->web references')
        files = sorted({a for a, _ in common_web})
        print(f'baseline: common minecraft->web: {len(files)} file(s) {files}, {len(common_web)} reference(s)')
        for e in errors:
            print('ERROR:', e)
        print('result:', {0: 'pass', 1: 'FAIL', 2: 'SCAN FAILURE'}[code])
    return code


if __name__ == '__main__':
    sys.exit(main(sys.argv))

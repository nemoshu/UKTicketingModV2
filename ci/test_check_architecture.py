#!/usr/bin/env python3
"""Tests of ci/check_architecture.py. Usage: test_check_architecture.py MOD_DIR WORK_DIR

MOD_DIR/../ci/targets.json must exist. Each case copies the sources and build files of MOD_DIR, and the
target list, into WORK_DIR/<case>/{mod,ci}, applies one change and checks the result. CI runs it as
`python3 ci/test_check_architecture.py mod "$RUNNER_TEMP/architecture"`.
"""
import json
import os
import shutil
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_architecture as arch_check  # noqa: E402

B = 'uk.co.nemoshu.uk_ticketing_mod'
P = 'java/uk/co/nemoshu/uk_ticketing_mod'
FIX = f'{B}.testing.FareDataFixtures'


def reset(path):
    if path.exists():
        subprocess.run(['chmod', '-R', 'u+rwx', str(path)], check=True)
        shutil.rmtree(path)


def copy_tree(src, dst):
    """Portable copy of the Java sources and build files only (no build outputs), so a case stays cheap on Linux CI."""
    def ignore(directory, names):
        return [n for n in names if n in ('build', '.gradle', 'run', 'logs', 'out')
                or (Path(directory, n).is_file() and not n.endswith(('.java', '.gradle', '.json', '.properties')))]
    shutil.copytree(src, dst, ignore=ignore)


def clone(src, dst):
    """Clone MOD_DIR to dst (a .../mod directory) and its target list to dst/../ci/targets.json."""
    reset(dst.parent)
    dst.parent.mkdir(parents=True)
    copy_tree(src, dst)
    (dst.parent / 'ci').mkdir()
    shutil.copyfile(src.parent / 'ci' / 'targets.json', dst.parent / 'ci' / 'targets.json')


def write(root, module, relpath, text, sset='main'):
    p = root / module / 'src' / sset / P / relpath
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding='utf-8')


def prepend_import(root, module, relpath, line, sset='main'):
    p = root / module / 'src' / sset / P / relpath
    s = p.read_text(encoding='utf-8')
    i = s.index(';', s.index('package ')) + 1
    p.write_text(s[:i] + '\n' + line + '\n' + s[i:], encoding='utf-8')


def copy_to(root, src_module, src_set, relpath, dst_module, dst_set):
    a = root / src_module / 'src' / src_set / P / relpath
    b = root / dst_module / 'src' / dst_set / P / relpath
    b.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(a, b)


CLK = 'uk.co.nemoshu.uktm_round_c_clock'
PKG = 'uk.co.nemoshu.uktm_round_c_packaging'


def write_raw(root, module, sset, pkg, name, body='', imports=''):
    p = root / module / 'src' / sset / 'java' / pkg.replace('.', '/') / f'{name}.java'
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(f'package {pkg};\n{imports}\npublic final class {name} {{\n{body}\n}}\n', encoding='utf-8')


def cls(pkg, name, body='', imports=''):
    return f'package {B}.{pkg};\n{imports}\npublic final class {name} {{\n{body}\n}}\n'


def empty_set(root, module, sset):
    d = root / module / 'src' / sset / 'java'
    shutil.rmtree(d)
    d.mkdir()


NEG = [
    # Production layers and named exceptions.
    ('core -> web (import)', lambda r: write(r, 'common', 'core/common/ArchProbe.java',
        cls('core.common', 'ArchProbe', imports=f'import {B}.web.WebTicketingServer;'))),
    ('core -> shared minecraft (fully qualified, no import)', lambda r: write(r, 'common', 'core/common/ArchProbe.java',
        cls('core.common', 'ArchProbe', f'  {B}.minecraft.service.PomHistoryRow row;'))),
    ('core -> presentation (import)', lambda r: write(r, 'common', 'core/common/ArchProbe.java',
        cls('core.common', 'ArchProbe', imports=f'import {B}.presentation.UkDateDisplay;'))),
    ('presentation -> web', lambda r: write(r, 'common', 'presentation/ArchProbe.java',
        cls('presentation', 'ArchProbe', imports=f'import {B}.web.WebTicketingServer;'))),
    ('presentation -> shared minecraft', lambda r: write(r, 'common', 'presentation/ArchProbe.java',
        cls('presentation', 'ArchProbe', f'  {B}.minecraft.service.PomHistoryRow row;'))),
    ('common -> game class, fully qualified without import', lambda r: write(r, 'common', 'web/ArchProbe.java',
        cls('web', 'ArchProbe', '  net.minecraft.world.level.Level level;'))),
    ('common -> loader class import', lambda r: write(r, 'common', 'core/common/ArchProbe.java',
        cls('core.common', 'ArchProbe', imports='import net.fabricmc.api.ModInitializer;'))),
    ('common -> adapter-only class, fully qualified', lambda r: write(r, 'common', 'web/ArchProbe.java',
        cls('web', 'ArchProbe', f'  {B}.minecraft.network.PomPayloads p;'))),
    ('common -> adapter-only class, same package simple name', lambda r: write(r, 'common', 'minecraft/network/ArchProbe.java',
        cls('minecraft.network', 'ArchProbe', '  PomPayloads p;'))),
    ('another shared minecraft class -> web.display.DisplaySurface', lambda r: write(r, 'common', 'minecraft/service/ArchProbe.java',
        cls('minecraft.service', 'ArchProbe', imports=f'import {B}.web.display.DisplaySurface;'))),
    ('projector -> a third web type', lambda r: prepend_import(r, 'common', 'minecraft/service/PomJourneyHistoryProjector.java',
        f'import {B}.web.WebTicketingServer;')),
    ('another adapter -> web pair', lambda r: write(r, 'mc-1.20.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {B}.web.WebTicketingServer;'))),
    ('allowed adapter class -> an unlisted web type', lambda r: prepend_import(r, 'mc-26.3', 'minecraft/web/MinecraftWebServerLifecycle.java',
        f'import {B}.web.service.WebTicketingServices;')),
    ('allowed class name in a different adapter package', lambda r: write(r, 'mc-1.20.1', 'minecraft/block/MinecraftPomService.java',
        cls('minecraft.block', 'MinecraftPomService', imports=f'import {B}.web.display.LocationDisplayNameResolver;'))),
    ('adapter static import from web', lambda r: write(r, 'mc-1.21.11', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import static {B}.web.WebTicketingServer.start;'))),
    ('adapter wildcard import of web', lambda r: write(r, 'mc-1.21.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {B}.web.*;'))),
    ('adapter -> class only in another target (fully qualified)', lambda r: write(r, 'mc-1.20.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', f'  {B}.minecraft.adapter.CardIdentityCodecs c;'))),
    ('adapter -> class only in another target (same package)', lambda r: write(r, 'mc-1.20.1', 'minecraft/adapter/ArchProbe.java',
        cls('minecraft.adapter', 'ArchProbe', '  CardIdentityCodecs c;'))),
    ('common class outside the four layers', lambda r: write(r, 'common', 'misc/ArchProbe.java',
        cls('misc', 'ArchProbe'))),
    # Tests and fixtures.
    ('common test -> game class', lambda r: write(r, 'common', 'core/common/ArchProbeTest.java',
        cls('core.common', 'ArchProbeTest', imports='import net.minecraft.world.level.Level;'), 'test')),
    ('common fixture -> adapter class', lambda r: write(r, 'common', 'testing/ArchProbeFixture.java',
        cls('testing', 'ArchProbeFixture', f'  {B}.minecraft.service.MinecraftPomService s;'), 'testFixtures')),
    ('common fixture -> loader class', lambda r: write(r, 'common', 'testing/ArchProbeFixture.java',
        cls('testing', 'ArchProbeFixture', imports='import net.fabricmc.loader.api.FabricLoader;'), 'testFixtures')),
    ('adapter-local test moved into common test (PomZoneRangeFormatterTest)', lambda r: copy_to(
        r, 'mc-1.20.1', 'test', 'minecraft/service/PomZoneRangeFormatterTest.java', 'common', 'test')),
    ('common production -> shared fixture', lambda r: write(r, 'common', 'web/ArchProbe.java',
        cls('web', 'ArchProbe', imports=f'import {FIX};'))),
    ('common production -> common test class', lambda r: (
        write(r, 'common', 'web/ArchProbeHelperTest.java', cls('web', 'ArchProbeHelperTest'), 'test'),
        write(r, 'common', 'web/ArchProbe.java', cls('web', 'ArchProbe', '  ArchProbeHelperTest t;'))))
    ,
    ('adapter production -> shared fixture', lambda r: write(r, 'mc-26.3', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {FIX};'))),
    ('adapter test -> class only in another target', lambda r: write(r, 'mc-1.20.1', 'minecraft/adapter/ArchProbeTest.java',
        cls('minecraft.adapter', 'ArchProbeTest', '  CardIdentityCodecs c;'), 'test')),
    ('adapter test -> another target test class', lambda r: (
        write(r, 'mc-26.3', 'minecraft/block/ArchProbeOnlyTest.java', cls('minecraft.block', 'ArchProbeOnlyTest'), 'test'),
        write(r, 'mc-1.20.1', 'minecraft/block/ArchProbeTest.java',
              cls('minecraft.block', 'ArchProbeTest', '  ArchProbeOnlyTest t;'), 'test'))),
    ('adapter test -> common test (not a fixture)', lambda r: (
        write(r, 'common', 'core/common/ArchProbeSharedTest.java', cls('core.common', 'ArchProbeSharedTest'), 'test'),
        write(r, 'mc-1.21.1', 'minecraft/block/ArchProbeTest.java',
              cls('minecraft.block', 'ArchProbeTest', f'  {B}.core.common.ArchProbeSharedTest t;'), 'test'))),
    # Test clock agent (area 7) reserved packages.
    ('adapter production -> clock agent, fully qualified', lambda r: write(r, 'mc-1.20.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', f'  {CLK}.RoundCTestClock c;'))),
    ('adapter production -> packaging helper (import)', lambda r: write(r, 'mc-26.3', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {PKG}.RelocateClockAsm;'))),
    ('adapter production -> clock agent wildcard import', lambda r: write(r, 'mc-1.21.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {CLK}.*;'))),
    ('common production -> clock agent (import)', lambda r: write(r, 'common', 'web/ArchProbe.java',
        cls('web', 'ArchProbe', imports=f'import {CLK}.RoundCTestClock;'))),
    ('shared fixture -> clock agent', lambda r: write(r, 'common', 'testing/ArchProbeFixture.java',
        cls('testing', 'ArchProbeFixture', f'  {CLK}.RoundCClockControl c;'), 'testFixtures')),
    ('adapter test -> packaging helper (import)', lambda r: write(r, 'mc-1.21.11', 'minecraft/block/ArchProbeTest.java',
        cls('minecraft.block', 'ArchProbeTest', imports=f'import {PKG}.RelocateClockAsm;'), 'test')),
    ('adapter test -> packaging helper (fully qualified)', lambda r: write(r, 'mc-1.20.1', 'minecraft/block/ArchProbeTest.java',
        cls('minecraft.block', 'ArchProbeTest', f'  {PKG}.RelocateClockAsm a;'), 'test')),
    ('common test declared in the clock package', lambda r: write_raw(r, 'common', 'test', CLK, 'ArchProbeTest')),
]

POS = [
    ('forbidden references only in comments and strings', lambda r: write(r, 'common', 'core/common/ArchProbe.java',
        cls('core.common', 'ArchProbe',
            f'  // import {B}.web.WebTicketingServer;\n  /* net.minecraft.world.level.Level */\n'
            f'  String s = "{B}.web.WebTicketingServer net.minecraft.Foo";\n  String t = """\n  net.minecraft.Bar\n  """;'))),
    ('shared minecraft -> core and presentation', lambda r: write(r, 'common', 'minecraft/service/ArchProbe.java',
        cls('minecraft.service', 'ArchProbe', imports=f'import {B}.core.common.ZoneSet;\nimport {B}.presentation.UkDateDisplay;'))),
    ('shared fixture used from a target test', lambda r: write(r, 'mc-1.21.11', 'minecraft/block/ArchProbeTest.java',
        cls('minecraft.block', 'ArchProbeTest', imports=f'import {FIX};'), 'test')),
    ('cross-layer common test (core test -> web, shared minecraft, presentation)', lambda r: write(
        r, 'common', 'core/common/ArchProbeTest.java',
        cls('core.common', 'ArchProbeTest', imports=f'import {B}.web.WebTicketingServer;\n'
            f'import {B}.minecraft.service.PomHistoryRow;\nimport {B}.presentation.UkDateDisplay;\nimport {FIX};'), 'test')),
    ('adapter test -> own adapter and any shared layer', lambda r: write(r, 'mc-1.20.1', 'minecraft/block/ArchProbeTest.java',
        cls('minecraft.block', 'ArchProbeTest', imports=f'import {B}.web.WebTicketingServer;\n'
            f'import {B}.minecraft.network.PomPayloads;'), 'test')),
    ('adapter test uses its own clock by simple name (same package)', lambda r: write_raw(
        r, 'mc-1.20.1', 'test', CLK, 'ArchProbeTest', '  RoundCTestClock c; RoundCClockControl k;')),
    ('adapter test imports its own clock', lambda r: write(r, 'mc-26.3', 'minecraft/block/ArchProbeTest.java',
        cls('minecraft.block', 'ArchProbeTest', imports=f'import {CLK}.RoundCTestClock;'), 'test')),
    ('production string naming the reserved packages (absence check)', lambda r: write(r, 'mc-1.21.11', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', f'  String a = "{CLK}"; String b = "{PKG}.RelocateClockAsm";'))),
]

def targets_of(root):
    return root.parent / 'ci' / 'targets.json'


def edit_targets(root, fn):
    t = targets_of(root)
    d = json.loads(t.read_text(encoding='utf-8'))
    fn(d)
    t.write_text(json.dumps(d, indent=1), encoding='utf-8')


def add_implemented(root, project):
    edit_targets(root, lambda d: d['implemented'].append({'project': project}))


def new_target(root):
    """A fifth implemented adapter, copied from mc-1.21.11, joins the scan."""
    copy_tree(root / 'mc-1.21.11', root / 'mc-1.21.99')
    add_implemented(root, 'mc-1.21.99')


def undecodable(root):
    p = root / 'common' / 'src' / 'main' / P / 'core' / 'common' / 'ArchProbe.java'
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_bytes(b'package ' + B.encode() + b'.core.common;\n// \xff\xfe\xc3\x28 not UTF-8\npublic final class ArchProbe {}\n')


def unreadable(root):
    write(root, 'mc-1.21.1', 'minecraft/block/ArchProbe.java', cls('minecraft.block', 'ArchProbe'))
    os.chmod(root / 'mc-1.21.1' / 'src' / 'main' / P / 'minecraft' / 'block' / 'ArchProbe.java', 0)


def deny(path):
    os.chmod(path, 0)


def unreadable_dir(root):
    os.chmod(root / 'mc-26.3' / 'src' / 'test' / P / 'minecraft', 0)


NEG += [
    ('shared wildcard of a split package resolving to an adapter class', lambda r: write(
        r, 'common', 'minecraft/ArchitectureControl.java',
        f'package {B}.minecraft;\nimport {B}.minecraft.service.*;\nfinal class ArchitectureControl {{ MinecraftPomService service; }}\n')),
    ('adapter test wildcard resolving to a class only in another target', lambda r: (write(
        r, 'mc-26.3', 'minecraft/archonly/ArchOnly.java', cls('minecraft.archonly', 'ArchOnly')), write(
        r, 'mc-1.20.1', 'minecraft/block/ArchProbeTest.java',
        cls('minecraft.block', 'ArchProbeTest', '  ArchOnly x;', imports=f'import {B}.minecraft.archonly.*;'), 'test'))),
    ('adapter wildcard import of a package shared with common', lambda r: write(r, 'mc-1.21.1', 'minecraft/item/ArchProbe.java',
        cls('minecraft.item', 'ArchProbe', imports=f'import {B}.minecraft.persistence.*;'))),
    ('adapter wildcard import of another adapter-only package not in this adapter', lambda r: (write(
        r, 'mc-26.3', 'minecraft/archonly/ArchOnly.java', cls('minecraft.archonly', 'ArchOnly')), write(
        r, 'mc-1.21.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {B}.minecraft.archonly.*;')))),

    ('new implemented adapter is scanned: unnamed adapter -> web', lambda r: (new_target(r), write(
        r, 'mc-1.21.99', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {B}.web.WebTicketingServer;')))),
]

POS += [
    ('shared wildcard confined to shared code', lambda r: write(
        r, 'common', 'minecraft/ArchitectureControl.java',
        f'package {B}.minecraft;\nimport {B}.minecraft.persistence.*;\nfinal class ArchitectureControl {{ WorldTicketingDirectory d; }}\n')),
    ('adapter wildcard import of its own adapter-only package', lambda r: write(r, 'mc-1.21.1', 'minecraft/block/ArchProbe.java',
        cls('minecraft.block', 'ArchProbe', imports=f'import {B}.minecraft.item.*;'))),

    ('planned target with no adapter', lambda r: edit_targets(
        r, lambda d: d['planned'].append({'project': 'mc-1.21.99', 'minecraft': '1.21.99'}))),
    ('mc-* directory not yet implemented (reported, not scanned)', lambda r: copy_tree(r / 'mc-26.3', r / 'mc-26.9')),
    ('new implemented adapter joins the scan', new_target),
]

CONTROLS = [
    ('empty directory', lambda d, m: d.mkdir(parents=True)),
    ('repository root instead of mod/', lambda d, m: (d.mkdir(parents=True), (d / 'mod').mkdir())),
    ('one supported adapter omitted, others present', lambda d, m: (clone(m, d), shutil.rmtree(d / 'mc-1.21.11'))),
    ('common with no production sources', lambda d, m: (clone(m, d), empty_set(d, 'common', 'main'))),
    ('common with no tests', lambda d, m: (clone(m, d), empty_set(d, 'common', 'test'))),
    ('common with no fixtures', lambda d, m: (clone(m, d), empty_set(d, 'common', 'testFixtures'))),
    ('one adapter with no tests', lambda d, m: (clone(m, d), empty_set(d, 'mc-26.3', 'test'))),
    ('target list missing', lambda d, m: (clone(m, d), targets_of(d).unlink())),
    ('target list not valid JSON', lambda d, m: (clone(m, d), targets_of(d).write_text('{"implemented": [', encoding='utf-8'))),
    ('target list not UTF-8', lambda d, m: (clone(m, d), targets_of(d).write_bytes(b'\xff\xfe{}'))),
    ('target list with no implemented targets', lambda d, m: (clone(m, d), edit_targets(d, lambda x: x.update(implemented=[])))),
    ('implemented entry without a project', lambda d, m: (clone(m, d), edit_targets(d, lambda x: x['implemented'].append({'minecraft': '1.21.99'})))),
    ('implemented adapter absent from mod/ (would fall outside the scan)', lambda d, m: (clone(m, d), add_implemented(d, 'mc-1.21.99'))),
    ('undecodable common source', lambda d, m: (clone(m, d), undecodable(d))),
    ('unreadable adapter source', lambda d, m: (clone(m, d), unreadable(d))),
    ('unreadable adapter test directory', lambda d, m: (clone(m, d), unreadable_dir(d))),
    ('unlistable adapter src directory', lambda d, m: (clone(m, d), deny(d / 'mc-1.21.1' / 'src'))),
    ('unlistable adapter module root', lambda d, m: (clone(m, d), deny(d / 'mc-1.21.1'))),
    ('unlistable common module root', lambda d, m: (clone(m, d), deny(d / 'common'))),
    ('unlistable mod directory', lambda d, m: (clone(m, d), deny(d))),
    ('unidentifiable extra source set', lambda d, m: (clone(m, d), (d / 'mc-26.3' / 'src' / 'extra').mkdir(),
                                                      deny(d / 'mc-26.3' / 'src' / 'extra'))),
]


def main(mod_dir, work):
    mod_dir, work = Path(mod_dir).resolve(), Path(work).resolve()
    failures, lines = [], []

    def record(ok, text):
        lines.append(f'{"PASS" if ok else "FAIL"} {text}')
        if not ok:
            failures.append(text)

    code, errors, notes, base, cw = arch_check.check(mod_dir)
    ok = (code == 0 and len(base) == 4 and all(b == {'web_files': 4, 'web_pairs': 5} for b in base.values())
          and sorted({a for a, _ in cw}) == ['minecraft.service.PomJourneyHistoryProjector'] and len(cw) == 2)
    record(ok, f'baseline: exit {code}, adapters 4x(4 files, 5 refs)={ok}, projector refs {len(cw)}'
           + (f' | {errors[0]}' if errors else ''))
    edges = set(arch_check.EDGES)
    record(any(e[:3] == ('common', 'main', 'presentation.PassengerZoneRangeFormatter') and e[3] == 'core.common.ZoneSet'
               for e in edges), 'edge detected: presentation.PassengerZoneRangeFormatter -> core.common.ZoneSet')
    record(any(e[:3] == ('common', 'main', 'web.WebConfigRepository') and e[3].endswith('.TicketingGson') for e in edges),
           'edge detected: web.WebConfigRepository -> TicketingGson')
    fx = sorted({e[0] for e in edges if e[0] in arch_check.SUPPORTED and e[1] == 'test' and e[3].startswith('testing.')})
    record(len(fx) == 4, f'edge detected: target tests -> shared fixtures in {fx}')
    pz = sorted({e[0] for e in edges if e[1] == 'test' and e[2] == 'minecraft.service.PomZoneRangeFormatterTest'
                 and e[3] == 'minecraft.service.MinecraftPomService'})
    record(len(pz) == 4, f'edge detected: PomZoneRangeFormatterTest -> adapter MinecraftPomService (same package) in {pz}')

    ck = sorted({e[0] for e in edges if e[1] == 'test' and e[3].startswith(CLK + '.')})
    record(len(ck) == 4, f'edge detected: target tests -> own clock agent in {ck}')
    sp = sorted({e[0] for e in edges if e[1] == 'test' and e[2].startswith(CLK + '.') and e[3].startswith(CLK + '.')})
    record(len(sp) == 4, f'edge detected: clock-package tests -> own agent by simple name in {sp}')
    for name, apply in NEG + POS:
        root = work / 'fx' / 'mod'
        clone(mod_dir, root)
        apply(root)
        code, errors, *_ = arch_check.check(root)
        want = 1 if any(name == n for n, _ in NEG) else 0
        record(code == want, f'{"reject" if want else "accept"}: {name} -> exit {code}'
               + (f' | {errors[0]}' if errors else ''))
    for name, make in CONTROLS:
        d = work / 'ctl' / 'mod'
        reset(d.parent)
        d.parent.mkdir(parents=True)
        (d.parent / 'ci').mkdir()
        shutil.copyfile(mod_dir.parent / 'ci' / 'targets.json', d.parent / 'ci' / 'targets.json')
        make(d, mod_dir)
        code, errors, *_ = arch_check.check(d)
        record(code == 2, f'control fails on {name} -> exit {code}' + (f' | {errors[0]}' if errors else ''))
    d = work / 'ctl' / 'mod'
    clone(mod_dir, d)
    deny(d / 'mc-1.21.1' / 'src')
    proc = subprocess.run([sys.executable, '-I', str(Path(arch_check.__file__)), str(d), '--json'],
                          capture_output=True, text=True)
    try:
        out = json.loads(proc.stdout)
        ok = proc.returncode == 2 and out['status'] == 2 and any('mc-1.21.1/src' in e for e in out['errors'])
    except ValueError:
        ok, out = False, {'errors': [proc.stderr.strip()[-200:]]}
    record(ok, f'control: --json on an unlistable src -> exit {proc.returncode}, JSON parsed, path named'
           + (f' | {out["errors"][0]}' if out.get('errors') else ''))
    for d in ('fx', 'ctl'):
        reset(work / d)
    print('\n'.join(lines))
    print(f'{len(lines) - len(failures)}/{len(lines)} passed')
    return 1 if failures else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1], sys.argv[2]))

#!/usr/bin/env python3
"""Installed-server runtime Gson origin and fixed storage-corpus replay (Plan 018 section 3.1).

Usage: runtime_probe.py [--static-only] REPO_ROOT PROJECT WORKDIR [CACHE]

--static-only checks the corpus hashes and compiles and packages the probe against the built distributable, then
stops. It starts no server. The workflow uses it until targets.json runtime_probe_boot is 'enabled'.

On a clean Fabric dedicated server running the built distributable and the pinned Fabric API (same inputs as
smoke_server.py), a CI-only probe mod compiled here against jars taken from that distributable runs inside Knot. It:

- records which com.google.gson.Gson class production TicketingGson resolves. That is the code source, loader and
  Gson.class bytes hash, matched against every jar on the server's disk that contains Gson.class. The JVM's own
  class-load log is an independent cross-check;
- replays the fixed #317 golden corpus (ci/corpus/storage-golden, hashes checked first) through the production codecs
  and requires byte-identical output plus unknown-schema rejection without a rewrite.

Which Gson is selected is recorded, not asserted. The run fails if that selection is ambiguous, if the probe's view
and the class-load log disagree, or if any corpus file changes. The probe jar exists only in WORKDIR and is never
packaged.
"""
import hashlib
import io
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import smoke_server as smoke  # noqa: E402

GSON_CLASS = 'com/google/gson/Gson.class'
COMPLETE = 'UKTM CI runtime probe: complete'
CLASS_LOAD = re.compile(r'\]\s*(com\.google\.gson\.Gson|uk\.co\.nemoshu\.uk_ticketing_mod\.minecraft\.persistence\.TicketingGson)'
                        r' source: (.*)$')


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def verify_corpus(root):
    corpus = root / 'ci/corpus/storage-golden'
    expected = {}
    for line in (root / 'ci/corpus/storage-golden.sha256').read_text().splitlines():
        digest, name = line.split(None, 1)
        expected[name.strip()] = digest
    present = sorted(str(p.relative_to(corpus)) for p in corpus.rglob('*') if p.is_file())
    if present != sorted(expected):
        raise SystemExit(f'corpus files {present} differ from the recorded list {sorted(expected)}')
    for name, digest in expected.items():
        if sha256((corpus / name).read_bytes()) != digest:
            raise SystemExit(f'corpus file {name} does not match its recorded SHA-256 {digest}')
    return corpus, expected


def build_probe(root, distribution, java_home, build):
    lib, classes = build / 'lib', build / 'classes'
    lib.mkdir(parents=True)
    with zipfile.ZipFile(distribution) as outer:
        for name in outer.namelist():
            base = name.rsplit('/', 1)[-1]
            if name.startswith('META-INF/jars/') and (base.startswith('uk-ticketing-common-') or base.startswith('gson-')):
                (lib / base).write_bytes(outer.read(name))
    if len(list(lib.glob('*.jar'))) != 2:
        raise SystemExit(f'expected the nested common and Gson jars, found {sorted(p.name for p in lib.glob("*.jar"))}')
    source = root / 'ci/runtime-probe'
    subprocess.run([str(java_home / 'bin' / 'javac'), '--release', '17', '-d', str(classes),
                    '-cp', os.pathsep.join(str(p) for p in sorted(lib.glob('*.jar'))),
                    str(source / 'src/uk_ticketing_ci/RuntimeProbe.java'),
                    str(source / 'stubs/net/fabricmc/api/ModInitializer.java')], check=True)
    jar = build / 'uktm-ci-runtime-probe.jar'
    with zipfile.ZipFile(jar, 'w') as out:
        out.write(source / 'fabric.mod.json', 'fabric.mod.json')
        for path in sorted(classes.rglob('*.class')):
            name = str(path.relative_to(classes)).replace(os.sep, '/')
            if not name.startswith('net/'):  # the compile-only Fabric stub is never packaged
                out.write(path, name)
    with zipfile.ZipFile(jar) as check:
        if any(n.startswith('net/') for n in check.namelist()):
            raise SystemExit('probe jar contains the compile-only stub')
    return jar, {p.name: sha256(p.read_bytes()) for p in sorted(lib.glob('*.jar'))}


def gson_candidates(run):
    """Every jar under the server directory, plus nested jars inside mods, that contains com/google/gson/Gson.class."""
    found = []

    def inspect(label, data):
        try:
            archive = zipfile.ZipFile(io.BytesIO(data))
        except zipfile.BadZipFile:
            return
        names = archive.namelist()
        if GSON_CLASS in names:
            manifest = archive.read('META-INF/MANIFEST.MF').decode(errors='replace') if 'META-INF/MANIFEST.MF' in names else ''
            version = re.search(r'^(?:Bundle-Version|Implementation-Version):\s*(\S+)', manifest, re.M)
            found.append({'jar': label, 'jar_sha256': sha256(data), 'gson_class_sha256': sha256(archive.read(GSON_CLASS)),
                          'manifest_version': version.group(1) if version else None})
        if label.startswith('mods/'):
            for name in names:
                if name.startswith('META-INF/jars/') and name.endswith('.jar'):
                    inspect(f'{label}!/{name}', archive.read(name))

    for path in sorted(run.rglob('*.jar')):
        inspect(str(path.relative_to(run)), path.read_bytes())
    return found


def main(*args):
    static_only = args[:1] == ('--static-only',)
    root, project, work, *rest = args[1:] if static_only else args
    cache = rest[0] if rest else None
    root, work = Path(root).resolve(), Path(work).resolve()
    target = next(t for t in json.loads((root / 'ci/targets.json').read_text())['implemented'] if t['project'] == project)
    if work.exists():
        raise SystemExit(f'{work} already exists; the runtime probe needs a fresh directory')
    cache = Path(cache).resolve() if cache else work.parent / '.smoke-cache'
    cache.mkdir(parents=True, exist_ok=True)
    java_home = Path(os.environ['JAVA_HOME'])
    java = str(java_home / 'bin' / 'java')
    version = subprocess.run([java, '-version'], capture_output=True, text=True).stderr.splitlines()[0]
    if not re.search(rf'version "{target["java"]}[."]', version):
        raise SystemExit(f'JAVA_HOME runs {version!r}, but {project} requires Java {target["java"]}')
    for port in (25590, 8765):
        with socket.socket() as probe:
            if probe.connect_ex(('127.0.0.1', port)) == 0:
                raise SystemExit(f'something already listens on 127.0.0.1:{port}')

    corpus, corpus_hashes = verify_corpus(root)
    distribution = root / target['distribution']
    probe_jar, compiled_against = build_probe(root, distribution, java_home, work / 'probe-build')
    if static_only:
        static = {'project': project, 'mode': 'static-only (no server started)', 'corpus_sha256': corpus_hashes,
                  'probe_jar_sha256': sha256(probe_jar.read_bytes()), 'probe_compiled_against': compiled_against,
                  'result': 'pass'}
        (work / 'runtime-probe-static.json').write_text(json.dumps(static, indent=1) + '\n')
        print(json.dumps(static, indent=1))
        return 0

    server_inputs = target['server']
    launcher_cached = smoke.fetch(cache, server_inputs['launcher_url'], 'sha256', server_inputs['launcher_sha256'], 'fabric-server-launcher.jar')
    api_cached = smoke.fetch(cache, server_inputs['fabric_api_url'], 'sha512', server_inputs['fabric_api_sha512'], 'fabric-api.jar')
    run = work / 'server'
    (run / 'mods').mkdir(parents=True)
    launcher = run / 'fabric-server-launcher.jar'
    shutil.copyfile(launcher_cached, launcher)
    shutil.copyfile(api_cached, run / 'mods' / 'fabric-api.jar')
    shutil.copyfile(distribution, run / 'mods' / distribution.name)
    shutil.copyfile(probe_jar, run / 'mods' / probe_jar.name)
    (run / 'eula.txt').write_text('eula=true\n')
    (run / 'server.properties').write_text(
        'server-ip=127.0.0.1\nserver-port=25590\nonline-mode=false\nlevel-type=minecraft\\:flat\n'
        'generate-structures=false\nspawn-monsters=false\nspawn-protection=0\nenable-rcon=false\nenable-query=false\n')
    shutil.copytree(corpus, work / 'probe-input')
    output = work / 'probe-output'

    errors = []
    report = {'project': project, 'java': version, 'jar_sha256': sha256(distribution.read_bytes()),
              'probe_jar_sha256': sha256(probe_jar.read_bytes()), 'probe_compiled_against': compiled_against,
              'corpus_sha256': corpus_hashes, 'boot': {}}
    jvm_args = ('-Xlog:class+load=info:file=classload.log',
                f'-Duktm.ci.probe.input={work / "probe-input"}', f'-Duktm.ci.probe.output={output}')
    server = smoke.boot(run, java, launcher, 'server-probe.log', report['boot'], errors, jvm_args)
    if server:
        if COMPLETE not in server.text():
            errors.append('probe completion line not observed')
        report['boot']['exit'], report['boot']['stop_seconds'] = server.stop()
        report['boot']['saved'] = smoke.saved_on_stop(server.text())
        if report['boot']['exit'] != 0:
            errors.append(f'probe boot stop gave exit {report["boot"]["exit"]}')

    probe_file = output / 'probe-report.json'
    probe = json.loads(probe_file.read_text()) if probe_file.exists() else {}
    report['probe'] = probe
    if not probe:
        errors.append('probe report was not written')
    elif 'probe_error' in probe:
        errors.append(f'probe error: {probe["probe_error"]}')

    candidates = gson_candidates(run)
    report['gson_candidates'] = candidates
    loads = []
    log = run / 'classload.log'
    for line in (log.read_text(errors='replace').splitlines() if log.exists() else []):
        match = CLASS_LOAD.search(line)
        if match:
            loads.append({'class': match.group(1), 'source': match.group(2).strip()})
    report['class_load_log'] = loads

    gson = probe.get('gson', {})
    loaded = gson.get('resolved_by_ticketing_gson_loader', {})
    loaded_sha = loaded.get('code_source_class_sha256')
    if gson and not gson.get('same_class_all_views'):
        errors.append('TicketingGson, its Gson instance and the probe do not share one Gson class')
    if not loaded_sha:
        errors.append(f'loaded Gson class bytes could not be read from its code source ({loaded.get("code_source_class_error")})')
    matches = [c for c in candidates if c['gson_class_sha256'] == loaded_sha]
    distinct = {c['gson_class_sha256'] for c in candidates}
    report['loaded_gson'] = {'code_source': loaded.get('code_source'), 'gson_class_sha256': loaded_sha,
                             'matching_candidates': [c['jar'] for c in matches],
                             'manifest_versions': sorted({str(c['manifest_version']) for c in matches}),
                             'distinct_gson_class_variants_on_disk': len(distinct)}
    if loaded_sha and not matches:
        errors.append('loaded Gson class matches no jar on the server disk')
    gson_loads = [entry for entry in loads if entry['class'] == 'com.google.gson.Gson']
    if len(gson_loads) != 1:
        errors.append(f'class-load log shows {len(gson_loads)} com.google.gson.Gson definitions, expected exactly 1')
    elif loaded.get('code_source'):
        logged = gson_loads[0]['source']
        stem = loaded['code_source'].rstrip('/').rsplit('/', 1)[-1]
        if stem not in logged:
            errors.append(f'class-load log source {logged!r} disagrees with the probe code source {loaded["code_source"]!r}')

    replay = probe.get('replay', {})
    files = replay.get('files', [])
    if len(files) != len(corpus_hashes):
        errors.append(f'replay covered {len(files)} files, expected {len(corpus_hashes)}')
    for entry in files:
        if not entry.get('byte_equal') or entry.get('output_sha256') != corpus_hashes.get(entry.get('path')):
            errors.append(f'replay changed {entry.get("path")}: output {entry.get("output_sha256")}')
    if replay and not replay.get('unknown_schema_rejected_without_write'):
        errors.append('unknown schema was not rejected without a rewrite')

    report['crash_reports'] = sorted(p.name for p in (run / 'crash-reports').glob('*')) if (run / 'crash-reports').exists() else []
    if report['crash_reports']:
        errors.append(f'crash reports written: {report["crash_reports"]}')
    report['errors'] = errors
    report['result'] = 'pass' if not errors else 'fail'
    (work / 'runtime-probe.json').write_text(json.dumps(report, indent=1) + '\n')
    shutil.copyfile(run / 'server-probe.log', work / 'server-probe.log') if (run / 'server-probe.log').exists() else None
    (work / 'classload-gson.txt').write_text(''.join(f'{e["class"]} source: {e["source"]}\n' for e in loads))
    print(json.dumps(report, indent=1))
    return 0 if not errors else 1


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))

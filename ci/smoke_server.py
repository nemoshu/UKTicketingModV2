#!/usr/bin/env python3
"""Installed dedicated-server smoke check for one implemented target (Plan 018 section 7.1).

Usage: smoke_server.py REPO_ROOT PROJECT WORKDIR [CACHE_DIR]

Runs the target's built distributable on a clean, non-development Fabric dedicated server with only Fabric API
beside it, on a disposable flat world bound to loopback, with no operator grant and no client. Two boots:

  boot 1  mod and web startup; manual served byte-identical from the nested common jar; loopback-only listeners;
          every expected block, item and block-entity registration; mod-owned data written (a disposable web
          admin, a configured device and a machine); save, stop and Java exit 0.
  boot 2  the same world reloads: device configuration and machine persist, the admin store is reloaded
          (the correct password logs in, a wrong one is refused); save, stop and Java exit 0.

Server inputs are pinned by hash in ci/targets.json. The admin password is random, never printed or written by
this script, and the logs are checked not to contain it. Writes WORKDIR/report.json and keeps the server logs.
"""
import hashlib
import ipaddress
import json
import os
import re
import secrets
import shutil
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

WEB = 'http://127.0.0.1:8765'


def is_loopback(address):
    """True for a loopback listener, including Linux's IPv4-mapped form [::ffff:127.0.0.1]:port.
    Wildcard binds (0.0.0.0, ::, *) and any non-loopback address are rejected."""
    host = address.rsplit(':', 1)[0].strip('[]').split('%', 1)[0]
    try:
        ip = ipaddress.ip_address(host)
    except ValueError:
        return False
    if ip.version == 6 and ip.ipv4_mapped is not None:
        ip = ip.ipv4_mapped
    return ip.is_loopback
NS = 'uk-ticketing-mod'
DONE = re.compile(r'Done \([0-9.]+s\)!')
FATAL = re.compile(r'Exception in server tick loop|Failed to start the minecraft server|This crash report has been saved|'
                   r'encountered an unexpected exception')
SYNTHETIC_CARD = '9903160001'  # synthetic, from the fixed corpus; never a real card
MANUAL = {'/manual/': 'index.html', '/manual/style.css': 'style.css', '/manual/manual.js': 'manual.js'}


def saved_on_stop(text):
    """True when the final stop saved every dimension. 1.20.1 and 1.21.1 log 'All dimensions are saved'; 26.3 does not, so
    after the last 'Stopping server' require 'Saving worlds' and a chunk save for the overworld, the End and the Nether."""
    if 'All dimensions are saved' in text:
        return True
    tail = text[text.rfind('Stopping server'):] if 'Stopping server' in text else ''
    return 'Saving worlds' in tail and all(f"Saving chunks for level 'ServerLevel[world]'/minecraft:{level}" in tail
                                           for level in ('overworld', 'the_end', 'the_nether'))


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def fetch(cache, url, algorithm, digest, name):
    path = cache / name
    if not path.exists() or hashlib.new(algorithm, path.read_bytes()).hexdigest() != digest:
        with urllib.request.urlopen(url, timeout=120) as response:
            path.write_bytes(response.read())
    actual = hashlib.new(algorithm, path.read_bytes()).hexdigest()
    if actual != digest:
        raise SystemExit(f'{name}: {algorithm} {actual} does not match the pinned {digest}')
    return path


def http(method, path, data=None):
    request = urllib.request.Request(WEB + path, data=data, method=method)
    if data is not None:
        request.add_header('Content-Type', 'application/x-www-form-urlencoded')
    try:
        with urllib.request.build_opener(NoRedirect).open(request, timeout=15) as response:
            return response.status, response.read()
    except urllib.error.HTTPError as error:
        return error.code, error.read()


def listeners(pid):
    """Return listening TCP addresses of exactly this process, using ss (Linux) or lsof (macOS)."""
    if shutil.which('ss'):
        out = subprocess.run(['ss', '-Htlnp'], capture_output=True, text=True).stdout
        return sorted({line.split()[3] for line in out.splitlines() if f'pid={pid},' in line})
    out = subprocess.run(['lsof', '-nP', '-a', '-p', str(pid), '-iTCP', '-sTCP:LISTEN'], capture_output=True, text=True).stdout
    return sorted({line.split()[8] for line in out.splitlines()[1:]})


class Server:
    def __init__(self, run, java, launcher, log_name, jvm_args=()):
        self.log = run / log_name
        self.handle = open(self.log, 'w')
        self.process = subprocess.Popen([java, '-Xmx2G', *jvm_args, '-jar', launcher.name, 'nogui'], cwd=run, stdin=subprocess.PIPE,
                                        stdout=self.handle, stderr=subprocess.STDOUT, text=True)

    def text(self):
        return self.log.read_text(errors='replace')

    def wait_for(self, pattern, start=0, timeout=60):
        end = time.time() + timeout
        while time.time() < end:
            found = re.search(pattern, self.text()[start:])
            if found:
                return found
            if self.process.poll() is not None:
                return None
            time.sleep(0.5)
        return None

    def send(self, line):
        try:
            self.process.stdin.write(line + '\n')
            self.process.stdin.flush()
            return True
        except OSError:  # the server has exited; the caller records the failure
            return False

    def command(self, line, pattern, timeout=20):
        start = len(self.text())
        if not self.send(line):
            return None
        found = self.wait_for(pattern, start, timeout)
        return found.group(0) if found else None

    def stop(self, timeout=120):
        started = time.time()
        if self.process.poll() is None:
            self.send('stop')
        try:
            code = self.process.wait(timeout)
        except subprocess.TimeoutExpired:
            self.process.kill()
            code = 'killed after timeout'
        self.handle.close()
        return code, round(time.time() - started, 1)


def boot(run, java, launcher, log_name, checks, errors, jvm_args=()):
    server = Server(run, java, launcher, log_name, jvm_args)
    if not server.wait_for(DONE.pattern + '|' + FATAL.pattern, timeout=600) or not DONE.search(server.text()):
        errors.append(f'{log_name}: server did not reach Done')
        code, seconds = server.stop()
        checks['exit'] = code
        return None
    time.sleep(5)
    fatal = FATAL.search(server.text())
    if fatal or server.process.poll() is not None:
        errors.append(f'{log_name}: server failed after Done ({fatal.group(0) if fatal else "process exited"})')
        checks['exit'], checks['stop_seconds'] = server.stop()
        checks['log_errors'] = [line[:240] for line in server.text().splitlines()
                                if 'NoClassDefFoundError' in line or 'ClassNotFoundException' in line][:5]
        return None
    return server


def main(root, project, work, cache=None):
    root, work = Path(root).resolve(), Path(work).resolve()
    target = next(t for t in json.loads((root / 'ci/targets.json').read_text())['implemented'] if t['project'] == project)
    if work.exists():
        raise SystemExit(f'{work} already exists; the smoke check needs a fresh directory')
    cache = Path(cache).resolve() if cache else work.parent / '.smoke-cache'
    cache.mkdir(parents=True, exist_ok=True)
    java = str(Path(os.environ['JAVA_HOME']) / 'bin' / 'java')
    version = subprocess.run([java, '-version'], capture_output=True, text=True).stderr.splitlines()[0]
    if not re.search(rf'version "{target["java"]}[."]', version):
        raise SystemExit(f'JAVA_HOME runs {version!r}, but {project} requires Java {target["java"]}')
    for port in (25590, 8765):
        with socket.socket() as probe:
            if probe.connect_ex(('127.0.0.1', port)) == 0:
                raise SystemExit(f'something already listens on 127.0.0.1:{port}')

    server_inputs = target['server']
    launcher_cached = fetch(cache, server_inputs['launcher_url'], 'sha256', server_inputs['launcher_sha256'], 'fabric-server-launcher.jar')
    api_cached = fetch(cache, server_inputs['fabric_api_url'], 'sha512', server_inputs['fabric_api_sha512'], 'fabric-api.jar')
    # UKTM_DISTRIBUTION substitutes another jar for negative controls only; CI never sets it.
    distribution = Path(os.environ.get('UKTM_DISTRIBUTION') or root / target['distribution'])
    run = work / 'server'
    (run / 'mods').mkdir(parents=True)
    launcher = run / 'fabric-server-launcher.jar'
    shutil.copyfile(launcher_cached, launcher)
    shutil.copyfile(api_cached, run / 'mods' / 'fabric-api.jar')
    shutil.copyfile(distribution, run / 'mods' / distribution.name)
    (run / 'eula.txt').write_text('eula=true\n')
    (run / 'server.properties').write_text(
        'server-ip=127.0.0.1\nserver-port=25590\nonline-mode=false\nlevel-type=minecraft\\:flat\n'
        'generate-structures=false\nspawn-monsters=false\nspawn-protection=0\nenable-rcon=false\nenable-query=false\n')
    registry = [line.split() for line in (root / target['registry']).read_text().splitlines()
                if line.strip() and not line.startswith('#')]
    components = [(entry[1], entry[2]) for entry in registry if entry[0] == 'data_component']
    password = 'ci-' + secrets.token_urlsafe(24)
    errors = []
    report = {'project': project, 'java': version,
              'jar_sha256': hashlib.sha256(distribution.read_bytes()).hexdigest(),
              'launcher_sha256': server_inputs['launcher_sha256'], 'fabric_api_sha512': server_inputs['fabric_api_sha512'],
              'boot1': {}, 'boot2': {}}
    store = run / 'world' / 'uk_ticketing_mod'
    y, z = -50, 0
    validator_at = probe_positions = None

    checks = report['boot1']
    server = boot(run, java, launcher, 'server-boot1.log', checks, errors)
    if server:
        text = server.text()
        checks['mod_loaded'] = 'UK Ticketing Mod loaded' in text
        checks['web_listening'] = 'UK Ticketing web server listening at http://127.0.0.1:8765/' in text
        checks['nested_common_resolved'] = 'uk_co_nemoshu_uk_ticketing_mod_common' in text
        for key in ('mod_loaded', 'web_listening', 'nested_common_resolved'):
            if not checks[key]:
                errors.append(f'boot1: {key} not observed in the log')
        http_results = {}
        for path in ('/', '/admin/login', *MANUAL, '/manual/manifest.sha256'):
            status, body = http('GET', path)
            http_results[path] = {'status': status, 'bytes': len(body), 'sha256': hashlib.sha256(body).hexdigest()}
            expected_status = 404 if path.endswith('manifest.sha256') else 200
            if status != expected_status:
                errors.append(f'boot1: GET {path} returned {status}, expected {expected_status}')
            if path in MANUAL:
                same = body == (root / 'user-manual/site' / MANUAL[path]).read_bytes()
                http_results[path]['matches_user_manual'] = same
                if not same:
                    errors.append(f'boot1: GET {path} differs from user-manual/site/{MANUAL[path]}')
        checks['http'] = http_results
        bound = listeners(server.process.pid)
        checks['listeners'] = bound
        if not bound or not all(is_loopback(address) for address in bound):
            errors.append(f'boot1: listeners {bound} are not exclusively loopback')

        server.command('forceload add 0 0 31 31', r'force loaded|Marked|already')
        registrations, probe_positions = {}, {}
        x = 0
        for kind, identifier, *probe in registry:
            if kind == 'block':
                x += 2
                result = server.command(f'setblock {x} {y} {z} {NS}:{identifier}', r'Changed the block at [-0-9, ]+|Unknown block[^\n]*|Could not set[^\n]*')
                probe_positions[identifier] = (x, y, z)
                ok = bool(result and result.startswith('Changed'))
            elif kind == 'item':
                result = server.command(f'clear @a {NS}:{identifier}', r'No player was found|Unknown item[^\n]*')
                ok = result == 'No player was found'
            elif kind == 'game_rule':
                # identifier is the full /gamerule name; probe holds default, min, max (the range is checked statically).
                # 1.20.1/1.21.1: 'Gamerule <name> is currently set to: 400'; 26.3: 'Game rule <name> is currently set to 400'.
                result = server.command(f'gamerule {identifier}', r'[^\n]*currently set to:? -?\d+|[^\n]*nknown[^\n]*|[^\n]*ncorrect argument[^\n]*')
                ok = bool(result and re.search(rf'currently set to:? {re.escape(probe[0])}$', result))
            elif kind == 'data_component':
                # The component value is parsed with the command; an unregistered component fails parsing, a
                # registered one reaches execution, which then finds no player.
                result = server.command(f'give @a {NS}:{probe[0]}[{NS}:{identifier}="9903160001"]',
                                        r'No player was found|Unknown[^\n]*|Malformed[^\n]*|[^\n]*component[^\n]*')
                ok = result == 'No player was found'
            else:
                bx, by, bz = probe_positions[probe[0]]
                result = server.command(f'data get block {bx} {by} {bz} id', r'has the following block data: "[^"]*"|is not a block entity[^\n]*')
                ok = bool(result and f'"{NS}:{identifier}"' in result)
            registrations[f'{kind} {identifier}'] = 'ok' if ok else f'FAILED: {result}'
            if not ok:
                label = identifier if kind == 'game_rule' else f'{NS}:{identifier}'
                errors.append(f'boot1: {kind} {label} registration check failed ({result})')
        checks['registrations'] = registrations

        validator_at = probe_positions.get('standalone_validator')
        merged = server.command(f'data merge block {validator_at[0]} {y} {z} '
                                '{stationId:"CI_SMOKE",displayLabel:"TEST ONLY CI smoke validator",acceptsOyster:1b}',
                                r'Modified block data[^\n]*|[^\n]*not a block entity[^\n]*')
        created = server.command(f'ukticketing web-admin add ci_smoke {password}', r'Created web admin ci_smoke\.|[^\n]*rror[^\n]*|[^\n]*exists[^\n]*')
        checks['device_configured'] = bool(merged and merged.startswith('Modified'))
        checks['web_admin_created'] = created == 'Created web admin ci_smoke.'
        for key in ('device_configured', 'web_admin_created'):
            if not checks[key]:
                errors.append(f'boot1: {key} failed')
        # Whole-item persistence for data-component targets: a card carrying its component goes into a chest and
        # must come back with the same value after save, stop and restart (checked in boot 2). No client involved.
        component_items = {}
        for index, (identifier, item) in enumerate(components):
            chest = (2 + 2 * index, y, z + 4)
            server.command(f'setblock {chest[0]} {chest[1]} {chest[2]} minecraft:chest', r'Changed the block at [-0-9, ]+|Could not set[^\n]*')
            stack = f'{NS}:{item}[{NS}:{identifier}="{SYNTHETIC_CARD}"]'
            replaced = server.command(f'item replace block {chest[0]} {chest[1]} {chest[2]} container.0 with {stack}',
                                      r'Replaced (?:a|\d+) slot[^\n]*|[^\n]*rror[^\n]*|Unknown[^\n]*|Malformed[^\n]*|[^\n]*not a container[^\n]*')
            stored = server.command(f'data get block {chest[0]} {chest[1]} {chest[2]} Items',
                                    r'has the following block data: [^\n]*|[^\n]*not a block entity[^\n]*|Found no elements[^\n]*')
            ok = bool(replaced and replaced.startswith('Replaced') and stored and f'{NS}:{identifier}' in stored
                      and f'"{SYNTHETIC_CARD}"' in stored)
            component_items[identifier] = {'chest': chest, 'inserted': ok, 'boot1_item': stored}
            if not ok:
                errors.append(f'boot1: could not store {item} with {identifier} in a chest ({replaced}; {stored})')
        checks['component_items'] = component_items
        server.command('save-all flush', r'Saved the game|Saving is already')
        admins = store / 'web' / 'admins.json'
        checks['admin_store_entries'] = len(json.loads(admins.read_text()).get('admins', [])) if admins.exists() else None
        if checks['admin_store_entries'] != 1:
            errors.append(f'boot1: admin store holds {checks["admin_store_entries"]} entries, expected 1')
        checks['stores'] = sorted(p.name for p in store.iterdir()) if store.exists() else []
        if not store.exists():
            errors.append('boot1: world/uk_ticketing_mod was not created')
        checks['exit'], checks['stop_seconds'] = server.stop()
        checks['saved'] = saved_on_stop(server.text())
        if checks['exit'] != 0 or not checks['saved']:
            errors.append(f'boot1: stop gave exit {checks["exit"]}, saved={checks["saved"]}')

    checks = report['boot2']
    if not errors:
        server = boot(run, java, launcher, 'server-boot2.log', checks, errors)
        if server:
            device = server.command(f'data get block {validator_at[0]} {y} {z}', r'has the following block data: \{[^\n]*|[^\n]*not a block entity[^\n]*')
            machine_at = probe_positions['passenger_operated_machine']
            machine = server.command(f'execute if block {machine_at[0]} {machine_at[1]} {machine_at[2]} {NS}:passenger_operated_machine', r'Test passed|Test failed')
            checks['device_configuration_persisted'] = bool(device and 'stationId: "CI_SMOKE"' in device)
            checks['machine_persisted'] = machine == 'Test passed'
            good, _ = http('POST', '/admin/login', urllib.parse.urlencode({'username': 'ci_smoke', 'password': password}).encode())
            bad, _ = http('POST', '/admin/login', urllib.parse.urlencode({'username': 'ci_smoke', 'password': password + 'x'}).encode())
            checks['admin_login_status'], checks['wrong_password_status'] = good, bad
            if not checks['device_configuration_persisted']:
                errors.append(f'boot2: device configuration not reloaded ({device})')
            if not checks['machine_persisted']:
                errors.append('boot2: machine block not reloaded')
            if good not in (302, 303) or bad != 401:
                errors.append(f'boot2: admin store reload check gave login {good}, wrong password {bad}')
            reloaded = {}
            for identifier, item in components:
                chest = report['boot1']['component_items'][identifier]['chest']
                stored = server.command(f'data get block {chest[0]} {chest[1]} {chest[2]} Items',
                                        r'has the following block data: [^\n]*|[^\n]*not a block entity[^\n]*|Found no elements[^\n]*')
                ok = bool(stored and f'{NS}:{item}' in stored and f'{NS}:{identifier}' in stored and f'"{SYNTHETIC_CARD}"' in stored)
                reloaded[identifier] = {'persisted': ok, 'boot2_item': stored}
                if not ok:
                    errors.append(f'boot2: {item} {identifier} did not reload with its value ({stored})')
            checks['component_items_persisted'] = reloaded
            checks['exit'], checks['stop_seconds'] = server.stop()
            checks['saved'] = saved_on_stop(server.text())
            if checks['exit'] != 0 or not checks['saved']:
                errors.append(f'boot2: stop gave exit {checks["exit"]}, saved={checks["saved"]}')
    else:
        checks['skipped'] = 'boot 1 failed'

    for log in run.glob('server-boot*.log'):
        if password in log.read_text(errors='replace'):
            errors.append(f'{log.name} contains the disposable admin password')
    crash_reports = sorted(p.name for p in (run / 'crash-reports').glob('*')) if (run / 'crash-reports').exists() else []
    report['crash_reports'] = crash_reports
    if crash_reports:
        errors.append(f'crash reports written: {crash_reports}')
    report['errors'] = errors
    report['result'] = 'pass' if not errors else 'fail'
    (work / 'report.json').write_text(json.dumps(report, indent=1) + '\n')
    for log in run.glob('server-boot*.log'):
        shutil.copyfile(log, work / log.name)
    print(json.dumps(report, indent=1))
    return 0 if not errors else 1


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))

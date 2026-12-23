#!/usr/bin/env python3
"""Decides whether the build matrix runs the fixtures listed in ci/targets.json (Infrastructure Specification 3(3A) and 4(17)-(22)).
Usage: fixture_gate.py REPO_ROOT
Reads GITHUB_EVENT_NAME, GITHUB_REPOSITORY, GITHUB_TOKEN, PR_NUMBER and RUN_FIXTURES from the environment. Prints
`fixtures=true` or `fixtures=false` for GITHUB_OUTPUT, and the reason on standard error and in the step summary.

- No fixture listed: false.
- Manual dispatch: true only where the input run_fixtures is true.
- Pull request: true only where a changed path matches a fixture's `paths`, the fixture's script, the targets file, this
  script or the workflow, and the billed minutes of this repository's runs in the calendar month (UTC) are at most
  the ceiling. Where the minutes cannot be determined, false.
- Any other event (a push, or a call from the release workflow): false.
"""
import datetime
import json
import math
import os
import re
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

CEILING = 2500
ALWAYS = ('ci/targets.json', 'ci/fixture_gate.py', '.github/workflows/build-matrix.yml')


def pattern(glob):
    """Compiles a path glob: `**` matches any run of characters including `/`, `*` and `?` stop at `/`."""
    out, i = '', 0
    while i < len(glob):
        if glob.startswith('**/', i):
            out, i = out + '(?:.*/)?', i + 3
        elif glob.startswith('**', i):
            out, i = out + '.*', i + 2
        elif glob[i] == '*':
            out, i = out + '[^/]*', i + 1
        elif glob[i] == '?':
            out, i = out + '[^/]', i + 1
        else:
            out, i = out + re.escape(glob[i]), i + 1
    return re.compile(out + r'\Z')


def triggers(fixtures):
    """Every glob that starts the fixtures on a pull request."""
    globs = list(ALWAYS)
    for fixture in fixtures:
        globs.append(fixture['script'])
        globs.extend(fixture['paths'])
    return [pattern(glob) for glob in globs]


def matching(changed, fixtures):
    compiled = triggers(fixtures)
    return [path for path in changed if any(rule.match(path) for rule in compiled)]


def api(path, token):
    request = urllib.request.Request('https://api.github.com' + path, headers={
        'Authorization': f'Bearer {token}', 'Accept': 'application/vnd.github+json',
        'X-GitHub-Api-Version': '2022-11-28'})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def pages(path, key, token):
    page = 1
    while True:
        separator = '&' if '?' in path else '?'
        body = api(f'{path}{separator}per_page=100&page={page}', token)
        items = body[key] if key else body
        yield from items
        if len(items) < 100:
            return
        page += 1


def changed_paths(repository, number, token):
    files = []
    for item in pages(f'/repos/{repository}/pulls/{number}/files', None, token):
        files.append(item['filename'])
        if item.get('previous_filename'):
            files.append(item['previous_filename'])
    return files


def job_minutes(job):
    if not job.get('started_at') or not job.get('completed_at'):
        return 0
    start = datetime.datetime.fromisoformat(job['started_at'].replace('Z', '+00:00'))
    end = datetime.datetime.fromisoformat(job['completed_at'].replace('Z', '+00:00'))
    seconds = (end - start).total_seconds()
    return math.ceil(seconds / 60) if seconds > 0 else 0


def month_minutes(repository, token, today=None):
    """Billed Linux minutes of the repository's runs created this calendar month (UTC), per job rounded up."""
    today = today or datetime.datetime.now(datetime.timezone.utc).date()
    since = urllib.parse.quote(f'>={today.replace(day=1).isoformat()}')
    runs = [run['id'] for run in pages(f'/repos/{repository}/actions/runs?created={since}', 'workflow_runs', token)]

    def run_total(run_id):
        jobs = pages(f'/repos/{repository}/actions/runs/{run_id}/jobs?filter=all', 'jobs', token)
        return sum(job_minutes(job) for job in jobs)

    with ThreadPoolExecutor(max_workers=8) as pool:
        return sum(pool.map(run_total, runs)), len(runs)


def decide(root, env, changed=None, minutes=None):
    """Returns (run, reason). `changed` and `minutes` are callables, replaceable in tests."""
    fixtures = json.loads((Path(root) / 'ci/targets.json').read_text()).get('fixtures', [])
    if not fixtures:
        return False, 'no fixture is listed in ci/targets.json'
    event = env.get('GITHUB_EVENT_NAME', '')
    if event == 'workflow_dispatch':
        if env.get('RUN_FIXTURES') == 'true':
            return True, 'manual dispatch with run_fixtures true'
        return False, 'manual dispatch without run_fixtures'
    if event != 'pull_request':
        return False, f'fixtures do not run on {event or "this event"}'
    repository, token = env['GITHUB_REPOSITORY'], env['GITHUB_TOKEN']
    hits = matching((changed or changed_paths)(repository, env['PR_NUMBER'], token), fixtures)
    if not hits:
        return False, 'no changed path starts the fixtures'
    try:
        used, runs = (minutes or month_minutes)(repository, token)
    except Exception as error:  # any failure to count leaves the fixtures off
        return False, f'billed minutes this month cannot be determined ({error})'
    if used > CEILING:
        return False, (f'billed minutes this month are {used} over {runs} runs, above the ceiling of {CEILING}: '
                       'fixtures run on manual dispatch only until the month ends')
    shown = ', '.join(hits[:5]) + (f' and {len(hits) - 5} more' if len(hits) > 5 else '')
    return True, f'changed paths start the fixtures ({shown}); {used} billed minutes this month over {runs} runs'


def main(root):
    try:
        run, reason = decide(root, os.environ)
    except Exception as error:  # the gate never fails the run: on any error the fixtures stay off
        run, reason = False, f'the gate could not decide ({type(error).__name__}: {error})'
    print(f'fixtures={"true" if run else "false"}')
    print(f'Fixtures {"run" if run else "do not run"}: {reason}', file=sys.stderr)
    summary = os.environ.get('GITHUB_STEP_SUMMARY')
    if summary:
        with open(summary, 'a') as out:
            out.write(f'**Fixtures {"run" if run else "do not run"}:** {reason}\n')
    return 0


if __name__ == '__main__':
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    raise SystemExit(main(sys.argv[1]))

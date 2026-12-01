#!/usr/bin/env python3
"""Decide whether a push to `implementation` repeats a tree the build matrix has already verified (#341 CI budget).

A squash or merge of a pull request whose head already passed the full build matrix produces a commit whose tree is
often byte-identical to that head. Re-running the whole matrix on it costs ~15 billed minutes and proves nothing new.
This prints `verified=true` only when ALL of these hold, and `verified=false` otherwise (including on any API error,
so the full matrix runs whenever there is doubt):

- the pushed commit is associated with a merged pull request;
- the pushed commit's tree equals that pull request's head commit's tree;
- a `pull_request` run of this workflow on that exact head concluded `success`, and every one of its jobs ran and
  succeeded (a draft-skipped run, whose jobs were all skipped, does not count).

Usage: already_verified.py OWNER/REPO PUSHED_SHA WORKFLOW_FILE   (token in GITHUB_TOKEN)
Standard library only."""
import json
import os
import sys
import urllib.request


def get(path):
    request = urllib.request.Request('https://api.github.com/' + path, headers={
        'Accept': 'application/vnd.github+json', 'Authorization': 'Bearer ' + os.environ['GITHUB_TOKEN'],
        'X-GitHub-Api-Version': '2022-11-28', 'User-Agent': 'build-matrix-ci'})
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def tree(repo, sha):
    return get(f'repos/{repo}/git/commits/{sha}')['tree']['sha']


def decide(repo, pushed, workflow):
    pulls = [p for p in get(f'repos/{repo}/commits/{pushed}/pulls') if p.get('merged_at')]
    if not pulls:
        return False, 'no merged pull request is associated with ' + pushed
    pushed_tree = tree(repo, pushed)
    for pull in pulls:
        head = pull['head']['sha']
        if tree(repo, head) != pushed_tree:
            continue
        runs = get(f'repos/{repo}/actions/workflows/{workflow}/runs?head_sha={head}&event=pull_request&status=success')
        for run in runs.get('workflow_runs', []):
            jobs = get(f'repos/{repo}/actions/runs/{run["id"]}/jobs?filter=latest&per_page=100')['jobs']
            if jobs and all(job['conclusion'] == 'success' for job in jobs):
                return True, (f'tree {pushed_tree} equals PR #{pull["number"]} head {head}, '
                              f'which passed run {run["id"]} with {len(jobs)} successful jobs')
        return False, f'PR #{pull["number"]} head {head} has the same tree but no fully successful matrix run'
    return False, 'the pushed tree differs from every associated pull request head'


def main():
    repo, pushed, workflow = sys.argv[1:4]
    try:
        verified, reason = decide(repo, pushed, workflow)
    except Exception as error:  # any doubt runs the full matrix
        verified, reason = False, 'could not establish prior verification: ' + str(error)
    print(reason, file=sys.stderr)
    print('verified=' + ('true' if verified else 'false'))


if __name__ == '__main__':
    main()

"""Select stable releases and mirror the exact upstream notes for each fork build."""
import argparse
import json
import os
import re
import subprocess
import sys
from urllib.request import Request, urlopen

START = '2026-12-25T21:59:58Z'  # upstream v0.1.14-beta.1


def releases(repo):
    page = 1
    while True:
        url = f'https://api.github.com/repos/{repo}/releases?per_page=100&page={page}'
        headers = {'Authorization': 'Bearer ' + os.environ['GH_TOKEN']}
        with urlopen(Request(url, headers=headers), timeout=30) as response:
            rows = json.load(response)
        for row in rows:
            if not row['draft'] and row['published_at']:
                yield row
        if len(rows) < 100:
            break
        page += 1


def release_notes(upstream, tag):
    for row in upstream:
        if row['tag_name'] == tag:
            return (row['body'] or '').encode('utf-8')
    raise ValueError(f'No published upstream release for {tag}')


def note_updates(upstream, fork):
    notes = {r['tag_name']: r['body'] or '' for r in upstream}
    for build in fork:
        base, sep, number = build['tag_name'].rpartition('-fork.')
        if sep and number.isdecimal() and base in notes and (build['body'] or '') != notes[base]:
            yield build, notes[base]


def sync_notes(upstream, fork):
    for build, body in note_updates(upstream, fork):
        path = f"repos/Jefferderp/wrappli/releases/{build['id']}"
        result = subprocess.check_output(
            ['gh', 'api', '--method', 'PATCH', path, '--input', '-'],
            input=json.dumps({'body': body}).encode(), timeout=60)
        updated = json.loads(result)
        if updated['tag_name'] != build['tag_name'] or (updated['body'] or '') != body:
            raise ValueError(f'Unexpected release returned by {path}')
        print('Updated notes for release', build['id'])


def pending(upstream, fork):
    done = {r['tag_name'].rsplit('-fork.', 1)[0] for r in fork
            if re.search(r'-fork\.\d+$', r['tag_name'])}
    for r in sorted(upstream, key=lambda item: (item['published_at'], item['id'])):
        tag = r['tag_name']
        if r['published_at'] < START or tag in done:
            continue
        # Require both signals: previews can be published without the GitHub flag.
        if r['prerelease'] is not False or not re.fullmatch(r'v[0-9]+\.[0-9]+\.[0-9]+', tag):
            continue
        if [a['name'] for a in r['assets'] if a['name'].endswith('.apk')] != ['wrappli.apk']:
            raise ValueError('Expected exactly one upstream wrappli.apk')
        return tag


def latest_build(fork):
    # GitHub's /latest ignores prereleases, including this fork's beta builds.
    versions = [(int(n), base) for r in fork
                for base, sep, n in [r['tag_name'].rpartition('-fork.')]
                if sep and n.isdecimal()]
    last, base = max(versions)
    if not re.fullmatch(r'v[0-9]+\.[0-9]+\.[0-9]+(?:-[A-Za-z0-9.]+)?', base):
        raise ValueError('Unexpected fork base')
    return last, base


def fork_update(upstream, fork, build):
    # Only rebuild the last published base, never silently merge a newer release.
    last, base = latest_build(fork)
    if build <= last:
        return None
    rows = [r for r in upstream if r['tag_name'] == base]
    if not rows:
        raise ValueError('Current fork base is no longer published')
    return pending(rows, [])


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument('--notes', metavar='UPSTREAM_TAG')
    mode.add_argument('--sync-notes', action='store_true')
    args = parser.parse_args()
    upstream = list(releases('arikw/wrappli'))
    if args.notes is not None:
        sys.stdout.buffer.write(release_notes(upstream, args.notes))
        sys.exit(0)
    fork = list(releases('Jefferderp/wrappli'))
    if args.sync_notes:
        sync_notes(upstream, fork)
        sys.exit(0)
    manual_update = os.getenv('FORK_UPDATE') == 'true'
    if manual_update:
        build = int(subprocess.check_output(['git', 'rev-list', '--count', 'HEAD']))
        tag = fork_update(upstream, fork, build)
    else:
        tag = pending(upstream, fork)
    if tag:
        print(tag, 'stable')
        with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
            print(f'upstream={tag}', file=out)
    elif not manual_update:
        last, base = latest_build(fork)
        print(f'No pending stable upstream releases. Published build: {base}-fork.{last}')
        with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
            print(f'published={base}-fork.{last}', file=out)
    else:
        print('No new fork commits on an eligible stable base.')

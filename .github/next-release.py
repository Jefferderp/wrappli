"""Select one published release at a time; a failed publication remains pending."""
import json
import os
import re
import subprocess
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


def pending(upstream, fork):
    done = {r['tag_name'].rsplit('-fork.', 1)[0] for r in fork
            if re.search(r'-fork\.\d+$', r['tag_name'])}
    for r in sorted(upstream, key=lambda item: (item['published_at'], item['id'])):
        tag = r['tag_name']
        if r['published_at'] < START or tag in done:
            continue
        if not re.fullmatch(r'v[0-9]+\.[0-9]+\.[0-9]+(?:-[A-Za-z0-9.]+)?', tag):
            raise ValueError('Unexpected upstream tag format; review manually')
        if [a['name'] for a in r['assets'] if a['name'].endswith('.apk')] != ['wrappli.apk']:
            raise ValueError('Expected exactly one upstream wrappli.apk')
        return tag, r['prerelease']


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
    upstream = releases('arikw/wrappli')
    fork = list(releases('Jefferderp/wrappli'))
    manual_update = os.getenv('FORK_UPDATE') == 'true'
    if manual_update:
        build = int(subprocess.check_output(['git', 'rev-list', '--count', 'HEAD']))
        item = fork_update(upstream, fork, build)
    else:
        item = pending(upstream, fork)
    if item:
        tag, beta = item
        print(tag, 'pre-release' if beta else 'stable')
        with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
            print(f'upstream={tag}\nbeta={str(beta).lower()}', file=out)
    elif not manual_update:
        last, base = latest_build(fork)
        print(f'No pending upstream releases. Published build: {base}-fork.{last}')
        with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
            print(f'published={base}-fork.{last}', file=out)
    else:
        print('No new fork commits to release.')

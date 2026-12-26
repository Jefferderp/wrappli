"""Select one published release at a time; a failed publication remains pending."""
import json
import os
import re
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


if __name__ == '__main__':
    item = pending(releases('arikw/wrappli'), releases('Jefferderp/wrappli'))
    if item:
        tag, beta = item
        print(tag, 'pre-release' if beta else 'stable')
        with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
            print(f'upstream={tag}\nbeta={str(beta).lower()}', file=out)
    else:
        print('All upstream releases are already published.')

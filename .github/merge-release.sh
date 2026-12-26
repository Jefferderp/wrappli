#!/usr/bin/env bash
# Run from the original fork SHA on both the test and publish runners.
set -euo pipefail
tag=$1
[[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+(-[A-Za-z0-9.]+)?$ ]] || exit 1
git fetch --no-tags https://github.com/arikw/wrappli.git "refs/tags/$tag"
release=$(git rev-parse 'FETCH_HEAD^{commit}')
if git merge-base --is-ancestor "$release" HEAD; then
    exit 0
fi

# Use the same metadata so both jobs must produce the same commit ID.
git config user.name 'github-actions[bot]'
git config user.email '41898282+github-actions[bot]@users.noreply.github.com'
export GIT_AUTHOR_DATE GIT_COMMITTER_DATE
GIT_AUTHOR_DATE=$(git log -1 --format=%cI "$release")
GIT_COMMITTER_DATE=$GIT_AUTHOR_DATE
status=0
git merge --no-ff --no-commit "$release" || status=$?
(( status <= 1 ))
[[ $(git rev-parse MERGE_HEAD) == "$release" ]]
# Never adopt upstream workflows or scripts, even for clean merges.
git add -A -- .github
git restore --source=HEAD --staged --worktree -- .github
git diff --cached --exit-code HEAD -- .github
if [[ -n $(git ls-files -u) ]]; then
    git status --short
    exit 1
fi
git commit -m "Merge upstream Wrappli $tag"

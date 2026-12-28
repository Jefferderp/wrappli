#!/usr/bin/env bash
# Read-only. Never run the downloaded APK or source from the tag.
set -euo pipefail
last=$(git log -1 --format=%ct -- .github/release-audit.md)
now=$(date -u +%s)
if [[ -n $last ]] && (( now / 86400 - last / 86400 < 30 )); then
    echo 'Published APK audit not due yet.'
    exit 0
fi

[[ $TAG =~ ^v[0-9]+\.[0-9]+\.[0-9]+(-[A-Za-z0-9.]+)?-fork\.[1-9][0-9]*$ ]]
sha=$(git rev-parse --verify "refs/tags/$TAG^{commit}")
git merge-base --is-ancestor "$sha" HEAD
test "$(git rev-list --count "$sha")" = "${TAG##*.}"
dir=$(mktemp -d "$RUNNER_TEMP/audit.XXXXXXXX")
git show "$sha:shell/src/main/assets/http-mic.js" > "$dir/expected.js"
test -s "$dir/expected.js"
cd "$dir"
gh release download "$TAG" --repo Jefferderp/wrappli --pattern wrappli.apk --pattern SHA256SUMS
sha256sum wrappli.apk > actual
cmp actual SHA256SUMS
read -r digest _ < actual

tools="$ANDROID_HOME/build-tools/36.0.0"
cert=127c8dab7c140668681151fc2e90cef443dd0e986fc766a25f930cb7eff063e5
"$tools/apksigner" verify --min-sdk-version 24 --verbose --print-certs wrappli.apk > certs
for v in 2 3; do
    grep -Fx "Verified using v$v scheme (APK Signature Scheme v$v): true" certs
done
# Accept both apksigner output formats but only the pinned signer.
signer=$(grep -E '^(Signer #[0-9]+|V[0-9.]+ Signer):? certificate SHA-256 digest: ' certs | cut -d' ' -f6 | sort -u)
test "$signer" = "$cert"
"$tools/zipalign" -c -P 16 4 wrappli.apk
"$tools/aapt2" dump badging wrappli.apk > manifest.txt
grep -F "package: name='net.wzmn.wrappli'" manifest.txt | grep -F "versionName='${TAG#v}'" | grep -F "versionCode='${TAG##*.}'"
grep -Fx "application-label:'Wrappli'" manifest.txt
unzip -p wrappli.apk assets/template.apk > template.apk
unzip -p template.apk assets/http-mic.js | cmp - expected.js

url="$GITHUB_SERVER_URL/$GITHUB_REPOSITORY"
{
    echo 'report<<END_REPORT'
    echo '# Wrappli published APK integrity check'
    echo
    echo "[Passed on $(date -u +%F) UTC]($url/actions/runs/$GITHUB_RUN_ID) · [$TAG]($url/releases/tag/$TAG) · [Source $sha]($url/commit/$sha)"
    echo
    echo "- wrappli.apk SHA-256 matches SHA256SUMS: $digest"
    echo "- APK v2 and v3 signatures verified. Pinned signing certificate SHA-256: $cert"
    echo "- Package net.wzmn.wrappli, label Wrappli, version ${TAG#v}, build ${TAG##*.} and APK alignment verified."
    echo '- Embedded template.apk contains the exact http-mic.js from the release tag.'
    echo END_REPORT
} >> "$GITHUB_OUTPUT"

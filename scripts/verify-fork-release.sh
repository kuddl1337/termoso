#!/usr/bin/env bash
# Checks the files of a fork release before it is published. Run from the
# repository root; only the committed public values are trusted.
#
#   scripts/verify-fork-release.sh <dir with the release assets> <version>
#
# Needs jq, minisign, apksigner and aapt2 (override with APKSIGNER / AAPT2).
set -euo pipefail

dir=$1
version=$2
apksigner=${APKSIGNER:-apksigner}
aapt2=${AAPT2:-aapt2}
repo=kuddl1337/termoso

fail() {
  echo "::error::release check: $1"
  exit 1
}

[[ "$version" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)-fork\.([1-9][0-9]?)$ ]] || fail "unexpected version $version"
# Same rule as app/build.gradle.kts.
code=$(((BASH_REMATCH[1] * 10000 + BASH_REMATCH[2] * 100 + BASH_REMATCH[3]) * 100 + BASH_REMATCH[4]))

apk="termoso-$version-arm64-v8a.apk"
exe="termoso-$version-x64-setup.exe"
server="termoso-server-$version-amd64.tar.gz"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# Exactly these files, and every one of them covered by the checksums.
expected=$(printf '%s\n' SHA256SUMS.txt latest.json "$apk" "$exe" "$exe.sig" "$server" | LC_ALL=C sort)
[ "$(find "$dir" -mindepth 1 -printf '%f\n' | LC_ALL=C sort)" = "$expected" ] || fail "unexpected set of files"
[ "$(awk '{print $2}' "$dir/SHA256SUMS.txt" | LC_ALL=C sort)" = "$(grep -vx SHA256SUMS.txt <<<"$expected")" ] \
  || fail "SHA256SUMS.txt does not list every file"
(cd "$dir" && sha256sum --check --strict --quiet SHA256SUMS.txt) || fail "checksum mismatch"

# Android: our certificate, our package, this version.
want=$(tr -d ': \r\n' <apps/android/release-cert.sha256 | tr 'A-F' 'a-f')
got=$("$apksigner" verify --print-certs "$dir/$apk" | sed -n 's/.*certificate SHA-256 digest: *//p' | sort -u)
[ -n "$want" ] && [ "$got" = "$want" ] || fail "APK certificate differs from release-cert.sha256"
badging=$("$aapt2" dump badging "$dir/$apk")
package=$(sed -n "s/^package: name='\([^']*\)' versionCode='\([^']*\)' versionName='\([^']*\)'.*/\1 \2 \3/p" <<<"$badging")
[ "$package" = "com.termoso.android $code $version" ] || fail "APK is '$package', expected com.termoso.android $code $version"

# Windows: signed with our updater key, and the signature names this version.
jq -r .plugins.updater.pubkey apps/desktop/src-tauri/tauri.conf.json | base64 -d >"$work/updater.pub"
base64 -d "$dir/$exe.sig" >"$work/installer.minisig"
minisign -V -q -p "$work/updater.pub" -x "$work/installer.minisig" -m "$dir/$exe" \
  || fail "installer signature does not match the pubkey in tauri.conf.json"
grep -q "^trusted comment: .*$(printf '\t')version:${version//./\\.}\$" "$work/installer.minisig" \
  || fail "installer signature is not bound to version $version"

# The update manifest the Windows app reads.
url="https://github.com/$repo/releases/download/v$version/$exe"
jq -e --arg v "$version" --arg url "$url" --rawfile sig "$dir/$exe.sig" '
  .version == $v
  and (.platforms | keys) == ["windows-x86_64", "windows-x86_64-nsis"]
  and ([.platforms[] | .url == $url and .signature == $sig] | all)
' "$dir/latest.json" >/dev/null || fail "latest.json does not match the installer"

echo "release check passed for $version"

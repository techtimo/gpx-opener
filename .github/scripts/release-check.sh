#!/usr/bin/env bash
# Entscheidet anhand von app/build.gradle.kts, ob ein Release fällig ist.
#
# Gibt es zu versionName noch keinen Tag, ist eine neue Version gemeint. Dann müssen alle
# Voraussetzungen stimmen, sonst schlägt der Lauf fehl. Braucht die vollständige Historie mit Tags.
set -euo pipefail

gradle=app/build.gradle.kts
fail() { echo "::error::$1"; exit 1; }
name_in() { sed -n 's/.*versionName = "\(.*\)".*/\1/p'; }
code_in() { sed -n 's/.*versionCode = \([0-9]*\).*/\1/p'; }

name=$(name_in < "$gradle")
code=$(code_in < "$gradle")
[[ $name =~ ^[0-9]+(\.[0-9]+){1,2}$ ]] || fail "versionName \"$name\" hat nicht die Form 1.2 oder 1.2.3"
[[ $code =~ ^[1-9][0-9]*$ ]] || fail "versionCode fehlt oder ist ungültig"
tag="v$name"

out() { echo "$1" >> "${GITHUB_OUTPUT:-/dev/stdout}"; }

if git rev-parse -q --verify "refs/tags/$tag" > /dev/null; then
    released=$(git show "$tag:$gradle" | code_in)
    [ "$code" = "$released" ] ||
        fail "versionCode ist $code, aber $tag wurde mit $released veröffentlicht. versionName auch erhöhen."
    echo "::notice::$tag ist schon veröffentlicht, kein neues Release."
    out "release=false"
    exit 0
fi

last=$(git tag -l 'v*' | sort -V | tail -n 1)
if [ -n "$last" ]; then
    [ "$(printf '%s\n' "$last" "$tag" | sort -V | tail -n 1)" = "$tag" ] ||
        fail "$tag ist älter als das letzte Release $last"
    last_code=$(git show "$last:$gradle" | code_in)
    [ "$code" -gt "$last_code" ] ||
        fail "versionCode $code muss größer sein als $last_code aus $last"
fi

notes="fastlane/metadata/android/de-DE/changelogs/$code.txt"
[ -s "$notes" ] || fail "Versionshinweise fehlen: $notes"
[ "$(wc -m < "$notes")" -le 500 ] || fail "$notes ist länger als die 500 Zeichen, die Google Play erlaubt"

echo "::notice::$tag (versionCode $code) wird veröffentlicht, sobald dieser Stand auf main ist."
out "release=true"
out "tag=$tag"
out "notes=$notes"

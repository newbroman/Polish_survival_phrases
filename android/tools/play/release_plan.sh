#!/usr/bin/env bash
# Decides what release.yml builds: version code, version name and release notes. Run from the root of the checkout
# being built. Writes code=, name=, release_name=, override_code=, suffix=, notes_dir= to $GITHUB_OUTPUT.
#
#   KIND=test     a test build for Internal testing: version code max(highest on Play, code in Gradle) + 1, name as
#                 written (no "-test" suffix: Martin, 27 Dec 2026; the code tells builds apart), notes
#                 "Test build: <branch> @ <commit>" and the first line of store/whatsnew.
#                 Only to Internal testing. Promoted later, unchanged, with promote_from (play_promote.py).
#   KIND=release  the code and name written in build.gradle.kts and the notes in store/whatsnew (the old way);
#                 stops early if Play already has that code or a higher one.
# Nothing is ever uploaded straight to production: only promotion reaches it.
#
# Environment: KIND, TRACK, PKG, GRADLE_FILE, LABEL (branch or pull request), SHA, TOOLS (folder holding
# play_version_code.py), PLAY_KEY (may be empty only for KIND=release), WHATSNEW_DIR (default store/whatsnew).
set -euo pipefail
WHATSNEW_DIR=${WHATSNEW_DIR:-store/whatsnew}
out=${GITHUB_OUTPUT:-/dev/stdout}
summary=${GITHUB_STEP_SUMMARY:-/dev/stderr}
err() { echo "::error::$*"; exit 1; }

case "$KIND" in test|release) ;; *) err "kind must be test or release, not '$KIND'";; esac
[ "$TRACK" != production ] || err "nothing is uploaded straight to production: build to internal, test, then promote (promote_from internal, track production)"
[ "$KIND" = release ] || [ "$TRACK" = internal ] || err "a test build goes to Internal testing only, not '$TRACK'"

name=$(sed -n 's/^ *versionName *= *"\(.*\)".*/\1/p' "$GRADLE_FILE" | head -1)
code=$(sed -n 's/^ *versionCode *= *\([0-9][0-9]*\).*/\1/p' "$GRADLE_FILE" | head -1)
[ -n "$name" ] && [ -n "$code" ] || err "could not read versionName and versionCode from $GRADLE_FILE"
ls "$WHATSNEW_DIR"/whatsnew-* >/dev/null 2>&1 || err "no release notes in $WHATSNEW_DIR"

play_max=""
if [ -n "${PLAY_KEY:-}" ]; then
  pip install --quiet google-auth requests
  res=$(mktemp)
  GITHUB_OUTPUT="$res" python3 "$TOOLS/play_version_code.py" "$PKG" "$code"
  play_max=$(sed -n 's/^play_max=//p' "$res"); next=$(sed -n 's/^next=//p' "$res")
  [ -n "$play_max" ] && [ -n "$next" ] || err "could not read the version codes from Play"
elif [ "$KIND" = test ]; then
  err "PLAY_SERVICE_ACCOUNT_JSON is not set: a test build needs it to choose its version code"
else
  echo "::warning::PLAY_SERVICE_ACCOUNT_JSON is not set: the version code was not checked against Play"
fi

if [ "$KIND" = test ]; then
  new_code=$next; suffix=""; new_name=$name; override=$next
  notes_dir=$(mktemp -d)
  for f in "$WHATSNEW_DIR"/whatsnew-*; do
    first=$(grep -m1 -v '^[[:space:]]*$' "$f" || true)
    python3 -c 'import sys; sys.stdout.write(sys.argv[1][:500])' "Test build: $LABEL @ ${SHA:0:7}
$first" > "$notes_dir/$(basename "$f")"
  done
else
  if [ -n "$play_max" ] && [ "$play_max" -ge "$code" ]; then
    err "Play already has version code $play_max, and build.gradle.kts says $code: raise versionCode above $play_max, or promote the build you tested (promote_from internal)"
  fi
  new_code=$code; suffix=""; new_name=$name; override=""; notes_dir=$WHATSNEW_DIR
  for f in "$WHATSNEW_DIR"/whatsnew-*; do [ "$(wc -m < "$f")" -le 500 ] || err "$f is over 500 characters"; done
fi

{
  echo "code=$new_code"; echo "name=$new_name"; echo "release_name=$new_name ($new_code)"
  echo "override_code=$override"; echo "suffix=$suffix"; echo "notes_dir=$notes_dir"
} >> "$out"
{
  echo "### $KIND build: $new_name (code $new_code) from $LABEL @ ${SHA:0:7}, track $TRACK"
  echo; echo "Release notes:"; echo '```'; cat "$notes_dir"/whatsnew-*; echo; echo '```'
} >> "$summary"

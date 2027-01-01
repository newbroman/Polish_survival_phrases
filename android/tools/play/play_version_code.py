"""Find the highest version code Google Play holds for an app, and the code the next build should use.

Read-only: it opens a Play edit, reads every track and every uploaded bundle and APK, then deletes the edit
without committing it, so nothing on Play changes. Play refuses any version code it has seen before, on any track,
even one whose release was later replaced, so the uploaded bundles count as well as what the tracks hold now.

Used by .github/workflows/release.yml before a build (the Hollingham Apps "test builds go through Internal testing"
procedure). Reads the service-account key from PLAY_KEY.

Usage: play_version_code.py <package> [<code in build.gradle.kts>]
Prints a table of tracks, then the highest code and the next code: max(highest on Play, code in Gradle) + 1.
In GitHub Actions it also writes play_max=, gradle=, next= to $GITHUB_OUTPUT and the table to the step summary.
"""
import json, os, sys
from google.oauth2 import service_account
from google.auth.transport.requests import AuthorizedSession

pkg = sys.argv[1]
gradle_code = int(sys.argv[2]) if len(sys.argv) > 2 and sys.argv[2] else 0

creds = service_account.Credentials.from_service_account_info(
    json.loads(os.environ["PLAY_KEY"]), scopes=["https://www.googleapis.com/auth/androidpublisher"])
s = AuthorizedSession(creds)
base = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{pkg}/edits"


def ok(r):
    if r.status_code >= 300:
        print(f"::error::Play answered {r.status_code}: {r.text[:500]}")
        sys.exit(1)
    return r.json() if r.text else {}


edit = ok(s.post(base, json={}))["id"]
try:
    tracks = ok(s.get(f"{base}/{edit}/tracks")).get("tracks", [])
    bundles = [int(b["versionCode"]) for b in ok(s.get(f"{base}/{edit}/bundles")).get("bundles", [])]
    apks = [int(a["versionCode"]) for a in ok(s.get(f"{base}/{edit}/apks")).get("apks", [])]
    # Testers: the API shows only Google Groups on a track, not the Play Console's email lists
    internal_groups = None
    r = s.get(f"{base}/{edit}/testers/internal")
    if r.status_code < 300:
        internal_groups = r.json().get("googleGroups", [])
finally:
    s.delete(f"{base}/{edit}")  # never committed: nothing changes on Play

rows, track_max = [], 0
for t in sorted(tracks, key=lambda t: t["track"]):
    rels = t.get("releases", []) or [{}]
    for rel in rels:
        codes = [int(c) for c in rel.get("versionCodes", [])]
        track_max = max([track_max] + codes)
        rows.append((t["track"], rel.get("status", "-"), rel.get("name", "-"), ",".join(map(str, codes)) or "-"))

play_max = max([track_max] + bundles + apks)
nxt = max(play_max, gradle_code) + 1

lines = [f"Play version codes for {pkg}", "", "| track | status | release | codes |", "|---|---|---|---|"]
lines += [f"| {a} | {b} | {c} | {d} |" for a, b, c, d in rows]
lines += ["",
          f"- highest code on any track: {track_max}",
          f"- highest uploaded bundle: {max(bundles, default=0)}; APK: {max(apks, default=0)}",
          f"- highest on Play: **{play_max}**; in build.gradle.kts: {gradle_code or '-'}; next: **{nxt}**",
          f"- internal testers, Google Groups: {internal_groups if internal_groups is not None else 'not readable'}"
          " (Play Console email lists are not shown by the API)"]
text = "\n".join(lines)
print(text)
with open(os.environ.get("GITHUB_STEP_SUMMARY", os.devnull), "a") as f:
    f.write(text + "\n")
with open(os.environ.get("GITHUB_OUTPUT", os.devnull), "a") as f:
    f.write(f"play_max={play_max}\ngradle={gradle_code}\nnext={nxt}\n")

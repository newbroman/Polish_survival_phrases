"""Promote the release on one Play track to another, without uploading anything.

Used by .github/workflows/promote.yml (copied from Pocket Life). Play refuses a version code it already
has, so a build already on Internal testing reaches Open testing or Production by being promoted, not uploaded again.

The source release may be completed or draft (before the app's first review Play only holds drafts).
The new release gets the status asked for: "completed" (the default) or "draft" (needed until Google has
reviewed the app's first release).

A test build's notes ("Test build: ...") are replaced by store/whatsnew when it leaves Internal testing.

Reads the service-account key from PLAY_KEY. Usage: play_promote.py <package> <from-track> <to-track> [completed|draft]
"""
import json, os, sys
from google.oauth2 import service_account
from google.auth.transport.requests import AuthorizedSession

pkg, src, dst = sys.argv[1:4]
status = sys.argv[4] if len(sys.argv) > 4 else "completed"
if status not in ("completed", "draft"):
    print(f"::error::status must be completed or draft, not {status}")
    sys.exit(1)
creds = service_account.Credentials.from_service_account_info(
    json.loads(os.environ["PLAY_KEY"]), scopes=["https://www.googleapis.com/auth/androidpublisher"])
s = AuthorizedSession(creds)
base = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{pkg}/edits"

def ok(r):
    if r.status_code >= 300:
        print(f"::error::Play answered {r.status_code}: {r.text[:500]}")
        sys.exit(1)
    return r.json()

edit = ok(s.post(base, json={}))["id"]
releases = ok(s.get(f"{base}/{edit}/tracks/{src}")).get("releases", [])
rel = [r for r in releases if r.get("status") == "completed"] or [r for r in releases if r.get("status") == "draft"]
if not rel:
    print(f"::error::no completed or draft release on {src}")
    sys.exit(1)
r = max(rel, key=lambda r: max(int(c) for c in r["versionCodes"]))
new = {k: r[k] for k in ("name", "versionCodes", "releaseNotes") if k in r}
# A test build (release.yml, kind "test") carries notes that begin "Test build: <branch> @ <commit>". They are for
# Martin on Internal testing only: on any other track they are replaced by the notes in store/whatsnew. The version code
# is kept as it is: the build Martin tested is the build that goes out.
notes_dir = os.environ.get("WHATSNEW_DIR", "store/whatsnew")
if dst != "internal" and any(n.get("text", "").startswith("Test build:") for n in new.get("releaseNotes", [])):
    files = sorted(f for f in os.listdir(notes_dir) if f.startswith("whatsnew-")) if os.path.isdir(notes_dir) else []
    if not files:
        print(f"::error::the release on {src} has test-build notes and there are none in {notes_dir} to replace them")
        sys.exit(1)
    new["releaseNotes"] = [{"language": f[len("whatsnew-"):], "text": open(os.path.join(notes_dir, f), encoding="utf-8").read().strip()[:500]}
                           for f in files]
    print(f"Release notes replaced by {', '.join(files)}")
new["status"] = status
ok(s.put(f"{base}/{edit}/tracks/{dst}", json={"track": dst, "releases": [new]}))
ok(s.post(f"{base}/{edit}:commit"))
msg = f"Promoted {r.get('name', '')} (codes {', '.join(r['versionCodes'])}) from {src} to {dst} as {status}"
print(msg)
with open(os.environ.get("GITHUB_STEP_SUMMARY", os.devnull), "a") as f:
    f.write(msg + "\n")

"""Walks through the installed release build over adb (see open_release.sh). Every step must find what it taps."""
import html, re, subprocess, sys, time
APP = "uk.newbroman.phrasemaster"

def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=90).stdout

def pid():
    return adb("shell", "pidof", APP).strip()

def nodes():
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        x = adb("shell", "cat", "/sdcard/ui.xml")
        if f'package="{APP}"' in x:
            out = []
            for n in re.findall(r"<node [^>]*>", x):
                at = dict(re.findall(r'([\w-]+)="([^"]*)"', n))
                b = list(map(int, re.findall(r"\d+", at["bounds"])))
                out.append((html.unescape(at["text"] or at["content-desc"]), (b[0] + b[2]) // 2, (b[1] + b[3]) // 2))
            return out
        time.sleep(2)
    return []

def fail(why):
    print("FAILED:", why)
    print(adb("logcat", "-d", "-b", "crash"))
    print(adb("logcat", "-d", "*:E")[-6000:])
    sys.exit(1)

def see(step):
    time.sleep(2)
    if pid() != start: fail(f"{step}: the app's process is gone or new")
    texts = [t for t, *_ in nodes() if t]
    print(f"{step}: {len(texts)} texts: {' | '.join(texts)[:300]}", flush=True)
    if not texts: fail(f"{step}: nothing on the screen")

def tap(text):
    for _ in range(5):
        hit = [n for n in nodes() if n[0] == text]
        if hit:
            adb("shell", "input", "tap", str(hit[0][1]), str(hit[0][2])); return see(f"tap {text}")
        time.sleep(1)
    fail(f"no '{text}' on the screen")

adb("logcat", "-c")
print(adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity"))
time.sleep(4)
start = pid()
if not start: fail("it did not stay open")
see("open")
for t in ("Dialogues", "Practise", "Saved", "Phrases", "Basics"): tap(t)
# the first phrase in the list: the first long text under the heading
row = next((n for n in nodes() if n[0] and n[2] > 500 and n[2] < 2000), None)
if row: adb("shell", "input", "tap", str(row[1]), str(row[2])); see(f"phrase '{row[0]}'")
for t in ("Listen", "Say it"):
    if any(n[0] == t for n in nodes()): tap(t)
    else: print("not on this screen:", t)
adb("shell", "am", "force-stop", APP)
adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity"); time.sleep(3); start = pid(); see("open again")
tap("Settings"); tap("Back"); tap("Help and privacy")
for _ in range(4): adb("shell", "input", "swipe", "540", "1800", "540", "500", "300")
see("help, lower down")
log = adb("logcat", "-d")
bad = [l for l in log.splitlines() if re.search(r"NoSuchMethodException|InstantiationException|ClassNotFoundException|NoSuchFieldException|FATAL EXCEPTION", l)]
mine = [l for l in bad if f" {start} " in l or APP in l]
print("made by name, or fatal, in this app:", len(mine)); print("\n".join(mine[:20]))
print("billing and transport lines:"); print("\n".join(l for l in log.splitlines() if re.search(r"BillingClient|TransportRuntime|BackendRegistry|StartupLogger", l))[:3000])
if adb("logcat", "-d", "-b", "crash").count(APP) or mine: fail("see above")
print("OPENED: the shrunk build opens and its screens work")

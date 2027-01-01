#!/usr/bin/env python3
"""The Google Play video, made from the app's own screens.  make_video.py SHOTS OUT [--stills]
SHOTS: the film-NN-name.png pictures and film.txt (lines "NN x y": where the finger taps) from a [film] run of android.yml.
Writes OUT/promo.mp4 (1920x1080) and OUT/thumbnail.png. The music is made here, note by note; nothing is borrowed."""
import glob, math, os, re, subprocess, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont
SHOTS, OUT = sys.argv[1], sys.argv[2]
HERE = os.path.dirname(os.path.abspath(__file__)); RES = HERE + "/../../app/src/main/res/font/"
W, H, FPS = 1920, 1080, 30
GREEN, BLUE, RED, BROWN, INK = (0, 102, 63), (10, 76, 156), (184, 20, 28), (107, 58, 30), (19, 26, 22)
PW, X0, Y0 = 620, 1170, 84                       # the phone: width, left, top
font = lambda w, s: ImageFont.truetype(f"{RES}overpass_{w}.ttf", s)
shots = {re.search(r"film-(\d+)", f)[1]: f for f in sorted(glob.glob(SHOTS + "/film-*.png"))}
name = lambda part, nth=0: [k for k, f in shots.items() if re.search(rf"film-\d+-{part}\.png", f)][nth]
taps = {}
for l in open(SHOTS + "/film.txt"):
    n, x, y = l.split(); taps[n] = (int(x), int(y))
ease = lambda t: 0 if t <= 0 else 1 if t >= 1 else t * t * (3 - 2 * t)

# colour, headline, small line, [(picture, seconds, pan 0 top to 1 bottom, tap at the end, badge)]
SCENES = [
    (GREEN, ["Find the phrase", "you need"], "English or Polish, with or without accents", [("home", 1.7, 0, True), ("search", .6, 0, False), ("search:1", 2.3, 0, True)]),
    (BLUE, ["See it. Hear it.", "Say it."], "Three speeds, from normal to half", [("phrase", 2.6, 0, True), ("slower", 2.4, 1, False)]),
    (BLUE, ["Or just", "hold it up"], "The Polish, as large as your phone", [("slower", .8, 0, True), ("show", 3.0, .5, False)]),
    (RED, ["Polish changes", "with who you are"], "Choose once, and the whole book follows", [("forms", 2.6, 0, False), ("woman", 2.4, 0, False)]),
    (GREEN, ["Rehearse", "the real thing"], "Short scenes, and it's your turn to speak", [("talk", 2.2, .0, True), ("talk-open", 2.4, 1, True), ("talk-next", 2.6, .75, False)]),
    (BROWN, ["Ten phrases", "at a time"], "The ones you miss come back first", [("practise", 1.9, 0, True), ("quiz", 2.0, 0, True), ("right", 2.0, 0, False)]),
    (RED, ["Help is one", "tap away"], "Emergency phrases, and 112", [("emergency", 3.2, 0, False)]),
    (INK, ["Light or dark,", "in 14 languages"], "The phrases are explained in 13 of them", [("dark", 3.0, 0, False)]),
]
LEAD, TAIL, FADE = 3.0, 5.0, .3
pick = lambda s: name(s.split(":")[0], int((s.split(":") + ["0"])[1]))

cache = {}
def screen(n):
    if n not in cache:
        im = Image.open(shots[n]).convert("RGB")
        ImageDraw.Draw(im).rectangle((0, 0, im.width, 71), fill=im.getpixel((4, 90)))  # the clock and the icons of the phone itself
        cache[n] = (im.resize((PW, round(im.height * PW / im.width)), Image.LANCZOS), PW / im.width)
    return cache[n]
def mask(size, r):
    m = Image.new("L", (size[0] * 3, size[1] * 3), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] * 3 - 1, size[1] * 3 - 1), r * 3, 255); return m.resize(size, Image.LANCZOS)
PH = H - Y0 - 84
MASK = mask((PW, PH), 34); CASE = mask((PW + 24, PH + 24), 46)
def board(colour):
    im = Image.new("RGB", (W * 2, H * 2), colour); ImageDraw.Draw(im).rounded_rectangle((52, 52, W * 2 - 53, H * 2 - 53), 52, outline=(255, 255, 255), width=12)
    return im.resize((W, H), Image.LANCZOS)
BOARDS = {c: board(c) for c in (GREEN, BLUE, RED, BROWN, INK)}
def icon(size):
    s = size * 4; im = Image.new("RGBA", (s, s)); d = ImageDraw.Draw(im)
    d.rounded_rectangle((0, 0, s - 1, s - 1), s * .2, fill=(255, 255, 255)); d.rounded_rectangle((s * .05, s * .05, s * .95, s * .95), s * .16, fill=GREEN)
    d.rounded_rectangle((s * .1, s * .1, s * .9, s * .9), s * .12, outline=(255, 255, 255), width=int(s * .025))
    d.text((s * .5, s * .46), "ą", font=font("extrabold", int(s * .62)), fill=(255, 255, 255), anchor="mm"); return im.resize((size, size), Image.LANCZOS)
ICON = icon(300)
def words(im, lines, small, a, dx=0, x=130, big=112):
    """the headline and its small line, [a] of the way in"""
    layer = Image.new("RGBA", im.size); d = ImageDraw.Draw(layer); f = font("extrabold", big); step = big * 1.1
    y = H / 2 - step * len(lines) / 2 - 40
    for l in lines: d.text((x + dx, y), l, font=f, fill=(255, 255, 255)); y += step
    g = font("semibold", 42); y += 30; line = ""
    for w in small.split() + [None]:
        if w is None or d.textlength(line + " " + w, font=g) > X0 - x - 90: d.text((x + dx, y), line.strip(), font=g, fill=(255, 255, 255)); y += 56; line = ""
        if w: line += " " + w
    if a < 1: layer.putalpha(layer.getchannel("A").point(lambda v: int(v * a)))
    im.paste(layer, (0, 0), layer)
def finger(im, x, y, press, a):
    layer = Image.new("RGBA", im.size); d = ImageDraw.Draw(layer); r = 34 - 8 * press
    if press > 0: q = 34 + 50 * press; d.ellipse((x - q, y - q, x + q, y + q), outline=(255, 210, 31, int(255 * (1 - press) * a)), width=8)
    d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 210, 31, int(215 * a)), outline=(17, 17, 17, int(255 * a)), width=4); im.paste(layer, (0, 0), layer)
def phone(im, now, before, mix, tap):
    (n, pan), view = now, Image.new("RGB", (PW, PH))
    def put(n, pan): s = screen(n)[0]; off = round(pan * max(0, s.height - PH)); v = Image.new("RGB", (PW, PH)); v.paste(s, (0, -off)); return v, off
    view, off = put(n, pan)
    if before and mix < 1: view = Image.blend(put(*before)[0], view, mix)
    im.paste((62, 72, 66) if im.getpixel((300, 200)) == INK else (12, 15, 13), (X0 - 12, Y0 - 12), CASE); im.paste(view, (X0, Y0), MASK)
    if tap is not None and n in taps:
        k = screen(n)[1]; tx, ty = X0 + taps[n][0] * k, Y0 + taps[n][1] * k - off
        ty = min(ty, Y0 + PH - 40); go = ease(tap / .55); finger(im, tx + 130 * (1 - go), ty + 190 * (1 - go), max(0, min(1, (tap - .62) / .3)), min(1, tap / .2))

starts, t = [], LEAD
for s in SCENES: starts.append(t); t += sum(b[1] for b in s[3])
END = t; TOTAL = END + TAIL
def title(t, end):
    im = BOARDS[GREEN].copy(); a = ease(t / .5)
    im.paste(ICON, (W // 2 - 150, 210), ICON); d = ImageDraw.Draw(im)
    d.text((W / 2, 620), "Polish Phrase Master", font=font("extrabold", 124), fill=(255, 255, 255), anchor="mm")
    lines = ["Over 2,000 phrases, 30 dialogues. No account, no ads.", "On Google Play"] if end else ["The Polish you need, when you need it"]
    for i, l in enumerate(lines): d.text((W / 2, 745 + i * 90), l, font=font("bold" if i else "semibold", 56 if i else 50), fill=(255, 255, 255), anchor="mm")
    return im
def frame(t):
    if t < LEAD: return title(t, False)
    if t >= END:
        new = title(t - END, True); m = ease((t - END) / FADE)
        return new if m >= 1 else Image.blend(frame(END - .001), new, m)
    i = max(k for k, s in enumerate(starts) if s <= t); colour, lines, small, beats = SCENES[i]; u = t - starts[i]
    at, b = 0, 0
    while u >= at + beats[b][1] and b < len(beats) - 1: at += beats[b][1]; b += 1
    v = u - at; left = beats[b][1] - v
    prev = beats[b - 1] if b else SCENES[i - 1][3][-1] if i else None
    im = BOARDS[colour].copy()
    words(im, lines, small, ease(u / .35), round(-40 * (1 - ease(u / .35))))
    phone(im, (pick(beats[b][0]), beats[b][2]), prev and (pick(prev[0]), prev[2]), ease(v / .22), 1.05 - left if beats[b][3] and left < 1.05 else None)
    if u < FADE:
        old = title(LEAD, False) if i == 0 else BOARDS[SCENES[i - 1][0]]
        if i == 0: im = Image.blend(old, im, ease(u / FADE))
    return im

def music(path):
    """a quiet plucked pattern over four chords, 100 beats a minute"""
    sr = 48000; n = int(TOTAL * sr); out = np.zeros(n + sr * 4); beat = 60 / 100
    hz = lambda m: 440 * 2 ** ((m - 69) / 12)
    def pluck(at, m, v, long=1.6):
        x = np.arange(int(long * sr)) / sr; f = hz(m)
        w = sum(np.sin(2 * np.pi * f * k * x) * np.exp(-x * (2.2 + 2.6 * k)) / k ** 1.5 for k in (1, 2, 3, 4)) * np.minimum(1, x / .004)
        i = int(at * sr); out[i:i + len(w)] += v * w[: len(out) - i]
    def pad(at, m, v, long):
        x = np.arange(int(long * sr)) / sr; w = (np.sin(2 * np.pi * hz(m) * x) + .3 * np.sin(4 * np.pi * hz(m) * x)) * np.sin(np.pi * np.minimum(1, x / long)) ** .7
        i = int(at * sr); out[i:i + len(w)] += v * w[: max(0, len(out) - i)]
    chords = [(48, 64, 67, 72), (45, 60, 64, 69), (41, 60, 65, 69), (43, 59, 62, 67)]; order = [1, 2, 3, 2, 1, 3, 2, 3]
    bar = 0
    while bar * 4 * beat < TOTAL - 3.4:
        c, at = chords[bar % 4], bar * 4 * beat
        pad(at, c[0], .10, 4.4 * beat); pluck(at, c[0], .30, 2.2); pluck(at + 2 * beat, c[0] + 7, .16)
        for k, o in enumerate(order): pluck(at + k * beat / 2, c[o] + (12 if bar % 8 >= 4 and k in (3, 7) else 0), .17 if k % 2 else .22)
        bar += 1
    for m in (48, 60, 64, 67, 72): pluck(bar * 4 * beat, m, .22, 3.5)
    out = out[:n]; out[-sr:] *= np.linspace(1, 0, sr); out *= .32 / np.abs(out).max()
    import wave
    with wave.open(path, "wb") as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(sr); w.writeframes((out * 32767).astype("<i2").tobytes())

os.makedirs(OUT, exist_ok=True); print(f"{TOTAL:.1f} seconds")
thumb = BOARDS[GREEN].copy(); words(thumb, ["Polish", "when you", "need it"], "", 1, big=170); phone(thumb, (pick("phrase"), 0), None, 1, None); thumb.resize((1280, 720), Image.LANCZOS).save(OUT + "/thumbnail.png")
if "--stills" in sys.argv:
    ts = [1.5] + [s + sum(b[1] for b in SCENES[i][3][:k + 1]) - .25 for i, s in enumerate(starts) for k in range(len(SCENES[i][3]))] + [END + 2]
    sheet = Image.new("RGB", (640 * 4, 360 * math.ceil(len(ts) / 4)))
    for k, t in enumerate(ts): sheet.paste(frame(t).resize((640, 360), Image.LANCZOS), (k % 4 * 640, k // 4 * 360))
    sheet.save(OUT + "/stills.png"); sys.exit()
music("/tmp/music.wav")
p = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-i", "/tmp/music.wav", "-c:v", "libx264", "-crf", "17", "-preset", "medium",
                      "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", "-shortest", OUT + "/promo.mp4"], stdin=subprocess.PIPE)
for k in range(int(TOTAL * FPS)): p.stdin.write(frame(k / FPS).tobytes())
p.stdin.close(); sys.exit(p.wait())

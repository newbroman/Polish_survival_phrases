#!/usr/bin/env python3
"""The Google Play pictures: store_pictures.py SHOTS, run from android/. SHOTS holds the film-NN-name.png screens of a [film]
run of android.yml. Writes store/graphics/: eight phone screens (1080 x 1920), the feature graphic (1024 x 500), the icon."""
import glob, os, sys
from PIL import Image, ImageDraw, ImageFont
SHOTS, OUT = sys.argv[1], "store/graphics"; os.makedirs(OUT, exist_ok=True)
GREEN, BLUE, RED, BROWN = (0, 102, 63), (10, 76, 156), (184, 20, 28), (107, 58, 30)
font = lambda s, w="extrabold": ImageFont.truetype(f"app/src/main/res/font/overpass_{w}.ttf", s)
def rounded(im, r):
    m = Image.new("L", (im.width * 3, im.height * 3), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), r * 3, 255); return m.resize(im.size, Image.LANCZOS)
def board(w, h, colour, inset=18, r=34, line=5):
    im = Image.new("RGB", (w * 2, h * 2), colour)
    ImageDraw.Draw(im).rounded_rectangle((inset * 2, inset * 2, w * 2 - inset * 2, h * 2 - inset * 2), r * 2, outline="white", width=line * 2); return im.resize((w, h), Image.LANCZOS)
def icon(n):
    s = n * 4; im = Image.new("RGB", (s, s), GREEN); d = ImageDraw.Draw(im)
    d.rounded_rectangle((s * .1, s * .1, s * .9, s * .9), s * .12, outline="white", width=int(s * .025)); d.text((s * .5, s * .46), "ą", font=font(int(s * .62)), fill="white", anchor="mm")
    return im.resize((n, n), Image.LANCZOS)
SCREENS = [("home", GREEN, "Find the phrase\nyou need"), ("phrase", BLUE, "See it, hear it,\nsay it"), ("show", BLUE, "Or just\nhold it up"), ("search", GREEN, "Search in your language\nor in Polish"),
           ("talk-open", GREEN, "Rehearse\nthe real thing"), ("forms", RED, "For a man,\nfor a woman"), ("right", BROWN, "Ten phrases\nat a time"), ("emergency", RED, "Help is\none tap away")]
for n, (name, colour, text) in enumerate(SCREENS, 1):
    s = Image.open(sorted(glob.glob(f"{SHOTS}/film-??-{name}.png"))[-1]).convert("RGB"); ImageDraw.Draw(s).rectangle((0, 0, s.width, 71), fill=s.getpixel((4, 90)))
    s = s.resize((690, round(s.height * 690 / s.width)), Image.LANCZOS)
    im = board(1080, 1920, colour); d = ImageDraw.Draw(im)
    d.multiline_text((540, 175), text, font=font(78), fill="white", anchor="mm", align="center", spacing=14)
    back = Image.new("RGB", (s.width + 20, s.height + 20), (19, 26, 22)); im.paste(back, (185, 308), rounded(back, 48)); im.paste(s, (195, 318), rounded(s, 40)); im.save(f"{OUT}/screen_{n}.png", optimize=True)
icon(512).save(f"{OUT}/icon_512.png")
im = board(1024, 500, GREEN); d = ImageDraw.Draw(im)
d.text((70, 185), "Polish", font=font(104), fill="white", anchor="lm"); d.text((70, 290), "when you need it", font=font(58), fill="white", anchor="lm")
s = Image.open(glob.glob(f"{SHOTS}/film-??-phrase.png")[0]).convert("RGB").crop((0, 72, 1080, 1500)); s = s.resize((340, round(s.height * 340 / s.width)), Image.LANCZOS)
back = Image.new("RGB", (s.width + 14, s.height + 14), (19, 26, 22)); x, y = 612, (500 - s.height) // 2; im.paste(back, (x - 7, y - 7), rounded(back, 24)); im.paste(s, (x, y), rounded(s, 18)); im.save(f"{OUT}/feature_graphic_1024x500.png")

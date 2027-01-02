#!/usr/bin/env python3
"""Turn the web app's Lucide icons (book/src/icons/*.svg) into Android drawables ic_<name>.xml.
Run from android/: python3 tools/icons.py"""
import glob, os, re
import xml.etree.ElementTree as ET
SRC, OUT = "../book/src/icons", "app/src/main/res/drawable"

def d(e):
    t = e.tag.split("}")[1]; g = lambda k, v="0": float(e.get(k, v))
    if t == "path": return e.get("d")
    if t == "circle":
        x, y, r = g("cx"), g("cy"), g("r")
        return f"M{x-r:g},{y:g}a{r:g},{r:g} 0 1,0 {2*r:g},0a{r:g},{r:g} 0 1,0 {-2*r:g},0z"
    if t == "line": return f"M{g('x1'):g},{g('y1'):g}L{g('x2'):g},{g('y2'):g}"
    if t in ("polyline", "polygon"):
        return "M" + "L".join(re.findall(r"[-\d.]+[ ,]+[-\d.]+", e.get("points"))) + ("z" if t == "polygon" else "")
    if t == "rect":
        x, y, w, h = g("x"), g("y"), g("width"), g("height"); r = float(e.get("rx", e.get("ry", 0)))
        if not r: return f"M{x:g},{y:g}h{w:g}v{h:g}h{-w:g}z"
        a = lambda dx, dy: f"a{r:g},{r:g} 0 0,1 {dx:g},{dy:g}"
        return f"M{x+r:g},{y:g}h{w-2*r:g}{a(r,r)}v{h-2*r:g}{a(-r,r)}h{-(w-2*r):g}{a(-r,-r)}v{-(h-2*r):g}{a(r,-r)}z"
    raise SystemExit(f"unknown shape {t}")

FLIP = {"arrow-left", "chevron-right"}
for f in sorted(glob.glob(f"{SRC}/*.svg")):
    name = os.path.basename(f)[:-4]
    shapes = [e for e in ET.parse(f).getroot().iter() if e.tag.split("}")[-1] not in ("svg", "g")]
    body = "".join(f'    <path android:pathData="{d(e)}" android:strokeColor="#FF000000" android:strokeWidth="2" '
                   f'android:strokeLineCap="round" android:strokeLineJoin="round" />\n' for e in shapes)
    with open(f"{OUT}/ic_{name.replace('-', '_')}.xml", "w") as o:
        o.write('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" '
                f'android:viewportWidth="24" android:viewportHeight="24"{" android:autoMirrored=" + chr(34) + "true" + chr(34) if name in FLIP else ""}>\n{body}</vector>\n')

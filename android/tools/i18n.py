#!/usr/bin/env python3
"""The app's menu translations: one table, generated resource files.

The English in app/src/main/res/values/strings.xml is the master (en-GB). Every other language lives in
one table, tools/i18n/strings.json:

    {"langs": [...], "strings": {"<key>": {"en": "...", "bg": "...", ..., "zh-Hans": "..."}, ...}}

Keys: a string is its name; an item of a string-array is "name[0]", "name[1]" ...; a plural form is
"name#one", "name#other" ... (every language fills the forms its grammar uses, always "other"; see PLURALS).

    python3 tools/i18n.py sync    # after changing English: adds new keys, drops removed ones, and empties the
                                  # translations of any key whose English changed (so they are done again)
    python3 tools/i18n.py status  # how many entries each language still lacks
    python3 tools/i18n.py build   # writes values-<lang>/strings.xml for every language that is complete;
                                  # fails (and writes nothing for it) if a language is partly done
    python3 tools/i18n.py build --pending-en
                                  # the same, but entries not yet translated are written in English (listed
                                  # by status); the table keeps them empty until they are translated

Rules for translators: keep %1$s / %1$d placeholders exactly; keep "Polish Phrase Master" as it is (the app name is
not translated); keep "Google Play", "Wi-Fi" and "MB"; keep sentences short (the buttons are small).
en-GB is the source spelling.
Run from android/
"""
import json, os, re, sys
import xml.etree.ElementTree as ET

RES = "app/src/main/res"
TABLE = "tools/i18n/strings.json"
LANGS = ["bg", "cy", "de", "es", "fr", "it", "ja", "nb", "nn", "pl", "pt-BR", "vi", "zh-Hans"]
DIRS = {"pt-BR": "values-pt-rBR", "zh-Hans": "values-b+zh+Hans"}
# CLDR plural forms each language uses (Android accepts extra ones; "other" is always needed)
PLURALS = {
    "en": ["one", "other"], "bg": ["one", "other"], "cy": ["zero", "one", "two", "few", "many", "other"],
    "de": ["one", "other"], "es": ["one", "many", "other"], "fr": ["one", "many", "other"], "it": ["one", "many", "other"],
    "ja": ["other"], "nb": ["one", "other"], "nn": ["one", "other"], "pl": ["one", "few", "many", "other"],
    "pt-BR": ["one", "many", "other"], "vi": ["other"], "zh-Hans": ["other"],
}
ALL6 = ["zero", "one", "two", "few", "many", "other"]
PH = re.compile(r"%\d+\$[sd]|%\d+\$\.\d+f")


def unescape(s):
    s = (s or "").strip()
    return re.sub(r"\\(['\"@?n])", lambda m: "\n" if m.group(1) == "n" else m.group(1), s)


def esc(s):
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
    if s[:1] in "@?":
        s = "\\" + s
    return s


def english():
    """ordered list of (key, kind, name, text) from the master strings.xml"""
    root = ET.parse(f"{RES}/values/strings.xml").getroot()
    out = []
    for e in root:
        if e.get("translatable") == "false":
            continue
        name = e.get("name")
        if e.tag == "string":
            out.append((name, "string", name, unescape(e.text)))
        elif e.tag == "string-array":
            for i, it in enumerate(e.findall("item")):
                out.append((f"{name}[{i}]", "array", name, unescape(it.text)))
        elif e.tag == "plurals":
            forms = {it.get("quantity"): unescape(it.text) for it in e.findall("item")}
            for q in ALL6:
                out.append((f"{name}#{q}", "plural", name, forms.get(q, "")))
    return out


def load():
    if os.path.exists(TABLE):
        return json.load(open(TABLE, encoding="utf-8"))
    return {"langs": LANGS, "strings": {}}


def save(t):
    os.makedirs(os.path.dirname(TABLE), exist_ok=True)
    with open(TABLE, "w", encoding="utf-8") as f:
        json.dump(t, f, ensure_ascii=False, indent=1)
        f.write("\n")


def needed(key, lang, en_text):
    """is this entry required for this language?"""
    if "#" in key:
        return key.split("#")[1] in PLURALS[lang]
    return True


def sync():
    t = load(); old = t["strings"]; new = {}; changed = []
    for key, kind, name, text in english():
        row = old.get(key, {})
        if row and row.get("en") != text:
            changed.append(key); row = {}
        new[key] = {"en": text, **{l: row.get(l, "") for l in LANGS}}
    gone = [k for k in old if k not in new]
    t["langs"] = LANGS; t["strings"] = new
    save(t)
    print(f"{len(new)} entries; {len(changed)} changed in English (translations emptied): {changed}; {len(gone)} removed: {gone}")


def missing(t, lang):
    return [k for k, row in t["strings"].items() if needed(k, lang, row["en"]) and not row.get(lang, "").strip()]


def placeholder_errors(t, lang):
    bad = []
    for k, row in t["strings"].items():
        tr = row.get(lang, "")
        if not tr.strip():
            continue
        en = row["en"] or t["strings"].get(k.split("#")[0] + "#other", {}).get("en", "")
        if sorted(PH.findall(en)) != sorted(PH.findall(tr)):
            bad.append(k)
    return bad


def status():
    t = load()
    for l in LANGS:
        m = missing(t, l); b = placeholder_errors(t, l)
        print(f"{l:8} missing {len(m):4}   placeholder errors {len(b)}{'  ' + str(b[:5]) if b else ''}")


def build():
    t = load(); en = english(); ok = True
    pending_en = "--pending-en" in sys.argv
    for l in LANGS:
        m = missing(t, l); b = placeholder_errors(t, l)
        if m and pending_en:
            print(f"{l}: {len(m)} entries pending, written in English")
            for k in m:
                row = t["strings"][k]
                row["_pending_" + l] = row.get("en") or t["strings"].get(k.split("#")[0] + "#other", {}).get("en", "")
            m = []
        if m and len(m) < len([k for k in t["strings"] if needed(k, l, "")]):
            print(f"{l}: {len(m)} entries missing, e.g. {m[:5]}: not written"); ok = False; continue
        if m:
            print(f"{l}: not translated yet: skipped"); continue
        if b:
            print(f"{l}: placeholders differ in {b}: not written"); ok = False; continue
        lines = ['<?xml version="1.0" encoding="utf-8"?>', f"<!-- Generated by tools/i18n.py from {TABLE}: edit the table, not this file. -->", "<resources>"]
        done = set()
        for key, kind, name, _ in en:
            row = t["strings"][key]
            if kind == "string":
                lines.append(f'    <string name="{name}">{esc(row.get(l) or row.get("_pending_" + l, ""))}</string>')
            elif name not in done:
                done.add(name)
                if kind == "array":
                    items = [esc(t["strings"][k].get(l) or t["strings"][k].get("_pending_" + l, "")) for k, kd, n, _ in en if n == name and kd == "array"]
                    lines.append(f'    <string-array name="{name}">' + "".join(f"<item>{x}</item>" for x in items) + "</string-array>")
                else:
                    lines.append(f'    <plurals name="{name}">')
                    for q in ALL6:
                        v = t["strings"][f"{name}#{q}"].get(l, "") or t["strings"][f"{name}#{q}"].get("_pending_" + l, "")
                        if v.strip():
                            lines.append(f'        <item quantity="{q}">{esc(v)}</item>')
                    lines.append("    </plurals>")
        lines.append("</resources>")
        d = f"{RES}/{DIRS.get(l, 'values-' + l)}"
        os.makedirs(d, exist_ok=True)
        open(f"{d}/strings.xml", "w", encoding="utf-8").write("\n".join(lines) + "\n")
        print(f"{l}: written to {d}/strings.xml")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    {"sync": sync, "status": status, "build": build}.get(sys.argv[1] if len(sys.argv) > 1 else "", lambda: print(__doc__))()

#!/usr/bin/env python3
"""The phrase book's explanations (meanings, notes, section names, dialogues) in the menu languages. Run from android/.

Master: the English in app/src/main/assets/book.json. Each language has one table, tools/i18n/book/<lang>.tsv:
    key <tab> check of the English <tab> text
Keys: e/<phrase>, n/<phrase> (note), s/<situation>/<n> (section), t/<dialogue>, w/<dialogue>, l/<dialogue>/<n>, a/<letter>.
No table for Polish: a Polish reader knows the phrases, so the English meaning is what helps.

    booktext.py split DIR            work for translators: DIR/in-1.tsv ... (key, Polish for context, English)
    booktext.py merge LANG FILE...   takes translations (key <tab> text) into the table; lists what is wrong
    booktext.py status [LANG]        what is missing, out of date or suspicious
    booktext.py build                writes assets/book-<lang>.json; fails if a language is not complete and current
"""
import hashlib, json, os, re, sys
LANGS = ["bg", "cy", "de", "es", "fr", "it", "ja", "nb", "nn", "pt-BR", "vi", "zh-Hans"]
ASSETS, TABLES = "app/src/main/assets", "tools/i18n/book"
POLISH = set("ąćęłńóśźżĄĆĘŁŃÓŚŹŻ")

def master():
    b = json.load(open(f"{ASSETS}/book.json", encoding="utf-8")); out = {}
    for i, p in b["phrases"].items():
        out["e/" + i] = (p["p"], p["e"])
        if p.get("n"): out["n/" + i] = (p["p"], p["n"])
    for s in b["situations"]:
        for k, x in enumerate(s["s"]): out[f"s/{s['id']}/{k}"] = ("section of " + s["t"], x[0])
    for l, sound, word in b["letters"]: out["a/" + l] = (f"the Polish letter {l} sounds like (in {word})", sound)
    for d in b["dialogues"]:
        out["t/" + d["id"]] = ("title", d["t"]); out["w/" + d["id"]] = ("setting", d["w"])
        for k, (mine, pl, en) in enumerate(d["l"]): out[f"l/{d['id']}/{k}"] = (pl if isinstance(pl, str) else " | ".join(pl), en)
    return out
mark = lambda s: hashlib.sha1(s.encode()).hexdigest()[:6]
def table(lang):
    f = f"{TABLES}/{lang}.tsv"
    return {k: (c, t) for k, c, t in (l.rstrip("\n").split("\t") for l in open(f, encoding="utf-8"))} if os.path.exists(f) else {}

def quoted(note, polish):
    """the Polish words a note quotes: they must survive translation"""
    return [q for q in re.findall(r"(?<![\w])'([^']{2,40}?)'(?![\w])", note) if POLISH & set(q) or q.lower().strip(".?!") in polish.lower()]
def faults(lang, m, t):
    missing = [k for k in m if k not in t]; old = [k for k in t if k in m and t[k][0] != mark(m[k][1])]; odd = []
    for k, (pl, en) in m.items():
        if k not in t: continue
        x = t[k][1]
        if not x.strip(): odd.append((k, "empty", en)); continue
        if k[0] == "n":
            lost = [q for q in quoted(en, pl) if q.lower() not in x.lower()]
            if lost: odd.append((k, "lost Polish " + ", ".join(lost), x))
        if sorted(re.findall(r"\d+", en)) != sorted(re.findall(r"\d+", x)) and k[0] != "a": odd.append((k, "figures differ: " + en, x))
        if k[0] in "nl" and x == en and len(en) > 12: odd.append((k, "still English", x))
        if len(x) > 3.2 * len(en) + 30: odd.append((k, "very long: " + en, x))
    return missing, old, odd

def split(out, per=480):
    os.makedirs(out, exist_ok=True); m = list(master().items()); rows = []
    for n in range(0, len(m), per):
        f = f"{out}/in-{n // per + 1:02}.tsv"; open(f, "w", encoding="utf-8").write("".join(f"{k}\t{pl}\t{en}\n" for k, (pl, en) in m[n:n + per])); rows.append(f)
    print(len(m), "entries in", len(rows), "files")
def merge(lang, files):
    m, t = master(), table(lang)
    for f in files:
        for n, l in enumerate(open(f, encoding="utf-8"), 1):
            if not l.strip(): continue
            p = l.rstrip("\n").split("\t")
            if len(p) != 2 or p[0] not in m: print(f"{f}:{n}: not 'key<tab>text' or unknown key: {l[:80]!r}"); continue
            t[p[0]] = (mark(m[p[0]][1]), p[1].strip())
    os.makedirs(TABLES, exist_ok=True)
    open(f"{TABLES}/{lang}.tsv", "w", encoding="utf-8").write("".join(f"{k}\t{t[k][0]}\t{t[k][1]}\n" for k in m if k in t))
    status([lang])
def status(langs):
    m = master()
    for lang in langs or LANGS:
        missing, old, odd = faults(lang, m, table(lang))
        print(f"{lang}: {len(missing)} missing {missing[:6]}, {len(old)} out of date, {len(odd)} suspicious")
        if len(langs) == 1:
            for o in odd: print("   ", *o, sep=" | ")
def build():
    m, bad = master(), False
    for lang in LANGS:
        t = table(lang); missing, old, _ = faults(lang, m, t)
        if missing or old: print(f"{lang}: {len(missing)} missing, {len(old)} out of date: not written"); bad = True; continue
        tree = {}
        for k in m: tree.setdefault(k[0], {})[k[2:]] = t[k][1]
        json.dump(tree, open(f"{ASSETS}/book-{lang}.json", "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    sys.exit(bad)
if __name__ == "__main__":
    a = sys.argv[1:] or [""]
    {"split": lambda: split(a[1]), "merge": lambda: merge(a[1], a[2:]), "status": lambda: status(a[1:]), "build": build}.get(a[0], lambda: print(__doc__))()

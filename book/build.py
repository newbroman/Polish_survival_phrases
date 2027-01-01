#!/usr/bin/env python3
"""Build the phrase book web app: one self-contained book/index.html.

    python3 book/build.py

It reads the level files and dialogues in the repo root (still the only source
of the phrases), sorts them by situation, and puts the data, styles, icons,
fonts and script into a single HTML file. It fails if any phrase category is
left out of every situation.
"""
import base64
import json
import os
import re
import sys
import unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SRC = os.path.join(HERE, "src")
# Where the old alphabet list spells a sound differently from "Say it like"
def note_for_page(note):
    """Drop a note's own sound spelling: the page shows "Say it like" for every phrase."""
    short = re.sub(r"\s*\b(?:Pronounced(?: roughly)?|Roughly) '[^']*'\.", "", note).strip()
    return short


LETTER_SOUNDS = {"Ą": "on", "Y": "ih", "CH": "h", "DŹ": "j"}
VERSION = "51.0-preview.3"

ALL = "*"  # every category of a level, in file order, each as its own section

# id, title, sign colour, icon, group, sections: (name, [(level, category), ...]) or (ALL, level)
SITUATIONS = [
    ("emergency", "Emergency", "red", "siren", "top", [
        ("Call for help", [("2", "Emergencies")]),
        ("Police and lost things", [("2", "Problems & Police")]),
        ("Say what is wrong", [("9", "Medical Situations"), ("2", "Medical & Health"), ("21", "Health Scares")]),
        ("Accidents and danger", [("8", "Accidents"), ("21", "Safety Context")]),
    ]),
    ("basics", "Basics", "blue", "hand", "travel", [
        ("Hello, please, thank you", [("2", "Greetings"), ("2", "Core Communication")]),
        ("When you don't understand", [("2", "Language Barriers"), ("22", "Language Repair"), ("22", "Language Barriers")]),
        ("Everyday needs", [("2", "Basic Needs"), ("2", "General Help")]),
        ("Ask for help", [("22", "Direct Appeals"), ("22", "Guidance & Direction"), ("22", "Physical Help")]),
        ("Question words", [("2", "Question Words")]),
        ("Ask about words", [("22", "Vocabulary & Translation"), ("22", "Detailed Explanations"), ("22", "Translation Services")]),
        ("Check you understood", [("22", "Confirmation"), ("22", "Clarification"), ("22", "Checking Others")]),
        ("Play for time", [("22", "Time & Delay Requests"), ("22", "Polite Interruptions"), ("22", "Advice & Feedback"), ("22", "Confusion & Uncertainty")]),
    ]),
    ("food", "Eating out", "blue", "utensils", "travel", [
        ("Get a table and order", [("5", "Arrival"), ("5", "Ordering Basics")]),
        ("Say how you want it", [("5", "Dietary Requirements"), ("5", "Tastes & Adjustments"), ("5", "Issues & Requests")]),
        ("Drinks", [("5", "Drinks")]),
        ("Polish dishes", [("5", "Polish Dishes")]),
        ("At the table", [("5", "Dining Culture"), ("5", "Tableware")]),
        ("Meals and food", [("5", "Meals"), ("5", "Food Items"), ("1.1", "Food")]),
    ]),
    ("transport", "Getting around", "green", "tram-front", "travel", [
        ("Ask the way", [("3", "Navigation"), ("3", "Directions")]),
        ("Tickets and trains", [("3", "Tickets & Riding"), ("21", "Transport Issues")]),
        ("Taxi", [("3", "Taxi & Ride Apps")]),
        ("Stations and stops", [("3", "Transit Hubs"), ("1.1", "Places")]),
        ("Airport", [("3", "Airport & Travel")]),
    ]),
    ("hotel", "Hotel", "blue", "bed-double", "travel", [
        ("Check in", [("6", "Check-in")]),
        ("Something is wrong", [("6", "Issues & Complaints")]),
        ("Ask for things", [("6", "Amenities & Requests"), ("6", "Room Preferences")]),
        ("Hotel services", [("6", "Hotel Services")]),
        ("Check out", [("6", "Check-out & Leaving")]),
    ]),
    ("shopping", "Shopping", "blue", "shopping-bag", "travel", [
        ("Pay", [("7", "Prices & Payment"), ("5.1", "Prices")]),
        ("Find and try on", [("7", "Shopping")]),
        ("Take it back", [("21", "Complaints & Returns"), ("21", "Product Quality"), ("21", "Banking & Billing")]),
        ("Colours and sizes", [("7", "Colors & Descriptions")]),
        ("Money", [("7", "Money & Numbers")]),
    ]),
    ("health", "Doctor and pharmacy", "blue", "stethoscope", "travel", [
        ("Say what hurts", [("9", "Symptoms & Pain")]),
        ("At the doctor or pharmacy", [("9", "Doctor & Pharmacy")]),
        ("Parts of the body", [("9", "Body Parts")]),
    ]),
    ("driving", "Driving", "green", "car", "travel", [
        ("Rent a car", [("8", "Car Rental")]),
        ("Parking", [("8", "Parking")]),
        ("Breakdown", [("8", "Car Problems")]),
        ("Fuel", [("8", "Gas Station")]),
        ("Directions", [("8", "Navigation")]),
        ("Roads and rules", [("8", "Roads & Tolls"), ("8", "Road Rules"), ("8", "Driving Terms")]),
    ]),
    ("signs", "Reading signs", "green", "signpost", "travel", [
        ("Doors, shops and toilets", [("2", "Reading Signs"), ("17", "Shopping & Services"), ("17", "Shops & Services"), ("17", "Facilities & Buildings"), ("17", "General Notices")]),
        ("Warnings", [("17", "Warnings & Safety")]),
        ("Stations and airports", [("17", "Transport Hubs"), ("17", "Airports")]),
        ("Roads and parking", [("17", "Roads & Parking")]),
    ]),
    ("time", "Numbers and time", "green", "clock", "travel", [
        ("Tell the time", [("4", "Telling Time"), ("29", "Exact Times"), ("5.1", "Time")]),
        ("Numbers", [("4", "Numbers 0-10"), ("4", "Teens & Tens"), ("4", "Hundreds & Large Numbers"), ("5.1", "Counting"), ("1.1", "Numbers")]),
        ("Make a plan", [("29", "Scheduling"), ("29", "Punctuality & Delays")]),
        ("Days and dates", [("4", "Dates"), ("4", "Days & Weeks"), ("5.1", "Dates"), ("29", "Exact Dates"), ("1.1", "Days")]),
        ("Times of day", [("4", "Times of Day"), ("29", "Periods of Day")]),
        ("How often and how long", [("4", "Frequencies"), ("29", "Frequency & Habit"), ("29", "Durations"), ("4", "Sequence"), ("4", "Amounts")]),
        ("Months, seasons and years", [("4", "Seasons"), ("4", "Months & Years"), ("29", "Seasons & Months"), ("29", "Years & Decades"), ("29", "History")]),
        ("Order and position", [("4", "Positions"), ("5.1", "Positions")]),
        ("More time words", [("4", "Measuring Time"), ("29", "Time Phrasing"), ("29", "Pacing"), ("29", "Idioms")]),
    ]),
    ("phone", "Phone and wifi", "blue", "smartphone", "travel", [
        ("Get connected", [("10", "WiFi & Network"), ("10", "SIM & Phone Service")]),
        ("Calls and messages", [("10", "Calls & Texts"), ("10", "Communication")]),
        ("It isn't working", [("10", "Tech Issues"), ("21", "Tech Returns")]),
        ("Devices", [("10", "Hardware & Accessories")]),
        ("Apps and accounts", [("10", "Software & Apps"), ("10", "Accounts & Security"), ("10", "Settings & Controls")]),
    ]),
    ("people", "Meeting people", "brown", "users", "travel", [
        ("Say hello", [("11", "Greetings"), ("1.1", "Common Phrases")]),
        ("Where you are from", [("11", "Nationality")]),
        ("Small talk", [("11", "Small Talk"), ("16", "Small Talk"), ("16", "Friends & Social")]),
        ("Invite someone", [("11", "Invitations")]),
        ("Say something nice", [("20", "Compliments")]),
    ]),
    ("outdoors", "Outdoors and weather", "brown", "mountain", "travel", [
        ("Weather", [("10.1", "Weather")]),
        ("Hiking", [("10.1", "Hiking & Mountains")]),
        ("Cycling", [("10.1", "Cycling & Scooters")]),
        ("Water and beach", [("10.1", "Water & Beach")]),
        ("Walks and parks", [("10.1", "Walking & Parks")]),
        ("Winter sports", [("10.1", "Winter Sports")]),
    ]),
    ("problems", "Complaints and problems", "brown", "triangle-alert", "travel", [
        ("Start here", [("21", "General Problems"), ("21", "Errors & Mistakes")]),
        ("Poor service", [("21", "Service Issues"), ("21", "Service Complaints"), ("21", "Emotions & Reactions")]),
        ("Put it right", [("21", "Resolutions"), ("21", "Apologies & Closures")]),
        ("Where you are staying", [("21", "Housing Problems"), ("21", "Noise & Nuisance")]),
        ("Lost things and parcels", [("21", "Misplaced Items"), ("21", "Delivery Problems")]),
    ]),
    ("home", "Home", "white", "house", "living", [(ALL, "12"), (ALL, "12.1")]),
    ("work", "Work", "white", "briefcase", "living", [(ALL, "15")]),
    ("official", "Offices and papers", "white", "landmark", "living", [(ALL, "23")]),
    ("family", "Family", "white", "baby", "living", [(ALL, "16")]),
    ("school", "School and university", "white", "graduation-cap", "living", [(ALL, "31")]),
    ("culture", "Museums, theatre, cinema", "white", "ticket", "more", [(ALL, "13")]),
    ("music", "Music", "white", "music", "more", [(ALL, "14")]),
    ("describe", "Describing people", "white", "user-round", "more", [(ALL, "20")]),
    ("opinions", "Opinions and feelings", "white", "message-circle", "more", [(ALL, "25")]),
    ("idioms", "Idioms and fillers", "white", "quote", "more", [(ALL, "27")]),
    ("dating", "Dating and love", "white", "heart", "more", [(ALL, "32")]),
    ("debate", "Persuading and bargaining", "white", "scale", "more", [(ALL, "33")]),
    ("sounds", "Polish sounds", "white", "ear", "more", [(ALL, "1"), (ALL, "1.1")]),
]

ICONS = ("siren hand utensils tram-front bed-double shopping-bag stethoscope car signpost clock smartphone "
         "users mountain triangle-alert house briefcase landmark baby graduation-cap ticket music user-round "
         "message-circle quote heart scale ear search settings volume-2 mic maximize bookmark arrow-left x "
         "phone chevron-right play pause skip-forward book-open dumbbell messages-square eye rotate-ccw").split()


def key(text):
    t = unicodedata.normalize("NFC", text).lower()
    return re.sub(r"\s+", " ", re.sub(r"[^\w\s/]", " ", re.sub(r"\s*/\s*", "/", t))).strip()


def load_levels():
    index = json.load(open(os.path.join(ROOT, "levels.json"), encoding="utf-8"))["levels"]
    return {l["id"]: json.load(open(os.path.join(ROOT, l["file"]), encoding="utf-8"))["phrases"] for l in index}


def build_data():
    levels = load_levels()
    phrases, by_key, used = {}, {}, set()

    def ref(p):
        k = key(p["pl"])
        if k in by_key:
            kept = phrases[by_key[k]]
            if not kept.get("n") and p.get("note"):
                kept["n"] = note_for_page(p["note"])
            # keep the other English wording searchable
            if p["en"].lower() != kept["e"].lower():
                kept.setdefault("a", [])
                if p["en"] not in kept["a"]:
                    kept["a"].append(p["en"])
            return by_key[k]
        out = {"p": re.sub(r"\s*/\s*", " / ", p["pl"]), "e": p["en"]}
        if p.get("note"):
            out["n"] = note_for_page(p["note"])
        if p.get("variants"):
            out["v"] = [p["variants"]["m"], p["variants"]["f"]]
            out["g"] = p.get("genderOf", "speaker")
        phrases[p["id"]] = out
        by_key[k] = p["id"]
        return p["id"]

    situations = []
    for sid, title, colour, icon, group, sections in SITUATIONS:
        out = []
        for name, source in sections:
            if name == ALL:
                cats = []
                for p in levels[source]:
                    if p["category"] not in cats:
                        cats.append(p["category"])
                groups = [(c, [(source, c)]) for c in cats]
            else:
                groups = [(name, source)]
            for gname, pairs in groups:
                ids = []
                for lvl, cat in pairs:
                    found = [p for p in levels[lvl] if p.get("category") == cat]
                    if not found:
                        raise SystemExit(f"{sid}: level {lvl} has no category {cat!r}")
                    used.add((lvl, cat))
                    for p in found:
                        r = ref(p)
                        if r not in ids:
                            ids.append(r)
                out.append([gname, ids])
        situations.append({"id": sid, "t": title, "c": colour, "i": icon, "g": group, "s": out})

    missing = {(l, p.get("category")) for l, ps in levels.items() if l != "0" for p in ps} - used
    if missing:
        raise SystemExit(f"Categories in no situation: {sorted(missing)}")

    letters = [[p["pl"], LETTER_SOUNDS.get(p["pl"], p["en"]).rstrip("!"), p.get("word", "")] for p in levels["0"]]
    where = {"2": "emergency", "3": "transport", "4": "time", "5": "food", "5.1": "shopping", "6": "hotel",
             "7": "shopping", "8": "driving", "9": "health", "10": "phone", "10.1": "outdoors", "11": "people",
             "12": "home", "12.1": "home", "13": "culture", "14": "music", "15": "work", "16": "family",
             "17": "signs", "20": "describe", "21": "problems", "22": "basics", "23": "official",
             "25": "opinions", "27": "idioms", "29": "time", "31": "school", "32": "dating", "33": "debate"}
    dialogues = []
    for d in json.load(open(os.path.join(ROOT, "dialogues.json"), encoding="utf-8"))["dialogues"]:
        lines = [[1 if x["who"] == "you" else 0,
                  [x["variants"]["m"], x["variants"]["f"]] if "variants" in x else x["pl"], x["en"]] for x in d["lines"]]
        dialogues.append({"id": d["id"], "t": d["title"], "w": re.sub(r"^\W+", "", d["setting"]), "s": where[str(d["level"])], "l": lines})
    return {"version": VERSION, "phrases": phrases, "situations": situations, "letters": letters, "dialogues": dialogues}


def read(name):
    return open(os.path.join(SRC, name), encoding="utf-8").read()


def icon_sprite():
    out = []
    for n in ICONS:
        svg = read(f"icons/{n}.svg")
        inner = re.search(r"<svg[^>]*>(.*)</svg>", svg, re.S).group(1)
        out.append(f'<symbol id="i-{n}" viewBox="0 0 24 24">{re.sub(chr(10) + " *", "", inner)}</symbol>')
    return "".join(out)


LIMIT = 30000  # bytes: a reviewer that cuts long files off at about 44,000 characters still gets all of each


def review(data, out):
    """Write the app as small readable text files, for reviewers that can't take the whole page."""
    os.makedirs(out, exist_ok=True)
    first = ["emergency", "health", "food", "transport", "basics"]
    order = sorted(data["situations"], key=lambda s: first.index(s["id"]) if s["id"] in first else 99)
    seen, blocks = set(), []
    for s in order:
        for name, ids in s["s"]:
            lines = []
            for i in ids:
                if i in seen:
                    continue
                seen.add(i)
                p = data["phrases"][i]
                pl = f'{p["v"][0]} [m] / {p["v"][1]} [f, by {p["g"]}]' if "v" in p else p["p"]
                lines.append(f'{i} | {pl} | {p["e"]}' + (f' | {p["n"]}' if "n" in p else ""))
            if lines:
                blocks.append(f'## {s["t"]}: {name}\n' + "\n".join(lines) + "\n\n")
    talks = [f'## {d["id"]}: {d["t"]} ({d["w"]})\n' + "\n".join(
        ("You: " if me else "Them: ") + (" [m] / ".join(pl) + " [f]" if isinstance(pl, list) else pl) + f" | {en}" for me, pl, en in d["l"]) + "\n\n"
        for d in data["dialogues"]]
    js = [x + "\n" for x in re.split(r"\n(?=// -{10} )", read("app.js"))]
    files = [("phrases", "Polish Phrase Master: phrases. Each line is: id | Polish | English | note.\n\n", blocks, "txt"),
             ("dialogues", "Polish Phrase Master: dialogues. You is the learner. Each line is: Polish | English.\n\n", talks, "txt"),
             ("page", "", ["<!-- The page shell. Data, script and font are in other files. -->\n", read("index.html"), "\n/* ===== app.css ===== */\n", read("app.css")], "txt"),
             ("script", "", js, "txt")]
    n = 0
    for name, top, parts, ext in files:
        pages = [top]
        for part in parts:
            if len((pages[-1] + part).encode()) > LIMIT and pages[-1] != top:
                pages.append(top)
            pages[-1] += part
        for k, text in enumerate(pages):
            n += 1
            tail = f"-{k + 1}-of-{len(pages)}" if len(pages) > 1 else ""
            with open(os.path.join(out, f"{n:02d}-{name}{tail}.{ext}"), "w", encoding="utf-8") as f:
                f.write(text.rstrip() + f"\n\nEND OF FILE {n}\n")
            print(f"{n:02d}-{name}{tail}: {len(text.encode())} bytes")


def main():
    data = build_data()
    fonts = read("fonts.css")
    for s in ("latin", "latin-ext"):
        b = open(os.path.join(SRC, f"fonts/overpass-{s}.woff2"), "rb").read()
        fonts = fonts.replace(f"url({s})", "url(data:font/woff2;base64," + base64.b64encode(b).decode() + ")")
    blob = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")
    html = read("index.html")
    for mark, text in (("/*CSS*/", read("app.css")), ("/*FONTS*/", fonts), ("<!--ICONS-->", icon_sprite()), ("/*DATA*/", blob), ("/*JS*/", read("app.js"))):
        assert html.count(mark) == 1, mark
        html = html.replace(mark, text)
    with open(os.path.join(HERE, "index.html"), "w", encoding="utf-8") as f:
        f.write(html)
    # the Android app carries the same data; its English titles, icons and colours come from here too
    if os.path.isdir(os.path.join(ROOT, "android")):
        out = os.path.join(ROOT, "android/app/src/main/assets/book.json")
        with open(out, "w", encoding="utf-8") as f:
            f.write(json.dumps({k: v for k, v in data.items() if k != "version"}, ensure_ascii=False, separators=(",", ":")) + "\n")
    if len(sys.argv) == 3 and sys.argv[1] == "--review":
        review(data, sys.argv[2])
    print(f"{len(data['phrases'])} different entries, {len(data['situations'])} situations, "
          f"{len(data['dialogues'])} dialogues, {len(html.encode()) // 1024} KB")


if __name__ == "__main__":
    main()

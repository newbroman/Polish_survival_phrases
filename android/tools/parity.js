// Writes app/src/test/resources/parity.json: what the web app's own code answers, for ParityTest to compare.
// Run from android/ after changing book/src/app.js or the phrases: python3 ../book/build.py && node tools/parity.js
const fs = require("fs"), vm = require("vm");
const js = fs.readFileSync("../book/src/app.js", "utf8"), data = fs.readFileSync("app/src/main/assets/book.json", "utf8");
const cut = (a, b) => js.slice(js.indexOf(a), js.indexOf(b));
const code = cut('"use strict"', "// ---------- sound") + cut("const NUMBERISH", "function resultHtml") + `
indexAll();
const plain = x => x.replace(/<[^>]+>/g, "");
const all = Object.entries(DB.phrases);
const says = {}, norms = {}, marks = [], finds = [];
for (const [id, p] of all) { const t = p.v || [p.p]; says[id] = t.map(x => plain(respell(x))); norms[id] = [norm(p.p), norm(p.e)]; }
for (const d of DB.dialogues) d.l.forEach((l, i) => { says[d.id + "#" + i] = (Array.isArray(l[1]) ? l[1] : [l[1]]).map(x => plain(respell(x))); });
for (const q of QUERIES) { const r = find(q); finds.push([q, !!r.close, r.length, r.slice(0, 12)]); }
for (const [t, h] of MARKS) { const m = bestMark(t, h); marks.push([t, h, m.target, m.heard, m.ok]); }
JSON.stringify({ says, norms, finds, marks });`;
const QUERIES = ["tuesday", "june", "nut allergy", "peanuts", "dairy free", "heart attack", "stroke", "choking", "112", "blik", "one way ticket", "return ticket", "excuse me", "do you speak english", "takeaway",
  "coach", "zucchini", "timetable", "toilet", "where is the toilet", "swimming", "food allergy", "beer", "help", "tuesdya", "milk", "parking", "hotel reception", "sneakers", "wifi", "wi-fi password", "cold", "no entry",
  "junction", "attorney", "backpack", "can opener", "dziekuje", "dziękuję", "prosze", "gdzie jest", "apteka", "bilet do krakowa", "i am lost", "how much", "the", "what is this", "xylophone", "restarant", "ambulence",
  "my phone was stolen", "I would like a coffee please", "pan", "a", "ł", "Mężczyzna", "two beers", "platform", "checkout", "bill"];
const MARKS = [[["Dzień dobry"], ["dzień dobry"]], [["Dzień dobry"], ["dobry wieczór", "dzien dobre"]], [["Mama", "Matka"], ["matka"]], [["O ósmej"], ["8:00"]], [["Za piętnaście czwarta"], ["15:45"]],
  [["Proszę zadzwonić pod numer 112"], ["proszę zadzwonić pod numer sto dwanaście"]], [["Hasło do Wi-Fi"], ["hasło do wifi"]], [["Chciałbym kawę", "Chciałabym kawę"], ["chciałabym kawę"]],
  [["Poproszę dwa bilety"], ["poproszę bilety"]], [["Nie, o ósmej"], ["8:00"]], [["Gdzie jest toaleta?"], ["co to", "gdzie są toalety"]], [["Tak"], ["tam"]]];
const at = id => ({ textContent: data });
const ctx = { document: { getElementById: at, querySelector: () => null }, localStorage: { getItem: () => null }, QUERIES, MARKS, JSON, Math, console };
fs.writeFileSync("app/src/test/resources/parity.json", vm.runInNewContext(code, ctx) + "\n");

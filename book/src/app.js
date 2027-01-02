"use strict";
/* Polish phrase book. No framework, no tracking, no server of its own.
   Order of this file: data and storage, text helpers, search, sound, speech
   check, translation, screens, actions, start. */

// ---------- data and storage ----------
const DB = JSON.parse(document.getElementById("data").textContent);
const SIT = Object.fromEntries(DB.situations.map(s => [s.id, s]));
const TALK = Object.fromEntries(DB.dialogues.map(d => [d.id, d]));
const HOME_OF = {}; // phrase id -> first situation that holds it
DB.situations.forEach(s => s.s.forEach(([, ids]) => ids.forEach(id => { HOME_OF[id] ??= s.id; })));

const STORE = "polish-phrase-book";
const KEY = STORE + "-openai-key";
const fresh = () => ({ me: "", theme: "", saved: [], recent: [], own: {}, prog: {} });
let st = fresh();
let canStore = true;
try { st = Object.assign(fresh(), JSON.parse(localStorage.getItem(STORE) || "{}")); } catch { canStore = false; }
function keep() { try { localStorage.setItem(STORE, JSON.stringify(st)); } catch { canStore = false; } }
let memoryKey = "";
function aiKey() { try { return localStorage.getItem(KEY) || memoryKey; } catch { return memoryKey; } }
function setAiKey(k) {
  memoryKey = k;
  try { k ? localStorage.setItem(KEY, k) : localStorage.removeItem(KEY); } catch { /* kept until the page closes */ }
}
const phrase = id => DB.phrases[id] || st.own[id];

// ---------- text helpers ----------
const $ = s => document.querySelector(s);
const view = $("#view");
const esc = s => String(s).replace(/[&<>"']/g, c => "&#" + c.charCodeAt(0) + ";");
const ico = n => `<svg class="i" aria-hidden="true"><use href="#i-${n}"/></svg>`;
const norm = s => s.toLowerCase().replace(/wi[- ]?fi/g, "wifi").replace(/ł/g, "l").normalize("NFD")
  .replace(/[\u0300-\u036f'’]/g, "").replace(/[^a-z0-9]+/g, " ").trim();
const words = s => norm(s).split(" ").filter(Boolean);
const speakable = s => s.replace(/\s*\([^)]*\)/g, "").replace(/\s*\/\s*/g, ", ").replace(/\.{3}|…/g, "");

/* The forms of a phrase to show. Past tenses change with the speaker,
   polite questions change with the person you are talking to. */
function forms(p) {
  if (!p.v) return [[p.p, ""]];
  const both = { listener: ["To a man", "To a woman"], group: ["Men, or a mixed group", "Women only"], word: ["For a man", "For a woman"], speaker: ["If you are a man", "If you are a woman"] }[p.g];
  if (p.g === "speaker" && st.me) return [[p.v[st.me === "m" ? 0 : 1], ""]];
  return [[p.v[0], both[0]], [p.v[1], both[1]]];
}
const mine = v => Array.isArray(v) ? v[st.me === "f" ? 1 : 0] : v;
// What counts as saying it: any form, and either of two alternatives such as "Mama / Matka".
const targets = p => forms(p).flatMap(f => p.v ? [f[0]] : f[0].split(" / "));
const spoken = p => forms(p).map(f => speakable(f[0])).join(". ");

/* "Say it like": an English-style spelling worked out from Polish spelling
   rules, with the stressed part in bold. It is a guide, not phonetics. */
const SOUND = [["szcz", "sh+ch"], ["dzi", "j~"], ["dź", "j"], ["dż", "j"], ["dz", "dz"], ["ch", "h"], ["cz", "ch"], ["sz", "sh"], ["rz", "rz"],
  ["ci", "ch~"], ["si", "sh~"], ["zi", "zh~"], ["ni", "n~"], ["ć", "ch"], ["ś", "sh"], ["ź", "zh"], ["ż", "zh"], ["ń", "ny"],
  ["c", "ts"], ["j", "y"], ["w", "v"], ["ł", "w"], ["h", "h"], ["x", "ks"], ["v", "v"], ["q", "k"]];
const VOWEL = { a: "ah", e: "eh", i: "ee", o: "oh", "ó": "oo", u: "oo", y: "ih", "ą": "on", "ę": "en" };
const DULL = { b: "p", d: "t", g: "k", v: "f", z: "s", zh: "sh", j: "ch", dz: "ts" };
const VOICELESS = new Set(["p", "t", "k", "f", "s", "sh", "ch", "ts", "h", "ks"]);
const ODD = { wifi: "WEE-fee", "wi-fi": "WEE-fee", taxi: "TAHK-see", tak: "tahk", sim: "seem", "jabłko": "YAHP-koh", rock: "rohk", jazz: "jehs", reggae: "REH-geh",
  playlista: "play-LEES-tah", popcorn: "POHP-korn", weekend: "WEE-kent", router: "ROO-tehr", powerbank: "POW-ehr-bahnk", "e-mail": "EE-mayl", email: "EE-mayl",
  snowboard: "SNOH-bort", lunch: "lahnch", roaming: "ROH-meeng", hotspot: "HOHT-spoht", podcast: "POHT-kahst", diesel: "DEE-zehl", disco: "DEES-koh", single: "SEEN-gehl", singlem: "SEEN-glehm", "singielką": "seen-GYEHL-kon" };
// Initials said letter by letter; others, such as PESEL and ZUS, are said as words.
const INITIALS = /^(USB|QR|[BCDFGHJKLŁMNPRSTVWXZ]{2,5})$/;
const NAMES = { A: "ah", B: "beh", C: "tseh", D: "deh", E: "eh", F: "ehf", G: "gyeh", H: "hah", I: "ee", J: "yoht", K: "kah", L: "ehl", "Ł": "ehw", M: "ehm", N: "ehn", O: "oh", P: "peh", Q: "koo", R: "ehr", S: "ehs", T: "teh", U: "oo", V: "fow", W: "voo", X: "eeks", Y: "EEG-rehk", Z: "zeht" };
function respellWord(w) {
  w = w.toLowerCase();
  if (ODD[w]) return ODD[w];
  const s = [];
  for (let i = 0; i < w.length;) {
    const ch = w[i];
    if (VOWEL[ch]) {
      if (w.startsWith("au", i) && !/^(nauk|nauc|zauf|zauw)/.test(w)) { s.push({ v: "ow" }); i += 2; continue; }
      const next = w[i + 1] || "";
      if (ch === "i" && VOWEL[next] && s.length && !s[s.length - 1].v) { s.push({ c: "y" }); i++; continue; }
      let v = VOWEL[ch];
      if (ch === "ą") v = /[pb]/.test(next) ? "om" : /[lł]/.test(next) ? "oh" : "on";
      if (ch === "ę") v = /[pb]/.test(next) ? "em" : !next || /[lł]/.test(next) ? "eh" : "en";
      s.push({ v }); i++; continue;
    }
    const hit = SOUND.find(([a]) => w.startsWith(a, i));
    if (!hit) { if (!/[a-z]/.test(ch)) return null; s.push({ c: ch }); i++; continue; }
    let [a, out] = hit;
    i += a.length;
    if (out.endsWith("~")) { // soft sound written with i: the i is a vowel only when none follows
      out = out.slice(0, -1);
      if (!VOWEL[w[i]]) { s.push({ c: out }, { v: "ee" }); continue; }
      if (out === "n") out = "ny";
    }
    if (out === "rz") { const b = s[s.length - 1]; out = b && b.c && VOICELESS.has(b.c) ? "sh" : "zh"; }
    if (out === "v") { const b = s[s.length - 1]; if (b && b.c && VOICELESS.has(b.c)) out = "f"; }
    out.split("+").forEach(c => s.push({ c }));
  }
  for (let i = s.length - 1; i >= 0; i--) { // voiced sounds go dull at the end and before dull ones
    const n = s[i + 1];
    if (s[i].c && DULL[s[i].c] && (!n || (n.c && VOICELESS.has(n.c)))) s[i].c = DULL[s[i].c];
  }
  s.forEach((x, i) => { if (x.c === "h" && (/^(s|z|t|c|k|p)$/.test(s[i - 1]?.c) || (s[i - 1]?.v && !s[i + 1]?.v))) x.c = "kh"; }); // so that s + h isn't read as "sh", and ah + h is heard at all
  const at = s.flatMap((x, i) => x.v ? [i] : []);
  if (!at.length) return s.map(x => x.c).join("");
  const cuts = [0];
  for (let k = 1; k < at.length; k++) {
    const from = at[k - 1] + 1, to = at[k], n = to - from;
    let cut = n <= 1 ? from : to - 1;
    if (n >= 2) {
      const a = s[to - 2].c, b = s[to - 1].c;
      if ((/^(r|l|w|y)$/.test(b) && !/^(r|l|w|y|n|m|ny)$/.test(a)) || (/^(s|sh)$/.test(a) && /^(t|p|k|ch)$/.test(b)) || (b === "sh" && /^(p|t|k)$/.test(a)) || (b === "y" && a !== "y")) cut = to - 2;
    }
    cuts.push(cut);
  }
  const syl = cuts.map((c, k) => s.slice(c, cuts[k + 1]).map(x => x.v || x.c).join(""));
  let hitAt = syl.length - 2;
  if (syl.length > 2 && /(yka|ika|yki|iki|ykę|ikę|yką|iką|yko|iko|liśmy|łyśmy|liście|łyście)$/.test(w)) hitAt--;
  // "would" endings don't count for stress: CHCIAłabym, ZROBiłbym, CHCIElibyśmy
  const would = /(?:ł[aoy]?|li)by(m|ś|śmy|ście)?$/.exec(w);
  if (would && syl.length > 2) hitAt = Math.max(0, syl.length - (/^ś(my|cie)$/.test(would[1] || "") ? 4 : 3));
  return syl.map((x, k) => k === hitAt ? x.toUpperCase() : x).join("-");
}
function respell(text) {
  text = text.replace(/\b112\b/g, "sto dwanaście");
  if (/\d/.test(text)) return "";
  const out = [];
  let lead = "";
  for (const raw of speakable(text).match(/[\p{L}-]+/gu) || []) {
    if (INITIALS.test(raw)) { out.push([...raw].map((l, i) => i === raw.length - 1 ? NAMES[l].toUpperCase() : NAMES[l]).join("-")); continue; }
    const bits = raw.toLowerCase() in ODD ? [respellWord(raw)] : raw.split("-").filter(Boolean).map(respellWord);
    if (bits.includes(null)) return "";
    const r = bits.join(" ");
    if (raw.length === 1 && /[wz]/i.test(raw)) { lead = raw.toLowerCase() === "w" ? "v" : "z"; continue; }
    if (lead) { out.push((VOICELESS.has(r.slice(0, 2).toLowerCase()) || VOICELESS.has(r[0].toLowerCase()) ? DULL[lead] : lead) + " " + r); lead = ""; }
    else out.push(r);
  }
  return out.join("  ").split(/([A-Z]{2,}|[A-Z])/).map((x, i) => i % 2 ? `<b>${x}</b>` : x).join("");
}

// ---------- search ----------
const SAME = ["toilet restroom bathroom loo wc lavatory washroom", "bill check cheque", "pharmacy chemist drugstore", "train railway", "tram streetcar",
  "metro subway underground", "petrol gas fuel gasoline", "lift elevator", "phone mobile cell cellphone", "rubbish trash garbage bin", "chips fries", "pavement sidewalk", "tyre tire", "boot trunk", "windscreen windshield", "licence license permit", "diversion detour", "autumn fall", "mum mom mother", "biscuit cookie", "wardrobe closet", "hire rent rental", "plaster bandaid", "neighbour neighbor", "humour humor", "honour honor", "letterbox mailbox", "fridge refrigerator", "crossing crosswalk", "screenwash washer", "mark grade", "break recess", "shop store", "luggage baggage suitcase bag",
  "sick ill unwell", "cash atm cashpoint", "hello hi", "goodbye bye", "thank thanks", "sorry apologise apologize", "flat apartment", "film movie cinema", "holiday vacation",
  "colour color", "allergic allergy allergies", "hurts hurt pain ache aches", "stolen robbed thief theft stole", "wifi internet", "car vehicle", "motorway highway", "theatre theater",
  "ambulance paramedic", "supper dinner", "starter appetizer", "queue line", "speak talk", "expensive pricey", "breakdown broke broken", "nappy diaper", "junction intersection crossroads", "lawyer attorney solicitor", "tin can", "secondary high", "surgery office", "draught draft", "kindergarten preschool nursery", "bus coach", "takeaway takeout", "crisps chips", "trainers sneakers", "courgette zucchini", "aubergine eggplant", "tap faucet", "timetable schedule", "return roundtrip", "single oneway",
  "doctor gp physician", "taxi cab uber", "centre center downtown", "zloty zlotys złoty pln", "parcel package", "peanut peanuts nut nuts", "dairy milk lactose", "roommate flatmate", "colleague coworker", "sweets candy", "football soccer", "trousers pants", "aeroplane airplane plane", "moustache mustache", "diarrhoea diarrhea", "dorm dormitory halls"].map(x => x.split(" "));
const LIGHT = new Set("a an the i me my you your we is are am was be it this that to of in on at for with and or do does did can could would will please where what how when who have has got need want there some any im id s t re".split(" "));
const INDEX = [];
function indexAll() {
  for (const s of DB.situations) for (const [sec, ids] of s.s) for (const id of ids) {
    if (HOME_OF[id] !== s.id) continue;
    const p = DB.phrases[id];
    if (p._) continue;
    p._ = 1;
    INDEX.push({ id, en: [p.e, ...(p.a || [])].map(words), pl: words(p.p), sec: words(sec + " " + s.t) });
  }
}
function near(a, b, max) { // edit distance, giving up above max
  if (Math.abs(a.length - b.length) > max) return false;
  let row = [...Array(b.length + 1).keys()];
  for (let i = 1; i <= a.length; i++) {
    const next = [i];
    for (let j = 1; j <= b.length; j++) next[j] = Math.min(row[j] + 1, next[j - 1] + 1, row[j - 1] + (a[i - 1] !== b[j - 1]));
    row = next;
  }
  return row[b.length] <= max;
}
function hitScore(q, list, loose) {
  let best = 0;
  for (const w of list) {
    if (w === q) return 10;
    if (q.length > 1 && w.startsWith(q)) best = Math.max(best, 7);
    else if (w.length > 3 && w.length > q.length - 3 && q.startsWith(w)) best = Math.max(best, 5);
    else if (q.length > 3 && w.includes(q)) best = Math.max(best, 3);
    else if (loose && q.length > 3 && near(q, w, q.length > 6 ? 2 : 1)) best = Math.max(best, 2);
  }
  return best;
}
function find(text) {
  const qs = words(text);
  if (!qs.length) return [];
  let must = qs.filter(q => !LIGHT.has(q));
  if (!must.length) must = qs;
  const extra = qs.filter(q => !must.includes(q));
  const alike = must.map(q => (SAME.find(g => g.includes(q)) || []).filter(x => x !== q));
  const whole = qs.join(" ");
  const rare = {}; // when only some words match, the unusual ones count for more
  const run = (loose, part, sec) => {
    if (part) must.forEach(q => { rare[q] = 1 / (1 + Math.log2(1 + INDEX.filter(it => it.en.some(l => l.includes(q)) || it.pl.includes(q)).length)); });
    const out = [];
    for (const it of INDEX) {
      let top = 0;
      for (const list of [...it.en, it.pl]) {
        let sum = 0;
        for (let k = 0; k < must.length; k++) {
          const q = must[k];
          const s = Math.max(sec && it.sec.includes(q) ? 4 : 0, hitScore(q, list, loose), ...alike[k].map(a => hitScore(a, list, false) * 0.8));
          if (!s && !part) { sum = 0; break; }
          sum += part ? s * rare[q] * 4 : s;
        }
        if (!sum) continue;
        for (const q of extra) if (list.includes(q)) sum += 3;
        const joined = list.join(" ");
        if (joined === whole) sum += 30; else if (joined.startsWith(whole + " ")) sum += 8;
        top = Math.max(top, sum - Math.max(0, list.length - qs.length) * 0.5);
      }
      if (top) out.push([top, it.id]);
    }
    return out.sort((a, b) => b[0] - a[0]).map(x => x[1]);
  };
  for (const how of [[false], [false, false, true], [true], [false, true]]) { // exact, then by section name, then misspelt, then any one of the words
    const r = run(...how);
    if (r.length) { r.close = how[0] || !!how[1]; return r; }
  }
  return [];
}

// ---------- sound ----------
const synth = window.speechSynthesis;
let voices = [];
const loadVoices = () => { voices = synth ? synth.getVoices() : []; };
if (synth) { loadVoices(); synth.addEventListener?.("voiceschanged", loadVoices); }
const voiceFor = l => voices.find(v => v.lang.toLowerCase().replace("_", "-").startsWith(l) && v.localService) || voices.find(v => v.lang.toLowerCase().startsWith(l));
const NO_VOICE = "This browser has no Polish voice. Add Polish in your phone's text-to-speech settings.";
let turn = 0;
function speak(text, rate = 1, lang = "pl") {
  return new Promise(done => {
    if (!synth) { toast("This browser can't read aloud."); return done(false); }
    if (!voices.length) loadVoices();
    if (lang === "pl" && voices.length && !voiceFor("pl")) { toast(NO_VOICE); return done(false); }
    synth.cancel();
    const mineNow = ++turn, u = new SpeechSynthesisUtterance(text);
    u.lang = lang === "pl" ? "pl-PL" : "en-GB";
    u.rate = rate;
    const v = voiceFor(lang);
    if (v) u.voice = v;
    const limit = setTimeout(() => done(mineNow === turn), 3000 + text.length * 200 / rate);
    u.onend = () => { clearTimeout(limit); done(true); };
    u.onerror = e => {
      clearTimeout(limit);
      if (mineNow === turn && !/interrupted|canceled/.test(e.error)) toast(lang === "pl" ? NO_VOICE : "The voice didn't start. Try again.");
      done(false);
    };
    synth.speak(u);
  });
}
/* One tap normal, two taps three-quarter speed, three taps half. The first tap
   plays at once, and a second tap restarts it slower. */
let taps = { n: 0, at: 0, text: "" };
function listen(text) {
  stopPlayer();
  const now = Date.now();
  taps = { n: taps.text === text && now - taps.at < 450 ? Math.min(taps.n + 1, 3) : 1, at: now, text };
  const rate = [1, 0.75, 0.5][taps.n - 1];
  if (taps.n > 1) toast(taps.n === 2 ? "Three-quarter speed" : "Half speed");
  speak(text, rate);
}

// hands-free: English, a gap to answer in, then the Polish twice
let play = null;
function startPlayer(ids, title) {
  stopPlayer();
  if (!ids.length) return;
  play = { ids, title, i: 0, on: true, run: 0 };
  document.body.classList.add("playing");
  wake(true);
  loop();
}
function stopPlayer() {
  if (!play) return;
  play.run = -1; play = null;
  synth?.cancel(); wake(false);
  $("#player").hidden = true;
  document.body.classList.remove("playing");
  document.querySelectorAll("li.now").forEach(x => x.classList.remove("now"));
}
const wait = ms => new Promise(r => setTimeout(r, ms));
async function loop() {
  const me = play, run = ++me.run, live = () => play === me && me.run === run && me.on;
  while (live()) {
    const p = phrase(me.ids[me.i]);
    drawPlayer();
    const first = await speak(speakable(p.e), 1, "en");
    if (!live()) return;
    await wait(first ? 1800 : 600); if (!live()) return;
    const ok = await speak(spoken(p), 0.9);
    if (!live()) return;
    if (!ok) { stopPlayer(); return; }
    await wait(900); if (!live()) return;
    await speak(spoken(p), 0.9);
    await wait(1200); if (!live()) return;
    if (me.i + 1 >= me.ids.length) { stopPlayer(); toast("That's the end of the list."); return; }
    me.i++;
  }
}
function drawPlayer() {
  const p = phrase(play.ids[play.i]), box = $("#player");
  box.hidden = false;
  const had = box.contains(document.activeElement) ? document.activeElement.dataset.do : "";
  box.innerHTML = `<div><p><b lang="pl">${esc(forms(p).map(f => f[0]).join(" / "))}</b>${esc(p.e)}<br>${play.i + 1} of ${play.ids.length}</p>
    <button class="icon" data-do="ppause" aria-label="${play.on ? "Pause" : "Play"}">${ico(play.on ? "pause" : "play")}</button>
    <button class="icon" data-do="pnext" aria-label="Next phrase">${ico("skip-forward")}</button>
    <button class="icon" data-do="pstop" aria-label="Stop">${ico("x")}</button></div>`;
  if (had) box.querySelector(`[data-do=${had}]`)?.focus();
  document.querySelectorAll("li.now").forEach(x => x.classList.remove("now"));
  document.querySelector(`li[data-id="${CSS.escape(play.ids[play.i])}"]`)?.classList.add("now");
}
let lock = null;
async function wake(on) {
  try {
    if (on) lock = await navigator.wakeLock?.request("screen");
    else { await lock?.release(); lock = null; }
  } catch { /* the screen may simply switch off */ }
}

// ---------- speech check ----------
const Rec = window.SpeechRecognition || window.webkitSpeechRecognition;
let ear = null;       // the check that is running
let aiDown = 0;       // OpenAI failed: use Google until this time
// A refused key or an empty account won't mend itself, so stay with Google; anything else is tried again after two minutes.
const aiFailed = e => { aiDown = e.stop ? Infinity : Date.now() + 120000; };
const useAI = () => aiKey() && Date.now() >= aiDown;
const NUMBERISH = /^(zer|pierwsz|drug|wpol$|poludni|polnoc|jed|dw|trz|czter|czwart|pie[tc]|sze?s|szost|siod|siedem|osiem|osm|dziewi|dziesi|sto|set|poltor|pol$|godzin|minut)/;
function mark(target, heard) {
  heard = heard.replace(/sto dwana[sś]cie/gi, "112");
  const want = words(speakable(target).replace(/sto dwanaście/gi, "112")), got = words(heard), figures = /\d/.test(heard) && !/\d/.test(target);
  const left = [...got];
  const ok = want.map(w => {
    let k = left.indexOf(w);
    if (k < 0) k = left.findIndex(g => near(w, g, w.length > 7 ? 2 : w.length > 3 ? 1 : 0));
    if (k < 0 && figures && (/^(za|po|w|o|na|i)$/.test(w) || NUMBERISH.test(w))) return true;
    if (k >= 0) left.splice(k, 1);
    return k >= 0;
  });
  return { ok, n: ok.filter(Boolean).length, heard, target };
}
const bestMark = (targets, heards) => targets.flatMap(t => heards.map(h => mark(t, h))).sort((a, b) => b.n / (b.ok.length || 1) - a.n / (a.ok.length || 1))[0];
function resultHtml(r) {
  const all = r.n === r.ok.length, most = r.n / r.ok.length >= 0.6;
  const shown = speakable(r.target).split(/[\s-]+/).filter(x => words(x).length);
  return `<h2>${all ? "Understood" : most ? "Nearly all understood" : "Some of it came through"}</h2>
    <p>${r.n} of ${r.ok.length} ${r.ok.length === 1 ? "word" : "words"}</p>
    ${shown.length === r.ok.length && !all ? `<p class="words" lang="pl">${shown.map((w, i) => `<span class="${r.ok[i] ? "yes" : "no"}">${esc(w)}</span>`).join("")}</p>` : ""}
    <p>Heard: <span lang="pl">${esc(r.heard)}</span></p>
    ${all ? "" : `<p class="hint">${most ? "A Polish speaker would probably follow you." : "Listen again slowly (tap Listen three times), then have another go."}</p>`}`;
}
function sayIt(targets, out, btn) {
  if (ear) { ear.stop(); return; }
  stopPlayer(); synth?.cancel();
  const label = btn.querySelector("span"), idle = label.textContent;
  const show = html => { if (out.isConnected) { out.hidden = false; out.innerHTML = html; } };
  const end = () => { ear = null; btn.classList.remove("on", "live"); label.textContent = idle; };
  const begin = () => { btn.classList.add("on", "live"); label.textContent = "Stop"; show("<p>Listening. Say the phrase, then wait or tap Stop.</p>"); };
  const micNo = "<p>The microphone is switched off for this page. Allow it in the browser's site settings, then try again.</p>";
  const nothing = "<p>Nothing was heard. Hold the phone a little closer and try again.</p>";
  if (useAI() && window.MediaRecorder && navigator.mediaDevices) {
    ear = { stop() {} };
    navigator.mediaDevices.getUserMedia({ audio: true }).then(stream => {
      const rec = new MediaRecorder(stream), bits = [];
      let gone = false;
      const limit = setTimeout(() => ear?.stop(), 9000);
      ear = { stop() { clearTimeout(limit); if (rec.state !== "inactive") rec.stop(); }, drop() { gone = true; this.stop(); } };
      rec.ondataavailable = e => bits.push(e.data);
      rec.onstop = async () => {
        stream.getTracks().forEach(t => t.stop());
        end();
        if (gone) return;
        show("<p>Checking with OpenAI…</p>");
        try {
          const text = await transcribe(new Blob(bits, { type: rec.mimeType }));
          show(text.trim() ? resultHtml(bestMark(targets, [text])) : nothing);
        } catch (e) {
          aiFailed(e);
          show(`<p>${esc(e.message)} ${Rec ? "Google will listen instead: tap Say it again." : "This browser has no Google listening to fall back on."}</p>`);
        }
      };
      rec.start(); begin();
    }).catch(() => { end(); show(micNo); });
    return;
  }
  if (!Rec) { show("<p>This browser can't listen. Open the page in Chrome, or add an OpenAI key in Settings.</p>"); return; }
  const rec = new Rec();
  let heard = null, bad = "", gone = false;
  rec.lang = "pl-PL"; rec.maxAlternatives = 5; rec.interimResults = false;
  rec.onresult = e => { heard = [...e.results[0]].map(a => a.transcript); };
  rec.onerror = e => { bad = e.error; };
  rec.onend = () => {
    end();
    if (gone) return;
    if (heard?.some(h => words(h).length)) show(resultHtml(bestMark(targets, heard.filter(h => words(h).length))));
    else show(/not-allowed|service/.test(bad) ? micNo : bad === "network" ? "<p>Google's listening needs the internet, and it couldn't be reached.</p>" : nothing);
  };
  ear = { stop() { rec.stop(); }, drop() { gone = true; rec.abort(); } };
  try { rec.start(); begin(); } catch { end(); show(nothing); }
}

// ---------- OpenAI, with Google when there is no key or it fails ----------
async function askOpenAI(path, init) {
  const stop = new AbortController(), limit = setTimeout(() => stop.abort(), 20000);
  let r;
  try {
    r = await fetch("https://api.openai.com/v1/" + path, { ...init, method: "POST", signal: stop.signal, headers: { ...init.headers, Authorization: "Bearer " + aiKey() } });
  } catch { throw Error("OpenAI couldn't be reached."); } finally { clearTimeout(limit); }
  if (r.status === 401) throw Object.assign(Error("OpenAI didn't accept your key."), { stop: true });
  if (r.status === 429) throw Object.assign(Error("Your OpenAI account is out of credit or over its limit."), { stop: true });
  if (!r.ok) throw Error(`OpenAI answered with an error (${r.status}).`);
  return r.json();
}
async function transcribe(blob) {
  const f = new FormData();
  f.append("file", blob, /mp4/.test(blob.type) ? "say.mp4" : "say.webm");
  f.append("model", "gpt-transcribe");
  f.append("languages[]", "pl");
  return (await askOpenAI("audio/transcriptions", { body: f })).text || "";
}
async function translateAI(text, to) {
  const me = st.me === "f" ? " The speaker is a woman." : st.me === "m" ? " The speaker is a man." : "";
  const ask = to === "pl"
    ? "Translate the user's text into natural, polite, everyday Polish that a traveller would say aloud." + me + " Reply with the Polish only."
    : "Translate the user's Polish text into plain English. Reply with the English only.";
  const j = await askOpenAI("chat/completions", {
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ model: "gpt-6-luna", reasoning_effort: "none", messages: [{ role: "system", content: ask }, { role: "user", content: text }] })
  });
  const out = j.choices?.[0]?.message?.content?.trim();
  if (!out) throw Error("OpenAI sent back nothing.");
  return out;
}
async function translateGoogle(text, to, note) { // Chrome's own on-device translator, where it exists
  if (!("Translator" in self)) return null;
  const pair = { sourceLanguage: to === "pl" ? "en" : "pl", targetLanguage: to };
  const within = (job, ms) => Promise.race([job, wait(ms).then(() => null)]);
  const can = await within(Translator.availability(pair), 2500);
  if (!can || can === "unavailable") return null;
  if (can !== "available") note("<p>Getting Google's translator ready. The first time can take a minute.</p>");
  const t = await within(Translator.create(pair), 60000);
  return t && ((await within(t.translate(text), 15000)) || "").trim() || null;
}
async function translate(text, to, out) {
  const say = h => { if (out.isConnected) out.innerHTML = h; };
  let why = "", got = null, by = "";
  say("<p>Translating…</p>");
  if (useAI()) try { got = await translateAI(text, to); by = "OpenAI"; } catch (e) { aiFailed(e); why = e.message + " "; }
  if (!got) try { got = await translateGoogle(text, to, say); by = "Google, in this browser"; } catch { got = null; }
  if (!got) {
    const url = `https://translate.google.com/?sl=${to === "pl" ? "en" : "pl"}&tl=${to}&op=translate&text=${encodeURIComponent(text)}`;
    return say(`<p>${esc(why)}This browser has no built-in translator, so use Google Translate. Your text is filled in for you.</p>
      <div class="acts"><a class="main" href="${esc(url)}" target="_blank" rel="noopener">Open Google Translate</a></div>`);
  }
  const p = to === "pl" ? { p: got, e: text } : { p: text, e: got };
  const id = "own-" + norm(p.p).replace(/ /g, "-").slice(0, 60);
  draft[id] = { ...p, n: `Translated by ${by}. Not checked by a person.` };
  say(`${why ? `<p>${esc(why)}</p>` : ""}<p class="hint">Translated by ${esc(by)}</p><ul class="rows">${row(id)}</ul>`);
}
const draft = {}; // translations not saved yet
const any = id => phrase(id) || draft[id];

// ---------- screens ----------
let list = [];        // the phrases Next and Back step through
let lastSearch = "";
const head = (title, small = true) => `<header class="top"><button class="icon" data-do="back" aria-label="Back">${ico("arrow-left")}</button><h1 class="${small ? "small" : ""}">${esc(title)}</h1></header>`;
function row(id, plFirst) {
  const p = any(id);
  if (!p) return "";
  const a = forms(p).map(f => f[0]).join(" / "), pl = `lang="pl"`;
  return `<li data-id="${esc(id)}"><a class="row" href="#/p/${encodeURIComponent(id)}"><span>${plFirst ? `<b ${pl}>${esc(a)}</b><small>${esc(p.e)}</small>` : `<b>${esc(p.e)}</b><small ${pl}>${esc(a)}</small>`}</span></a>
    <button class="icon" data-do="hear" data-id="${esc(id)}" aria-label="Listen: ${esc(p.e)}">${ico("volume-2")}</button></li>`;
}
const sitRow = s => `<li><a class="row" href="#/s/${s.id}">${ico(s.i)}<span><b>${esc(s.t)}</b></span>${ico("chevron-right")}</a></li>`;

const SCREENS = {
  home() {
    const g = k => DB.situations.filter(s => s.g === k);
    return ["", `<header class="top"><h1>Polish phrase book</h1><a class="icon" href="#/settings" aria-label="Settings">${ico("settings")}</a></header>
      <div class="search" role="search">${ico("search")}<input id="q" type="search" enterkeyhint="search" autocomplete="off" autocapitalize="off" spellcheck="false" placeholder="English or Polish" aria-label="Search phrases in English or Polish" value="${esc(lastSearch)}"><button class="icon" data-do="clear" aria-label="Clear search" hidden>${ico("x")}</button></div>
      <div id="found" hidden></div>
      <div id="browse">
        <div class="sos"><a class="board red" href="#/s/emergency">${ico("siren")}Emergency</a><a class="board red" href="tel:112" aria-label="Call 112, emergency services">${ico("phone")}112</a></div>
        <div class="signs">${g("travel").map(s => `<a class="board ${s.c}" href="#/s/${s.id}">${ico(s.i)}${esc(s.t)}</a>`).join("")}</div>
        ${st.recent.length ? `<section class="section"><h2>Last looked at</h2><ul class="rows">${st.recent.slice(0, 4).map(id => row(id)).join("")}</ul></section>` : ""}
        <section class="section"><h2>Living in Poland</h2><ul class="rows">${g("living").map(sitRow).join("")}</ul></section>
        <section class="section"><h2>More Polish</h2><ul class="rows">${g("more").map(sitRow).join("")}</ul></section>
      </div>`];
  },

  s(id) {
    const s = SIT[id];
    if (!s) return SCREENS.home();
    const single = x => !/\s/.test(DB.phrases[x].p.replace(/ \/ /g, "/"));
    const all = s.s.flatMap(x => x[1]), nWords = all.filter(single).length;
    const split = !["signs", "time", "sounds", "emergency"].includes(id) && nWords > 7 && all.length - nWords > 7;
    const kind = split ? pick[id] || "phrases" : "";
    const secs = s.s.map(([n, ids]) => [n, ids.filter(x => !split || single(x) === (kind === "words"))]).filter(x => x[1].length);
    list = secs.flatMap(x => x[1]);
    const talks = DB.dialogues.filter(d => d.s === id);
    return [s.t, head(s.t, false) +
      (id === "emergency" ? `<a class="board red sos-call" href="tel:112">${ico("phone")}Call 112</a>
        <p class="lead">Free from any phone, for police, fire and ambulance. Ask for English.</p>` : "") +
      (id === "sounds" ? `<section><h2>Letters</h2><p class="lead">Tap a letter to hear it in a word.</p><div class="letters">${DB.letters.map(([l, e, w]) => `<button data-do="word" data-w="${esc(w)}"><b lang="pl">${esc(l)}</b><span><span lang="pl">${esc(w)}</span><small>like “${esc(e)}”</small></span></button>`).join("")}</div></section>` : "") +
      (id === "debate" ? `<p class="lead">These use the informal “you”, for friends and colleagues you know well.</p>` : "") +
      (split ? `<div class="seg" role="group" aria-label="Show">${["phrases", "words"].map(k => `<button data-do="kind" data-k="${k}" data-s="${id}" aria-pressed="${kind === k}">${k === "words" ? "Single words" : "Phrases"}</button>`).join("")}</div>` : "") +
      `<div class="acts" style="margin-top:8px"><button class="plain" data-do="playall" data-t="${esc(s.t)}">${ico("play")}Play all, hands-free</button></div>` +
      secs.map(([n, ids]) => `<section class="section"><h2>${esc(n)}</h2><ul class="rows">${ids.map(x => row(x, id === "signs" || id === "sounds")).join("")}</ul></section>`).join("") +
      (talks.length ? `<section class="section"><h2>Try a dialogue</h2><ul class="rows">${talks.map(talkRow).join("")}</ul></section>` : "")];
  },

  p(id) {
    const p = any(id);
    if (!p) return SCREENS.home();
    if (phrase(id)) { st.recent = [id, ...st.recent.filter(x => x !== id)].slice(0, 12); keep(); }
    const f = forms(p), s = SIT[HOME_OF[id]], at = list.indexOf(id);
    const say = f.map(x => respell(x[0])).filter(Boolean);
    const near = at >= 0 && list.length > 1;
    return [p.e, head(s ? s.t : "Your phrase") + `
      <div class="board phrase ${s && s.c !== "white" ? s.c : "green"}">
        ${f.map(x => `<div class="form">${x[1] ? `<span class="who">${x[1]}</span>` : ""}<p class="pl" lang="pl">${esc(x[0])}</p></div>`).join("")}
        <p class="en">${esc(p.e)}</p>
      </div>
      <div class="tools"><div>
        <button data-do="listen" data-id="${esc(id)}" aria-describedby="slower">${ico("volume-2")}<span>Listen</span></button>
        <button data-do="say" data-id="${esc(id)}">${ico("mic")}<span>Say it</span></button></div><div>
        <button data-do="show" data-id="${esc(id)}">${ico("maximize")}<span>Show</span></button>
        <button data-do="save" data-id="${esc(id)}" aria-pressed="${st.saved.includes(id)}" class="${st.saved.includes(id) ? "on" : ""}">${ico("bookmark")}<span>${st.saved.includes(id) ? "Saved" : "Save"}</span></button></div>
      </div>
      <div class="result" id="result" role="status" hidden></div>
      <p class="hint" id="slower" style="margin-top:10px">Tap Listen twice for slower, three times for slowest.</p>
      ${say.length ? `<p class="saylike">Say it like: ${say.join(" <br>or ")}</p>` : ""}
      ${p.n ? `<p class="note">${esc(p.n)}</p>` : ""}
      ${p.g === "speaker" ? `<fieldset class="seg" style="margin-top:20px"><legend>Which form is yours?</legend>${formButtons()}</fieldset>` : ""}
      ${near ? `<div class="steps">${at > 0 ? `<a class="plain" href="#/p/${encodeURIComponent(list[at - 1])}" data-do="step">Previous</a>` : "<span></span>"}${at < list.length - 1 ? `<a class="plain" href="#/p/${encodeURIComponent(list[at + 1])}" data-do="step">Next phrase</a>` : ""}</div>` : ""}`];
  },

  talks() {
    const by = DB.situations.map(s => [s, DB.dialogues.filter(d => d.s === s.id)]).filter(x => x[1].length);
    return ["Dialogues", `<header class="top"><h1>Dialogues</h1></header><p class="lead">Short scenes. The other person speaks, then it is your turn.</p>
      ${by.map(([s, ds]) => `<section class="section"><h2>${esc(s.t)}</h2><ul class="rows">${ds.map(talkRow).join("")}</ul></section>`).join("")}`];
  },

  t(id) {
    const d = TALK[id];
    if (!d) return SCREENS.talks();
    if (talk.id !== id) talk = { id, i: 0, open: false };
    while (talk.i < d.l.length && !d.l[talk.i][0]) talk.i++;
    const line = ([me, pl, en]) => `<div class="line ${me ? "me" : ""}"><b lang="pl">${esc(mine(pl))}</b>${esc(en)}</div>`;
    const now = d.l[talk.i];
    return [d.t, head(d.t) + `<p class="lead">${esc(d.w)}</p>${now && d.l.some(x => Array.isArray(x[1])) ? `<fieldset class="seg" style="margin-bottom:20px"><legend>You are</legend>${[["m", "A man"], ["f", "A woman"]].map(([x, t]) => `<button data-do="me" data-k="${x}" aria-pressed="${st.me === x}">${t}</button>`).join("")}</fieldset><p class="hint" style="margin:-10px 0 20px">${st.me ? "Used in the whole book. Change it here or in Settings." : "Choose one, and the whole book uses it. Until then, lines are shown as a man says them."}</p>` : ""}<div class="talk">${d.l.slice(0, talk.i).map(line).join("")}</div>` +
      (now ? `<div class="turn"><h2>Your turn</h2><p class="q">Say “${esc(now[2])}”</p>
        ${talk.open ? `<p class="saylike"><b lang="pl">${esc(mine(now[1]))}</b><br>${respell(mine(now[1]))}</p>` : ""}
        <div class="acts">${talk.open ? `<button class="plain" data-do="tlisten">${ico("volume-2")}Listen</button>` : `<button class="plain" data-do="topen">${ico("eye")}Show the Polish</button>`}
        <button class="plain" data-do="tsay">${ico("mic")}<span>Say it</span></button>
        <button class="main" data-do="tnext">${talk.i >= d.l.length - 1 ? "Finish" : "Next line"}</button></div>
        <div class="result" id="result" role="status" hidden></div></div>`
        : `<div class="turn"><h2>That's the whole scene.</h2><div class="acts"><button class="main" data-do="tagain">${ico("rotate-ccw")}Start again</button><a class="plain" href="#/talks">All dialogues</a></div></div>`)];
  },

  practise() {
    const due = dueIds(), src = source();
    const opt = (v, t) => `<option value="${v}" ${practise.from === v ? "selected" : ""}>${esc(t)}</option>`;
    return ["Practise", `<header class="top"><h1>Practise</h1></header>
      <div class="field"><label for="from">Phrases from</label><select id="from" class="plain" style="width:100%;justify-content:flex-start">
        ${opt("due", `Ready to review (${due.length})`)}${opt("saved", `Saved (${st.saved.length})`)}
        ${DB.situations.map(s => opt(s.id, s.t)).join("")}</select></div>
      ${src.length < 4 ? `<p class="note">${practise.from === "due" ? "Nothing is ready to review. Practise a situation first, and its phrases come back here after a day or more." : "Save at least four phrases to practise them here. Until then, pick a situation."}</p>` : `
      <ul class="rows section">
        <li><button class="row" data-do="quiz" data-k="hear">${ico("ear")}<span><b>Hear it, pick the meaning</b><small>Ten phrases, four choices each</small></span>${ico("chevron-right")}</button></li>
        <li><button class="row" data-do="quiz" data-k="recall">${ico("book-open")}<span><b>Say it from memory</b><small>See the English, say the Polish, then check</small></span>${ico("chevron-right")}</button></li>
        <li><button class="row" data-do="playsrc">${ico("play")}<span><b>Listen, hands-free</b><small>English, a pause for you, then Polish twice</small></span>${ico("chevron-right")}</button></li>
      </ul>`}`];
  },

  quiz() {
    if (!quiz) return SCREENS.practise();
    const n = quiz.ids.length, top = head("Practise");
    if (quiz.i >= n) return ["Practise", top + `<h2>${quiz.right} of ${n}</h2><p class="note">${quiz.right === n ? "All of them. They come back for review from tomorrow." : "The ones you missed come back for review first."}</p>
      <div class="acts"><button class="main" data-do="quiz" data-k="${quiz.kind}">Another ten</button><a class="plain" href="#/practise">Done</a></div>`];
    const id = quiz.ids[quiz.i], p = phrase(id);
    const bar = `<div class="gauge" role="img" aria-label="Phrase ${quiz.i + 1} of ${n}"><i style="width:${100 * quiz.i / n}%"></i></div>`;
    const text = forms(p).map(f => f[0]).join(" / ");
    if (quiz.kind === "hear") {
      const done = quiz.pick != null, silent = !synth || (voices.length && !voiceFor("pl"));
      return ["Practise", top + bar + `<h2>What does it mean?</h2>
        <div class="acts"><button class="main" data-do="listen" data-id="${esc(id)}">${ico("volume-2")}<span>Listen</span></button></div>
        ${done || silent || quiz.peek ? `<p class="saylike"><b lang="pl">${esc(text)}</b></p>` : `<div class="acts"><button class="plain" data-do="qpeek">${ico("eye")}Show the Polish</button></div>`}
        <div class="opts">${quiz.opts.map(o => `<button data-do="qpick" data-id="${esc(o)}" ${done ? "disabled" : ""} class="${done && o === id ? "right" : done && o === quiz.pick ? "wrong" : ""}">${esc(phrase(o).e)}${done && o === id ? "<small>Correct</small>" : done && o === quiz.pick ? "<small>Your answer</small>" : ""}</button>`).join("")}</div>
        ${done ? `<div class="acts"><button class="main" data-do="qnext">${quiz.i + 1 === n ? "See your score" : "Next"}</button></div>` : ""}`];
    }
    return ["Practise", top + bar + `<h2>Say this in Polish</h2><p class="saylike" style="font-size:1.625rem;margin-top:6px"><b>${esc(p.e)}</b></p>
      ${quiz.open ? `<p class="saylike"><b lang="pl">${esc(text)}</b><br>${forms(p).map(f => respell(f[0])).filter(Boolean).join(" <br>or ")}</p>
        <div class="acts"><button class="plain" data-do="listen" data-id="${esc(id)}">${ico("volume-2")}<span>Listen</span></button></div>
        <div class="acts"><button class="main" data-do="qgot" data-ok="1">I knew it</button><button class="plain" data-do="qgot">Not yet</button></div>`
        : `<div class="acts"><button class="plain" data-do="say" data-id="${esc(id)}">${ico("mic")}<span>Say it</span></button><button class="main" data-do="qopen">Show the Polish</button></div>
        <div class="result" id="result" role="status" hidden></div>`}`];
  },

  saved() {
    list = st.saved.filter(phrase);
    return ["Saved", `<header class="top"><h1>Saved</h1></header>` + (list.length
      ? `<div class="acts" style="margin:0 0 16px"><button class="plain" data-do="playall" data-t="Saved">${ico("play")}Play all, hands-free</button></div><ul class="rows">${list.map(x => row(x)).join("")}</ul>`
      : `<p class="lead">Phrases you save show up here, ready for when you need them. Open any phrase and tap Save.</p><div class="acts"><a class="main" href="#/">Find a phrase</a></div>`)];
  },

  settings() {
    const v = voiceFor("pl"), k = aiKey();
    return ["Settings", head("Settings", false) + `
      <fieldset class="seg"><legend>I speak as</legend>${formButtons()}</fieldset>
      <fieldset class="seg section"><legend>Colours</legend>${[["", "Same as phone"], ["light", "Light"], ["dark", "Dark"]].map(([x, t]) => `<button data-do="theme" data-k="${x}" aria-pressed="${st.theme === x}">${t}</button>`).join("")}</fieldset>
      <section class="section"><h2>Polish voice</h2><p>${v ? "Found: " + esc(v.name) : voices.length ? NO_VOICE : "Not known yet. Tap to try it."}</p>
        <div class="acts"><button class="plain" data-do="word" data-w="Dzień dobry">${ico("volume-2")}Try the voice</button></div></section>
      <section class="section text"><h2>OpenAI (optional)</h2>
        <p>With your own OpenAI key, OpenAI translates sentences that aren't in the book and checks what you say. Without a key, or if OpenAI fails, Google does it.</p>
        <p>OpenAI charges your account for each use, so set a spending limit there. Testing the key makes one small charged request too. The key is kept in this browser and sent only to OpenAI. Don't add it on a shared computer.</p>
        ${k ? `<p><b>A key is saved, ending in ${esc(k.slice(-4))}.</b></p><div class="acts"><button class="plain" data-do="keytest">Test the key</button><button class="plain" data-do="keyoff">Remove the key</button></div>`
          : `<form id="keyform" class="field"><label for="key">Your OpenAI key</label><input id="key" type="password" autocomplete="off" spellcheck="false" placeholder="sk-…"><div class="acts"><button class="main">Save the key</button><a class="plain" href="https://platform.openai.com/api-keys" target="_blank" rel="noopener">Get a key</a></div></form>`}
        <p id="keysay" role="status"></p></section>
      <ul class="rows section"><li><a class="row" href="#/help"><span><b>Help and privacy</b></span>${ico("chevron-right")}</a></li></ul>
      <section class="section"><h2>Start afresh</h2><p>Removes saved phrases, progress and settings from this browser.</p><div class="acts">${wiping ? `<button class="main danger" data-do="wipe">Yes, remove everything</button><button class="plain" data-do="wipeno">Keep it</button>` : `<button class="plain" data-do="wipeask">Remove everything</button>`}</div></section>`];
  },

  help() {
    return ["Help", head("Help and privacy", false) + `<div class="text">
      <section><h2>Finding a phrase</h2><p>Search in English or Polish. You can leave out accents, so "dziekuje" finds "dziękuję". Or open a sign on the first screen.</p></section>
      <section class="section"><h2>On a phrase</h2><ul>
        <li><b>Listen</b>: once for normal speed, twice for three-quarter speed, three times for half.</li>
        <li><b>Say it</b>: the phone listens and shows how much it understood. It tests whether you can be followed, not your accent.</li>
        <li><b>Show</b>: fills the screen with the Polish, to hold up to someone.</li>
        <li><b>Say it like</b>: a rough English spelling. The part in capitals is the stressed one. A "zh" sounds like the s in "measure", and "kh" like the ch in "loch". Polish has soft and hard pairs (ś and sz, ć and cz, ź and ż) that English spells alike: for the soft ones, smile and raise the tongue.</li></ul></section>
      <section class="section"><h2>Pan and Pani</h2><p>Strangers are spoken to as Pan (to a man) or Pani (to a woman). Some words also change with who is speaking. Choose your own form in Settings.</p></section>
      <section class="section"><h2>Without the internet</h2><p>Phrases, search and practice work offline once the page is open. Listening works offline if the Polish voice is on your phone. Say it and translation usually need the internet.</p></section>
      <section class="section"><h2>Privacy</h2>
        <p>There are no accounts, adverts or tracking. Saved phrases, progress, settings and your OpenAI key stay in this browser.</p>
        <p>When you tap Say it, your browser sends the sound to its own speech service (in Chrome, Google's). If you added an OpenAI key, the sound goes to OpenAI instead. If OpenAI can't be reached, your next tries go to the browser's service for two minutes; if it refuses your key or your credit has run out, until you reopen the page. Nothing listens until you tap.</p>
        <p>When you ask for a translation, that text goes to OpenAI if you added a key. Without a key, or while OpenAI is failing, Chrome translates it on your device, or you get a link that opens Google Translate with your text in it.</p>
        <p>Some voices are made online by your browser, which then sends the phrase to its maker.</p></section>
      <section class="section"><h2>About</h2><p>The phrases are shared under the Creative Commons Attribution 4.0 licence. They haven't all been checked by a native speaker yet. Lettering: Overpass (Open Font License). Icons: Lucide (ISC).</p></section>
      <p class="section hint">Version ${esc(DB.version)}</p></div>`];
  }
};
const formButtons = () => [["m", "A man"], ["f", "A woman"], ["", "Show both"]].map(([x, t]) => `<button data-do="me" data-k="${x}" aria-pressed="${st.me === x}">${t}</button>`).join("");
const talkRow = d => `<li><a class="row" href="#/t/${d.id}"><span><b>${esc(d.t)}</b><small>${esc(d.w)}</small></span>${ico("chevron-right")}</a></li>`;
const pick = {};
let talk = {}, quiz = null, wiping = false;

// practice: each phrase climbs a ladder of 1, 3, 7, 14, 30 days
const practise = { from: "basics" };
const DAY = 864e5, LADDER = [0, 1, 3, 7, 14, 30];
const dueIds = () => Object.keys(st.prog).filter(id => phrase(id) && st.prog[id][1] <= Date.now());
function source() {
  if (practise.from === "due") return dueIds();
  if (practise.from === "saved") return st.saved.filter(phrase);
  return SIT[practise.from].s.flatMap(x => x[1]);
}
function grade(id, ok) {
  const box = ok ? Math.min((st.prog[id]?.[0] || 0) + 1, 5) : 0;
  st.prog[id] = [box, Date.now() + LADDER[box] * DAY];
  if (ok) quiz.right++;
  keep();
}
function shuffle(a) { a = [...a]; for (let i = a.length - 1; i > 0; i--) { const j = Math.random() * (i + 1) | 0; [a[i], a[j]] = [a[j], a[i]]; } return a; }
function startQuiz(kind) {
  const src = source(), now = Date.now();
  const rank = id => { const p = st.prog[id]; return !p ? 1 : p[1] <= now ? 0 : 2; }; // due, then new, then the rest
  quiz = { kind, ids: shuffle(src).sort((a, b) => rank(a) - rank(b)).slice(0, 10), i: 0, right: 0 };
  quiz.ids = shuffle(quiz.ids);
  ready();
}
function ready() {
  quiz.pick = null; quiz.open = quiz.peek = false;
  const id = quiz.ids[quiz.i];
  if (!id || quiz.kind !== "hear") return;
  const seen = new Set([norm(phrase(id).e)]), pool = [...shuffle(source()), ...shuffle(SIT.basics.s.flatMap(x => x[1]))];
  const wrong = [];
  for (const o of pool) { const k = norm(phrase(o).e); if (!seen.has(k)) { seen.add(k); wrong.push(o); if (wrong.length === 3) break; } }
  quiz.opts = shuffle([id, ...wrong]);
}
const hearQuiz = () => { if (quiz?.kind === "hear" && quiz.ids[quiz.i] && quiz.pick == null) speak(spoken(phrase(quiz.ids[quiz.i])), 0.9); };

// ---------- routing and drawing ----------
const TABS = [["", "search", "Phrases"], ["talks", "messages-square", "Dialogues"], ["practise", "dumbbell", "Practise"], ["saved", "bookmark", "Saved"]];
const scrolls = {};
let here = null, depth = 0;
function route() {
  const [name, ...rest] = location.hash.replace(/^#\/?/, "").split("/");
  let arg = rest.join("/");
  try { arg = decodeURIComponent(arg); } catch { /* use it as it is */ }
  return [SCREENS[name] && name !== "home" ? name : "home", arg];
}
function draw() {
  const [name, arg] = route();
  const [title, html] = SCREENS[name](arg);
  view.innerHTML = html;
  document.title = (title ? title + " · " : "") + "Polish Phrase Master";
  const tab = { home: "", s: "", p: "", talks: "talks", t: "talks", practise: "practise", quiz: "practise", saved: "saved" }[name];
  $("#tabs").innerHTML = TABS.map(([h, i, t]) => `<a href="#/${h}" ${h === tab ? 'aria-current="page"' : ""}>${ico(i)}${t}</a>`).join("");
  if (name === "home" && lastSearch) showFound(lastSearch);
  if (play) drawPlayer();
}
function go() {
  if (here != null) scrolls[here] = lastY;
  ear?.drop?.();
  $(".show")?.close();
  $("#say").textContent = "";
  const back = going === "back";
  if (!back && here != null) depth++;
  going = "";
  here = location.hash;
  wiping = false;
  draw();
  scrollTo(0, back ? scrolls[here] || 0 : 0);
  lastY = scrollY;
  if (route()[0] === "quiz") hearQuiz();
  view.focus({ preventScroll: true });
}
let going = "", lastY = 0;
addEventListener("scroll", () => { if (location.hash === here) lastY = scrollY; }, { passive: true });
addEventListener("popstate", () => { if (!clicked) going = "back"; clicked = false; });
let clicked = false; // a tapped link, so the page change is forward, not back
const redraw = focusOn => { draw(); if (focusOn) $(focusOn)?.focus({ preventScroll: true }); };

let toastT;
function toast(t) { $("#say").textContent = t; clearTimeout(toastT); toastT = setTimeout(() => { $("#say").textContent = ""; }, 4500); }

const MORE = 30;
function showFound(text, all) {
  lastSearch = text;
  const on = words(text).length > 0 || text.trim().length > 0;
  $("#browse").hidden = on; $("#found").hidden = !on; $("[data-do=clear]").hidden = !text;
  if (!on) return;
  const ids = find(text), q = words(text).filter(w => !LIGHT.has(w));
  const sits = q.length ? DB.situations.filter(s => q.every(x => x.length > 2 && words(s.t).some(w => w.startsWith(x)))) : [];
  list = ids;
  const tr = `<section class="section"><h2>Translate “${esc(text.trim())}”</h2><div class="acts"><button class="plain" data-do="tr" data-to="pl">Into Polish</button><button class="plain" data-do="tr" data-to="en">Into English</button></div><div id="trout" class="note" aria-live="polite"></div></section>`;
  const first = ids.close ? 8 : MORE;
  $("#found").innerHTML = (ids.close ? tr + '<div class="section"></div>' : "") + `<p class="hint" role="status">${ids.length ? (ids.close ? "Not in the book as you typed it. The closest:" : `${ids.length} ${ids.length === 1 ? "phrase" : "phrases"}`) : "Not in the book. Try one word, or translate it."}</p>
    ${sits.length ? `<ul class="rows">${sits.map(sitRow).join("")}</ul>` : ""}
    ${ids.length ? `<ul class="rows" style="margin-top:8px">${ids.slice(0, all ? 999 : first).map(x => row(x)).join("")}</ul>` : ""}
    ${!all && ids.length > first ? `<div class="acts"><button class="plain" data-do="more">Show all ${ids.length}</button></div>` : ""}
    ${ids.close ? "" : tr}`;
}

function showBig(f) { // f: one form, or two to choose between
  let text = f[0][0];
  const d = document.createElement("dialog");
  d.className = "show";
  d.setAttribute("aria-label", "Polish to show someone");
  d.innerHTML = (f.length > 1 ? `<div class="bar" style="justify-content:flex-start;flex-wrap:wrap">${f.map((x, i) => `<button class="plain" data-big="${i}" aria-pressed="${!i}">${x[1]}</button>`).join("")}</div>` : "") + `<div class="big" lang="pl"><span></span></div><div class="bar"><button class="plain" data-big="hear">${ico("volume-2")}Listen</button><button class="plain" data-big="shut">${ico("x")}Close</button></div>`;
  d.querySelector("span").textContent = text;
  document.body.append(d);
  d.showModal();
  const big = d.querySelector(".big"), fit = () => {
    let lo = 20, hi = 260;
    while (hi - lo > 1) { const m = (lo + hi) >> 1; big.style.fontSize = m + "px"; const s = big.firstChild; (s.offsetHeight <= big.clientHeight && s.scrollWidth <= big.clientWidth && big.scrollWidth <= big.clientWidth) ? lo = m : hi = m; }
    big.style.fontSize = lo + "px";
  };
  fit(); addEventListener("resize", fit); wake(true);
  d.addEventListener("click", e => { const b = e.target.closest("[data-big]"); if (b?.dataset.big === "hear") listen(speakable(text)); else if (b?.dataset.big === "shut") d.close();
    else if (b) { text = f[b.dataset.big][0]; d.querySelector("span").textContent = text; d.querySelectorAll("[aria-pressed]").forEach(x => x.setAttribute("aria-pressed", x === b)); fit(); } });
  d.addEventListener("close", () => { removeEventListener("resize", fit); wake(false); d.remove(); });
}

// ---------- actions ----------
const ACT = {
  back() { depth > 0 ? (depth--, history.back()) : location.replace("#/"); },
  clear() { const q = $("#q"); q.value = ""; showFound(""); q.focus(); },
  more() { showFound(lastSearch, true); },
  hear: b => listen(spoken(any(b.dataset.id))),
  listen: b => listen(spoken(any(b.dataset.id))),
  word: b => listen(b.dataset.w),
  say: b => sayIt(targets(any(b.dataset.id)), $("#result"), b),
  show: b => showBig(forms(any(b.dataset.id))),
  save(b) {
    const id = b.dataset.id, was = st.saved.includes(id);
    if (!phrase(id) && draft[id]) st.own[id] = draft[id];
    st.saved = was ? st.saved.filter(x => x !== id) : [id, ...st.saved];
    if (was && st.own[id]) { draft[id] = st.own[id]; delete st.own[id]; st.recent = st.recent.filter(x => x !== id); delete st.prog[id]; }
    keep();
    b.classList.toggle("on", !was); b.setAttribute("aria-pressed", !was); b.querySelector("span").textContent = was ? "Save" : "Saved";
    if (!canStore) toast("This browser won't keep it after you close the page.");
  },
  kind(b) { pick[b.dataset.s] = b.dataset.k; redraw(`[data-k=${b.dataset.k}]`); },
  playall: b => startPlayer([...list], b.dataset.t),
  playsrc: () => startPlayer([...source()], "Practise"),
  ppause() { play.on = !play.on; if (play.on) loop(); else { play.run++; synth?.cancel(); drawPlayer(); } },
  pnext() { if (play.i + 1 >= play.ids.length) return stopPlayer(); play.i++; play.run++; synth?.cancel(); play.on ? loop() : drawPlayer(); },
  pstop: stopPlayer,
  tr: b => translate(lastSearch.trim(), b.dataset.to, $("#trout")),
  me(b) { st.me = b.dataset.k; keep(); redraw(`[data-do=me][data-k="${st.me}"]`); },
  theme(b) { st.theme = b.dataset.k; keep(); theme(); redraw(`[data-do=theme][data-k="${st.theme}"]`); },
  topen() { talk.open = true; redraw("[data-do=tlisten]"); },
  tlisten() { listen(mine(TALK[talk.id].l[talk.i][1])); },
  tsay(b) { sayIt([mine(TALK[talk.id].l[talk.i][1])], $("#result"), b); },
  tnext() {
    ear?.drop?.();
    const l = TALK[talk.id].l, from = ++talk.i;
    talk.open = false; draw();
    const said = l.slice(from, talk.i).filter(x => !x[0]).map(x => mine(x[1]));
    if (said.length) speak(said.join(" "), 0.9); else synth?.cancel();
    const box = $(".turn"); box.scrollIntoView({ block: "end" }); scrollBy(0, 110);
    box.querySelector("button")?.focus({ preventScroll: true });
  },
  tagain() { talk = {}; draw(); scrollTo(0, 0); view.focus({ preventScroll: true }); },
  quiz(b) { startQuiz(b.dataset.k); if (route()[0] === "quiz") { redraw(); scrollTo(0, 0); hearQuiz(); } else { clicked = true; location.hash = "#/quiz"; } },
  qpeek() { quiz.peek = true; redraw("[data-do=listen]"); },
  qpick(b) { quiz.pick = b.dataset.id; const ok = quiz.pick === quiz.ids[quiz.i]; grade(quiz.ids[quiz.i], ok); redraw("[data-do=qnext]"); toast(ok ? "Right" : "Not this time"); },
  qopen() { ear?.drop?.(); quiz.open = true; redraw("[data-do=listen]"); },
  qgot(b) { grade(quiz.ids[quiz.i], !!b.dataset.ok); ACT.qnext(); },
  qnext() { toast(""); quiz.i++; ready(); redraw(); scrollTo(0, 0); view.focus({ preventScroll: true }); const q = quiz, i = quiz.i; setTimeout(() => { if (quiz === q && q.i === i && route()[0] === "quiz" && !synth?.speaking) hearQuiz(); }, 700); }, // lets a screen reader say the heading first
  keyoff() { setAiKey(""); redraw("#key"); },
  async keytest() {
    const o = $("#keysay"); o.textContent = "Testing…";
    try { await translateAI("Good morning", "pl"); aiDown = 0; o.textContent = "The key works."; } catch (e) { o.textContent = e.message; }
  },
  wipeask() { wiping = true; redraw("[data-do=wipeno]"); },
  wipeno() { wiping = false; redraw("[data-do=wipeask]"); },
  wipe() { st = fresh(); keep(); setAiKey(""); wiping = false; quiz = null; talk = {}; theme(); redraw("[data-do=wipeask]"); toast("Everything was removed."); },
};
document.addEventListener("click", e => {
  const a = e.target.closest('a[href^="#"]');
  if (a && a.getAttribute("href") !== location.hash) clicked = true;
  if (a && a.closest("#tabs") && a.getAttribute("href") === "#/" ) { lastSearch = ""; if (location.hash === "#/" || !location.hash) { e.preventDefault(); clicked = false; draw(); scrollTo(0, 0); } }
  const b = e.target.closest("[data-do]");
  if (b && ACT[b.dataset.do]) ACT[b.dataset.do](b);
});
document.addEventListener("input", e => { if (e.target.id === "q") showFound(e.target.value); });
document.addEventListener("keydown", e => { if (e.target.id === "q" && e.key === "Enter") e.target.blur(); });
document.addEventListener("change", e => { if (e.target.id === "from") { practise.from = e.target.value; redraw("#from"); } });
document.addEventListener("submit", e => {
  if (e.target.id !== "keyform") return;
  e.preventDefault();
  const k = $("#key").value.trim();
  if (!/^sk-\S{10,}$/.test(k)) { $("#keysay").textContent = "That doesn't look like an OpenAI key. It starts with sk-."; return; }
  setAiKey(k); aiDown = 0; redraw("[data-do=keytest]");
});
function theme() { st.theme ? document.documentElement.dataset.theme = st.theme : delete document.documentElement.dataset.theme; }

// ---------- start ----------
theme();
indexAll();
if (synth) synth.addEventListener?.("voiceschanged", () => { if (route()[0] === "settings" && document.activeElement?.id !== "key") draw(); });
addEventListener("hashchange", go);
addEventListener("pagehide", () => { synth?.cancel(); ear?.drop?.(); });
go();

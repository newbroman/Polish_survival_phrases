# Polish Phrase Master: HQ

The app's record: state, Martin's decisions, open items. This repository is public: nothing private here.
Run by one app lead, a thread in Martin's app project.

## State, 2 January 2027
- **Android app 1.0.0 (code 4)**: on Google Play, Internal testing only, since 2 January 2027 11:08 UTC. Store page (12 languages), three supporter products, all 11 forms and all countries are saved in the Play Console. Nothing has been sent for review. Next upload needs code 5.
- **Live web page** (`index.html`, v50.2): the old app. Merging anything that changes it to `main` changes the live page.
- **New phrase book, web version**: `book/` (51.0-preview.3), on `main`.
- **Google Play video**: `android/store/video/`, 45 seconds, captions and music without a voice. Not on YouTube.

## Decisions (Martin)
| Date | Decision |
|---|---|
| 1 Jan 2027 | This is the phrase book to take to Google Play. |
| 1 Jan 2027 | OpenAI only, optional, with the user's own key; no DeepL. Google is the fallback and the default. |
| 1 Jan 2027 | Web version first, so that it can be reviewed; then native Android. |
| 1 Jan 2027 | Start the Android version, app ID `uk.newbroman.phrasemaster` (permanent from the first upload to Google Play). |
| 1 Jan 2027 | The app also needs a video. |
| 1 Jan 2027 | After trying 0.3.0 on a phone: "it works please publish". Steps in `hq/PLAY.md`. |
| 2 Jan 2027 | Privacy text and Google form answers approved; pull requests 1 and 3 merged. Martin made the trader and content rating declarations. |
| 1 Jan 2027 | The explanations are translated too: 12 languages, `android/tools/booktext.py`. |

## Defaults chosen by the lead, Martin to confirm
- Under Polish menus the phrases are explained in English. "Say it like" is spelled for the reader's own language (Martin, 1 Jan 2027: "make the phonetics for the other languages"): worked out by `core/Respell.kt` (sounds, stress) and `core/Spelling.kt` (one table per language; Japanese in kana, Chinese in pinyin style). Polish menus keep the English spelling.
- Without an OpenAI key (or when it fails), translation opens Google Translate with the text filled in. No translation library inside the app.
- Supporter tiers £1.99, £4.99, £9.99, unlocking nothing (`supporter_small`, `supporter_medium`, `supporter_large`).
- Video: 45 seconds, captions and music, no spoken voice.
- Icon: a green road-sign board with the letter ą. No state eagle.

## Before Google Play
- Steps, form answers and what waits on Martin: `hq/PLAY.md`.
- Waiting for Martin: try 1.0.0 from Google Play, then a last yes for the public release.
- Not tried: 1.0.0 (the first shrunk build) on a real phone, a real OpenAI key, a screen reader, a payment.
- No native speaker of Polish has read the phrases. The translations (menus, and since 0.2.0 meanings, notes and dialogues) are Claude's, unchecked by native speakers.

## Dates to watch
- 16 March 2027: the A4 Katowice to Kraków becomes free for cars; change the note on phrase 8-32.

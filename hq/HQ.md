# Polish Phrase Master: HQ

The app's record: state, Martin's decisions, open items. This repository is public: nothing private here.
Run by one app lead, a thread in Martin's app project.

## State, 1 January 2027
- **Live web page** (`index.html`, v50.2): the old app. Merging anything that changes it to `main` changes the live page.
- **New phrase book, web version** (`book/`, 51.0-preview.3): branch `claude/phrase-book-web`, pull request 1, not merged. Three outside reviews worked through.
- **Android app** (`android/`, 0.3.0): native Kotlin, branch `claude/android-app`, pull request 3, on top of the web branch. Not on Google Play. Unit tests and emulator screen tests pass (5 languages, double text size, tablet, sideways). Impeccable native audit: 15/20, after fixes 18/20 (own scoring; no screen reader or real phone).
- **Google Play video**: `android/store/video/`, 45 seconds, captions and music without a voice. Not on YouTube.

## Decisions (Martin)
| Date | Decision |
|---|---|
| 1 Jan 2027 | This is the phrase book to take to Google Play. |
| 1 Jan 2027 | OpenAI only, optional, with the user's own key; no DeepL. Google is the fallback and the default. |
| 1 Jan 2027 | Web version first, so that it can be reviewed; then native Android. |
| 1 Jan 2027 | Start the Android version, app ID `uk.newbroman.phrasemaster` (permanent from the first upload to Google Play). |
| 1 Jan 2027 | The app also needs a video. |
| 1 Jan 2027 | The explanations are translated too: 12 languages, `android/tools/booktext.py`. |

## Defaults chosen by the lead, Martin to confirm
- Under Polish menus the phrases are explained in English. "Say it like" is spelled for the reader's own language (Martin, 1 Jan 2027: "make the phonetics for the other languages"): worked out by `core/Respell.kt` (sounds, stress) and `core/Spelling.kt` (one table per language; Japanese in kana, Chinese in pinyin style). Polish menus keep the English spelling.
- Without an OpenAI key (or when it fails), translation opens Google Translate with the text filled in. No translation library inside the app.
- Supporter tiers £1.99, £4.99, £9.99, unlocking nothing (`supporter_small`, `supporter_medium`, `supporter_large`).
- Video: 45 seconds, captions and music, no spoken voice.
- Icon: a green road-sign board with the letter ą. No state eagle.

## Before Google Play
- Martin: privacy wording (`android/store/privacy.html`, draft), Data safety answers, a yes for each release.
- Signing key and test-build key as repository secrets; release pipeline (BASELINE item 8); store listing in the app's languages.
- A try on a real phone: sound, microphone, a real OpenAI key, a screen reader.
- No native speaker of Polish has read the phrases. The translations (menus, and since 0.2.0 meanings, notes and dialogues) are Claude's, unchecked by native speakers.

## Dates to watch
- 16 March 2027: the A4 Katowice to Kraków becomes free for cars; change the note on phrase 8-32.

# The Android app

Native Kotlin and Jetpack Compose, `uk.newbroman.phrasemaster`. Builds on GitHub (`.github/workflows/android.yml`).

- **Phrases** come from the files in the repository root through `python3 ../book/build.py`, which writes `app/src/main/assets/book.json`. Never edit that file.
- **Rules shared with the web version** (search, sound spellings, speech marking) are in `core/`, plain Kotlin. `ParityTest` compares them with the web app's own answers, written by `node tools/parity.js`. After changing `book/src/app.js` or the phrases, run both commands.
- **Menus**: English is `res/values/strings.xml`; the other 13 languages are in `tools/i18n/strings.json`. After changing English: `python3 tools/i18n.py sync`, translate the emptied entries, `python3 tools/i18n.py build`.
- **Explanations** (meanings, notes, sections, dialogues): English in `assets/book.json`; 12 other languages in `tools/i18n/book/<lang>.tsv`. After changing English: `python3 tools/booktext.py status` lists what is out of date; `split` and `merge` handle the translations, `build` writes `assets/book-<lang>.json`. Polish menus use the English.
- **Icons**: `python3 tools/icons.py` turns the web version's Lucide icons into drawables.
- **Pictures of the screens**: run the workflow with `pictures`, or put `[pictures]` in a commit message. They are printed in the log in pieces.
- Overpass (`res/font`) is under the SIL Open Font License, `store/OFL-Overpass.txt`.

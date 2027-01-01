# Phrase book web app (preview)

A phrase-book-first version of Polish Phrase Master, made for review before a native Android version is written. The live page in the repo root is unchanged by it.

- `index.html`: the finished app in one file. Open it in any browser. Built, so don't edit it by hand.
- `src/`: styles, script, page shell, icons (Lucide, ISC) and lettering (Overpass, Open Font License).
- `build.py`: `python3 book/build.py` rebuilds `index.html` from `src/`, the `phrases_*.json` files and `dialogues.json`. It also holds the list that sorts phrase categories into situations, and stops if a category is in none.

`python3 book/build.py --review DIR` also writes the app as small text files, for a reviewer that can't take the whole page.

OpenAI is optional and uses the reader's own key (models `gpt-6-luna` and `gpt-transcribe`). With no key, or when it fails, the browser's Google speech recognition and translator are used.

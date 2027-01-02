# Google Play: Polish Phrase Master

Martin, 1 January 2027, after trying 0.3.0 on a phone: "it works please publish". Version 1.0.0 (code 4) is for the first release.
App ID `uk.newbroman.phrasemaster`, free, default language en-GB, app (not game), category Education, contact hollingham.apps@gmail.com, all countries.

## Order
All done on 2 January 2027. The next versions: Release on internal, then promote to production with status completed.

1. Repository secrets: `UPLOAD_KEYSTORE_B64`, `UPLOAD_KEYSTORE_PASS`, `PLAY_SERVICE_ACCOUNT_JSON`. Keys: L14 `~/keys/phrasemaster/`. Martin.
2. Merge pull requests 1 and 3: GitHub only offers the release workflows, and Pages only shows `privacy.html`, from `main`.
3. Create the app in the Play Console; give the release account access; tick the shared internal tester list.
4. Actions > Release: track internal, kind release (status draft until Play has accepted a first release). Then Store listing, and Supporter products with "apply".
5. The forms below. Martin makes the declarations.
6. Try 1.0.0 from Play on a phone: it is the first shrunk build on a real phone, and the only one that shows Feedback and supporter payments.
7. Promote internal to production, and send for review.

## Form answers (approved by Martin 2 January 2027, saved in the Play Console)
| Form | Answer |
|---|---|
| Privacy policy | https://newbroman.github.io/Polish_survival_phrases/privacy.html |
| Ads | No |
| App access | Everything is available without special access. No accounts; the OpenAI key is the person's own and optional, and the payments unlock nothing |
| Content rating | All other app types. Digital purchases: yes, none by chance. Mild mentions of alcohol ("One beer, please"). Mentions of medicines, rarely (pharmacy phrases; added by the lead). Online content: yes, because the optional OpenAI translation is generated text; nothing harmful in it. Educational: yes. No to offensive language, violence, sex, gambling, chat between users, location. Result: PEGI 3, Everyone, all ages |
| Target audience | 13 to 15, 16 to 17, 18 and over; not aimed at children |
| Data safety: voice | Voice or sound recordings: collected, not shared, optional, app functionality. (Say it: the phone's speech service, or OpenAI with the person's key) |
| Data safety: text | Other user-generated content: collected, not shared, optional, app functionality. (Text the person asks OpenAI to translate) |
| Data safety: man or woman | Other personal info: collected, not shared, optional, app functionality. (Sent with that text, for the right Polish form) |
| Data safety: rest | Encrypted in transit: yes. No accounts |
| Trader status | Yes (declared by Martin) |
| Advertising ID, government, financial, health | No, none |

## Store page
`android/tools/store_text.py` writes the texts (12 languages; Play has no Welsh and one Norwegian) and the release notes; `android/tools/store_pictures.py SHOTS` makes the pictures from a `[film]` run.
The video needs to be on YouTube first, and that needs Martin's yes.

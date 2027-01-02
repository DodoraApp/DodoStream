# Languages

DodoStream speaks the language of the device from the first start. Whoever wants another one picks it in the profile. How to translate is in [CONTRIBUTING.md](../../CONTRIBUTING.md#translating-the-app).

| Group          | Languages                                                                                                                                                                                  | What it needs besides the texts                                                                                                             |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------- |
| In the app     | English, German, Portuguese (Brazil), Portuguese (Portugal), Spanish, French, Italian, Dutch, Polish, Turkish, Romanian, Czech, Hungarian, Swedish, Danish, Norwegian, Finnish, Indonesian | Nothing. Corrections by native speakers are welcome.                                                                                        |
| Another script | Russian, Ukrainian, Greek, Vietnamese, Hindi, Japanese, Korean, Chinese                                                                                                                    | A font. Outfit has none of these scripts, Poppins only Hindi. Decide between the font of the device and one of our own; watch the app size. |
| Right to left  | Arabic, Hebrew                                                                                                                                                                             | A mirrored layout: rail, focus, hero, player and gestures. Work of its own.                                                                 |

A language of the last two groups comes in when somebody contributes it and looks after it. The font or the mirrored layout is then prepared together.

## Rules

- Everything is translated from English. Product names stay as they are.
- Plurals follow the rules of the language; Polish, Czech and Romanian have more than two forms.
- Portuguese comes twice: `values-pt` is that of Portugal, `values-pt-rBR` that of Brazil. Every other Portuguese region gets the texts of Portugal. The `pt` that versions with one Portuguese stored in a profile is read as Brazilian when the first Portuguese of the device is that of Brazil, and as European otherwise.
- Our 18 languages have every text. A language from the community may lack some, so that it never blocks a new feature; it shows English there.
- `StringResourcesTest` checks placeholders, plural forms and missing texts. `LanguagesFitTest` goes through the narrowest places in every language on TV and phone: no text is cut off that is whole in English.

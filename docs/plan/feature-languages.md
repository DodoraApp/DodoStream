# Feature: more languages

**Status:** planned, part of 1.0.0. One of the last things before the release, once the texts of all features are final. The languages are a selling point in the release material.

## Goal

DodoStream speaks the language of the device from the first start. Whoever wants another one picks it in the profile or in the settings.

## Languages

The app has English, German and Portuguese: 559 texts, about 1,650 English words. Group 1 comes with 1.0.0, which makes 17 languages. All others are up to the community.

| Group | Languages                                                                                                                     | What it needs besides the texts                                                                                                             |
| ----- | ----------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| 1     | Spanish, French, Italian, Dutch, Polish, Turkish, Romanian, Czech, Hungarian, Swedish, Danish, Norwegian, Finnish, Indonesian | Nothing known. Checked in Outfit and Poppins: the special letters of Spanish, French, Polish, Czech, Turkish and Romanian exist.            |
| 2     | Russian, Ukrainian, Greek, Vietnamese, Hindi, Japanese, Korean, Chinese                                                       | A font. Outfit has none of these scripts, Poppins only Hindi. Decide between the font of the device and one of our own; watch the app size. |
| 3     | Arabic, Hebrew                                                                                                                | A mirrored layout: rail, focus, hero, player and gestures. Work of its own.                                                                 |

A language of group 2 or 3 comes in when somebody contributes it and looks after it. We do not translate it ourselves; the font or the mirrored layout is then prepared together.

## How

- The settings get a picker for the **app language** of their own, "Language" beside Profile, so nobody has to open a profile to change the language of the app.
- Spanish starts from [PR 213](https://github.com/DodoraApp/DodoStream/pull/213), with credit to the contributor.
- Everything is translated from English, with a short word list for each language first: add-on, stream, profile, My List, Continue Watching. Product names stay as they are.
- Plurals follow the rules of the language; Polish, Czech and Romanian have more than two forms.
- Native speakers check the texts during 0.99. The release says that corrections are welcome and where to send them.
- `CONTRIBUTING.md` explains how to add and look after a language: files, word list, plurals, how to check it. A language with missing texts shows English there.

## Proof

- [ ] `StringResourcesTest` covers every language: same placeholders and the right plural forms. Our 17 languages also have every key; a community language may lack some, so that it never blocks a new feature.
- [ ] Screenshots of the narrowest places (rail, buttons, player, settings) in the languages with the longest words, on TV and phone.
- [ ] The language list in the profile stays easy to use on a TV with this many entries.
- [ ] Seen live in at least two of the new languages.

## Marketing

README, release notes of 1.0.0 and the announcement name the number of languages, with screenshots in several of them. Only languages whose texts are complete count.

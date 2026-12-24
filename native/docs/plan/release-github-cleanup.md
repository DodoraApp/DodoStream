# Release: GitHub cleanup

**Status:** first round done on 2026-12-24, with the maintainer's approval. The second round waits for a public beta.

**Done when:** every open issue and PR is closed with a reason or belongs to a milestone or to the [roadmap](../roadmap.md), and no open milestone describes only the RN app.

It happens before the release, so that the new app starts with a list that is true for it. What happens to DodoStream itself after publishing is in [farewell to the old app](release-cutover.md#farewell-to-the-old-app).

## Steps

- [x] Milestone `1.0.0` created; `1.0.0 - stable` and `1.1.0` closed. Label `later` marks what is on the roadmap.
- [x] First round: 7 issues and 7 PRs closed with a short comment, the other 21 issues sorted.
- [ ] Second round, once a beta is public: close what was checked in it. Until then the reports against the RN app stay open without a comment.
- [ ] #213 is closed once its Spanish texts are in Next.
- [ ] After the last feature milestone, check again: an issue counts as solved only once it was checked in a release build.

## Issues

State on 2026-12-24, read from the code and plans of Next, not yet checked on a device.

| Issues               | About                                                     | Decision                                                                                              |
| -------------------- | --------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| #34, #87, #195       | Search history, unconfigured add-ons, player lists        | Built. Close after the check in the beta.                                                             |
| #116, #135           | Auto play does not try the next stream                    | Built as the order of attempts. Close after the check in the beta.                                    |
| #170                 | Filters for My List and History                           | Built; My List has no "Completed" filter. Close after the check in the beta.                          |
| #32                  | Catalog selection and order                               | Built for Home. The web UI part belongs to Remote control; catalogs in Search stay open. Close.       |
| #14, #16, #56        | Live TV, self-hosted add-on, white screen without streams | Stay open in milestone `1.0.0`; check in the beta.                                                    |
| #75, #130            | Episodes missing with some metadata add-ons               | Stay open in milestone `1.0.0`; check with several metadata add-ons.                                  |
| #46                  | Test different stream sources                             | Part of the [release proof](release-parity-beta.md). Move to the Next milestone.                      |
| #111                 | README and screenshots                                    | Release material of the [cutover](release-cutover.md). Move to the Next milestone, keep its comments. |
| #30, #33, #113, #129 | Discover, trailers, TMDB metadata, ASS subtitles          | On the roadmap: label `later`.                                                                        |
| #127                 | MPV parity in the RN app                                  | Close: obsolete. A second engine is on the roadmap.                                                   |
| #37                  | Check stream availability                                 | Close as not planned: it costs other people's servers requests, and Next tries the next stream.       |
| #196                 | Create issues from `IDEAS.md`                             | Close: the roadmap replaces `IDEAS.md`. The ideas it lacked are listed there without a date.          |
| #22, #79, #148       | External player                                           | On the roadmap: #22 gets `later`. Close #79 and #148 as duplicates of #22.                            |
| #29, #140            | Backup, more intro sources                                | On the roadmap: label `later`.                                                                        |
| #52, #128            | Movies and series navigation, Home tabs                   | Close as not planned.                                                                                 |

## Pull requests

| PRs        | About                                                | Decision                                                                             |
| ---------- | ---------------------------------------------------- | ------------------------------------------------------------------------------------ |
| #138       | Strip debug logs (RN, own WIP)                       | Close.                                                                               |
| #159, #160 | Drafts: APK update and auto play retry               | Close: Next covers both (update is prioritized).                                     |
| #107       | Poster animation on the RN main page                 | Close with thanks.                                                                   |
| #209–#211  | Downloads, stream filters, popup menus (contributor) | Close with thanks: Next covers them.                                                 |
| #213       | Spanish translation (contributor)                    | Moves into Next before 1.0.0, with credit to the contributor. Stays open until then. |

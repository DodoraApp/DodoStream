# Releases

One release has one file for every device: `DodoStream-<version>-universal.apk`, under the tag `v<version>`. The app finds it on GitHub and offers it as an update.

## How a release is made

1. **Changes land on `main`** by pull requests. Their titles follow Conventional Commits: `fix` raises the patch version, `feat` the minor one, `feat!` before 1.0 the minor and later the major one. Other types raise nothing.
2. **The release pull request** is kept up to date by [release-please](https://github.com/googleapis/release-please). It changes `version.properties` and lists what is new. For another version, a commit on `main` gets the footer `Release-As: 1.0.0`.
3. **What's New in the app** is written with each feature: a pull request that brings something people notice adds it to the entry of the next minor version in `AllNews` (`shared/.../feature/about/News.kt`), with its texts in every language. The most important comes first: that order also decides the title and the order of the release notes. An entry shows only from its version on. The release pull request stays red until its minor or major version has an entry. Before merging it, compare the entry with the list under "New": what is missing there, and does everything in the entry really ship?
4. **Merging it is the release.** The [workflow](../.github/workflows/release.yml) creates the tag and a **draft**, runs the full gate, builds with the release key, compares app ID, version and fingerprint of the signature, and adds the file.
5. **The notes are drafted** by [`release-notes.mjs`](../scripts/release-notes.mjs) at the same time. For a minor or major version a language model writes them from that entry and the pull requests since the last published version, after the rules in [`release-notes-prompt.md`](../scripts/release-notes-prompt.md); contributors, help and the file are added by the script. A patch gets the plain list of its changes.
6. **A person publishes it, also a patch.** Read the notes, compare them with the pull requests, correct them and press "Publish release". Only then the installed apps offer it, and Discord hears about a minor or major version.

If the notes cannot be written, the job "Notes" is red and the draft has the plain list. Run that job again, or write them by hand; running it again replaces what the draft says. `node scripts/release-notes.mjs v1.3.0 --preview` shows the notes of the next version before its release and changes nothing.

If the build fails, the draft stays without a file and nobody sees it. Run the failed jobs again.

A bad release is answered with a higher version, because Android does not install a lower one.

## Files for testers

Start the workflow "Release" by hand. It builds and checks the signed file and keeps it with the run for 14 days, without a tag or a release.

There are no prereleases: an installation below 1.0 would be offered them.

## Test APKs of pull requests

Every pull request and every push to `main` builds the `e2e` APK as "DodoStream (Test)" and keeps it with the run for 14 days; a pull request from a branch of this repository gets a comment with the link. It has no client IDs for Trakt and Simkl.

It is signed with a test key of its own, never with the release key, so the files of two runs install over each other. A pull request from a fork gets no secrets and has a debug key of its run: uninstall before installing. A local debug build has the same app ID and another signature, so one of the two has to be uninstalled first.

## Old names

Versions up to 0.12 look for `DodoStream-<version>-production-<abi>.apk`, on a TV `…-production_tv-<abi>.apk`. So every version up to 1.2 carries the same file under these eight names too, and its notes begin with what moves along. Whoever updates later gets the page of the release and installs it by hand once.

## What the repository needs

| Setting                                                                                                                           | Content                                                                                                                               |
| --------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| Environment `release`, limited to `main`                                                                                          | Secrets `DODO_KEYSTORE_BASE64`, `DODO_KEYSTORE_PASSWORD`, `DODO_KEY_ALIAS`, `DODO_KEY_PASSWORD`, `TRAKT_CLIENT_ID`, `SIMKL_CLIENT_ID` |
| Secrets `DODO_TEST_KEYSTORE_BASE64`, `DODO_TEST_KEYSTORE_PASSWORD`, `DODO_TEST_KEYSTORE_ALIAS`, `DODO_TEST_KEYSTORE_KEY_PASSWORD` | The test key for the APKs of pull requests                                                                                            |
| Secret `RELEASE_PAT`                                                                                                              | A fine-grained token for this repository only: contents, issues and pull requests, read and write                                     |
| Secret `PICTURES_PAT`                                                                                                             | A fine-grained token for this repository only: contents and pull requests, read and write, for new screenshots                        |
| Secret `DISCORD_WEBHOOK_URL`                                                                                                      | The channel for releases                                                                                                              |
| Secret `RELEASE_NOTES_API_KEY`                                                                                                    | The key for the language model that drafts the notes                                                                                  |
| Variables `RELEASE_NOTES_API_URL`, `RELEASE_NOTES_MODEL`                                                                          | An endpoint that speaks the chat completions of OpenAI, such as `https://openrouter.ai/api/v1`, and the name of the model there       |
| Ruleset for `main`                                                                                                                | Requires the check `CI`, allows auto-merge                                                                                            |

## Dependencies

[Renovate](../renovate.json) proposes updates once a week, GitHub Actions once a month, five days after they were published. Kotlin, AGP, Gradle and Compose come together, the format tools together, Media3 on its own. Player, Compose and Kotlin always need a look on a device. A patch with a green CI merges itself, but never one of Kotlin, AGP, Gradle, Compose or Media3. A new major of Java or Node is raised by hand, in `.tool-versions` and, for Java, as `jdk` in the version catalog. Security alerts stay with GitHub.

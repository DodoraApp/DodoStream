# Releases

One release has one file for every device: `DodoStream-<version>-universal.apk`, under the tag `v<version>`. The app finds it on GitHub and offers it as an update.

## How a release is made

1. **Changes land on `main`** by pull requests. Their titles follow Conventional Commits: `fix` raises the patch version, `feat` the minor one, `feat!` before 1.0 the minor and later the major one. Other types raise nothing.
2. **The release pull request** is kept up to date by [release-please](https://github.com/googleapis/release-please). It changes `version.properties` and lists what is new. For another version, a commit on `main` gets the footer `Release-As: 1.0.0`.
3. **Merging it is the release.** The [workflow](../.github/workflows/release.yml) creates the tag and a **draft**, runs the full gate, builds with the release key, compares app ID, version and fingerprint of the signature, and adds the file.
4. **A patch is then published by itself.** A minor or major version stays a draft until a maintainer has written its notes for users and presses "Publish release". Only then the installed apps offer it, and Discord hears about it.

If the build fails, the draft stays without a file and nobody sees it. Run the failed jobs again.

A bad release is answered with a higher version, because Android does not install a lower one.

## Files for testers

Start the workflow "Release" by hand. It builds and checks the signed file and keeps it with the run for 14 days, without a tag or a release.

There are no prereleases: an installation below 1.0 would be offered them.

## Old names

Versions up to 0.12 look for `DodoStream-<version>-production-<abi>.apk`, on a TV `…-production_tv-<abi>.apk`. So every version up to 1.2 carries the same file under these eight names too, and its notes begin with what moves along: the workflow adds that to a patch, a person to the notes of 1.1.0 and 1.2.0. Whoever updates later gets the page of the release and installs it by hand once.

## What the repository needs

| Setting                                  | Content                                                                                                                               |
| ---------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| Environment `release`, limited to `main` | Secrets `DODO_KEYSTORE_BASE64`, `DODO_KEYSTORE_PASSWORD`, `DODO_KEY_ALIAS`, `DODO_KEY_PASSWORD`, `TRAKT_CLIENT_ID`, `SIMKL_CLIENT_ID` |
| Secret `RELEASE_PAT`                     | A fine-grained token for this repository only: contents, issues and pull requests, read and write                                     |
| Secret `DISCORD_WEBHOOK_URL`             | The channel for releases                                                                                                              |
| Ruleset for `main`                       | Requires the check `CI`                                                                                                               |

## Dependencies

[Renovate](../renovate.json) proposes updates once a week, GitHub Actions once a month, five days after they were published. Kotlin, AGP, Gradle and Compose come together, the format tools together, Media3 on its own. Player, Compose and Kotlin always need a look on a device. A new major of Java or Node is raised by hand, in `.tool-versions` and, for Java, as `jdk` in the version catalog. Security alerts stay with GitHub.

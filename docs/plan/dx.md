# Developer experience: pull requests, CI, contributions and local work

CI takes about five minutes, actions are pinned and checked by zizmor, pull request titles are checked and releases are automated. Missing are: trying a pull request without building it, contributing without a Mac or a prepared machine, and pinned tool versions.

Five independent pull requests, in this order.

## 1. Pinned versions, Renovate instead of Dependabot (`chore`)

Dependabot cannot update `.tool-versions` or the Docker digests outside of its ecosystems. Renovate can.

- A new `.tool-versions` with Java (Temurin 21) and Node 22. pnpm stays in `package.json#packageManager`.
- `ci.yml` and `release.yml` read `java-version-file` and `node-version-file`. `verify-conventions.mjs` checks that `.tool-versions` and `jdk` in the version catalog agree.
- `renovate.json` replaces `.github/dependabot.yml` with the same rules: the groups (Kotlin toolchain, format tooling, Media3, tooling, actions), the upper limits (AGP, Gradle, Compose rules, TypeScript, no new major of `@types/node`), five days of waiting and the prefix `chore(deps)`.
- A custom manager for the digests of actionlint and zizmor in `package.json` and `security.yaml`.
- Automerge for patch updates with a green CI, but never for Kotlin, AGP, Gradle, Compose, Media3 or a major. It is turned on only after step 2, because CI does not build with R8 yet.
- The title check skips `renovate[bot]` instead of `dependabot[bot]`. Update [releases](../releases.md).
- GitHub's security alerts and the job that reports the dependencies stay.

## 2. A test APK for every pull request

- A job in `ci.yml`, parallel to the others, builds `:androidApp:assembleE2e` and keeps the universal APK. The job `ci` needs it, so an R8 failure stops the pull request.
- R8 takes about four minutes in the release workflow and the tests about five, so a pull request should hardly take longer. Measure it in the first run.
- A fixed test key: `e2e` is signed with `DODO_TEST_KEYSTORE_*` where set, otherwise with the debug key as today. Never the release key.
- Pull requests from forks get no secret, so their APK needs an uninstall first. The job summary says so.
- A comment with the download link only for branches of this repository. A download needs a GitHub login.
- No Trakt or Simkl client IDs. A local debug build has the same app ID and another signature: document that.

## 3. Screenshots: the same workflow, help from CI

The images are a gate against unintended changes and the place to look at new screens, so CI never accepts a new image by itself.

- Unchanged: macOS is the reference. Record locally, look at the images, commit them with the code. CI compares.
- When a comparison fails in a pull request, CI keeps the expected image, the current one and the difference. `Screenshots.kt` writes only the current one today.
- A macOS job then records the images and keeps them as an artifact, for contributors without a Mac. It may only read; a person looks at the images and commits them.
- The pictures of the README: a macOS workflow runs the steps of [media/README.md](../../media/README.md) when a push to `main` changes the reference images. If the pictures differ, it opens or updates one pull request, `docs: refresh the pictures`.
- Update `CONTRIBUTING.md`.

## 4. An overview of the languages

No translation platform: new texts come in all languages anyway, what is left are corrections.

- A table of the languages in `README.md`, each with a link to the GitHub editor of its `strings.xml`. GitHub creates the fork and the pull request.
- No percentages: `StringResourcesTest` requires complete languages, so every one would show 100 %.
- `verify-conventions.mjs` checks that every `values-*` folder is in the table.

## 5. Setup, care and local work

- `pnpm check:setup` (`scripts/check-setup.mjs`, with a test) checks JDK, Android SDK, Node, pnpm and ffmpeg and says what is missing. `pnpm doctor` is taken by pnpm itself.
- `.devcontainer/` with Java 21, Node 22 and the Android command line tools: enough to build and to run the desktop tests, without an emulator.
- Shared run configurations in `.run/`: test add-ons, desktop tests, recording screenshots, the `e2e` build.
- A `pre-push` hook with `spotlessCheck` and `pnpm verify --only conventions`.
- The feature request becomes a form (`bug_report.yml` stays, the app fills it in), the issue chooser links to Discord, `actions/labeler` labels by path and the pull request template names the test APK. Labelling forks needs `pull_request_target`, without a checkout and with a reasoned exception for zizmor.
- Proposals for "good first issues"; an issue is created only after the maintainer agrees.

## For the maintainer

- Install the Renovate app for the repository and check that the ruleset allows automerge (step 1).
- Add the test key as secrets (step 2).
- Add a token for the pull request with the pictures as a secret (step 3).

## Verification

- Every pull request: `pnpm verify`, and `pnpm verify:workflows` when a workflow changes.
- Step 1: the Renovate dashboard lists every ecosystem, `.tool-versions` and both digests, and the limits hold.
- Step 2: the APKs of two runs install over each other on a device.
- Step 3: recording `main` on the macOS runner changes no image; a text moved on purpose gives the three images as an artifact.
- Step 4: the links of the rendered README open.
- Step 5: `check:setup` reports a missing ffmpeg; the devcontainer runs `./gradlew dodoVerify`.

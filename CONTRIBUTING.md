# Contributing to DodoStream

Thanks for taking the time to contribute.

## Ways to help

- Report bugs, with steps, device and version
- Request features: explain the problem and how it should feel
- Translate the app or correct a translation
- Improve the documentation
- Submit pull requests; small, focused ones are the easiest to review

DodoStream is opinionated: it should just work, without many settings. Please read the [product principles](docs/product-principles.md) before you plan a larger feature, and talk to us in an issue first.

## Development setup

You need:

- JDK 21
- The Android SDK. Android Studio brings it; otherwise set `ANDROID_HOME`, or `sdk.dir` in `local.properties`
- Node.js 22 and [pnpm](https://pnpm.io) for the commit hooks, the test add-ons and the checks
- `ffmpeg`, only to play the clips of the test add-ons

```bash
pnpm install
```

```bash
pnpm check:setup
```

The second says what is missing. Without these tools installed, open the folder in the [dev container](.devcontainer/devcontainer.json): it can build and run the desktop tests, but has no emulator. Building it accepts the licences of the Android SDK.

```bash
./gradlew :androidApp:assembleDebug
```

The APK is `androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk`. It has an app ID of its own, so it stands beside an installed release. Or open the folder in Android Studio and run `androidApp`.

**Trying a pull request** needs no build: its run has a test APK, "DodoStream (Test)", linked in a comment or in the summary of the run. A debug build of your own has the same app ID and another signature, so uninstall one before you install the other.

**Content to test with:** `pnpm test-addons normal` starts local add-ons with an invented catalog, invented artwork and clips made by code, and prints their install links. See [packages/test-addons](packages/test-addons/README.md). Please use them for screenshots as well, never real titles or posters.

**Trakt and Simkl** need client IDs of your own. Without them a build does not offer the services. Put them into a file `.env` in this folder, which Git ignores:

```properties
TRAKT_CLIENT_ID=…
SIMKL_CLIENT_ID=…
```

## Where things are

| Folder              | Contents                                                                                                                 |
| ------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| `androidApp`        | Android entry point, player, downloads, notifications                                                                    |
| `shared`            | Pages, navigation and the app itself                                                                                     |
| `core/designsystem` | Theme, components, strings, fonts                                                                                        |
| `core/data`         | Add-ons, database, sync                                                                                                  |
| `core/model`        | Types and rules without a platform                                                                                       |
| `packages`          | Test add-ons (TypeScript)                                                                                                |
| `docs`              | [Blueprint](docs/architecture/blueprint.md), [data architecture](docs/architecture/data-architecture.md), roadmap, plans |

## Rules

[AGENTS.md](AGENTS.md#rules) has all of them; they count for people too. The most important ones:

- Shared code goes into `commonMain`. Android-only code stays in `androidApp`.
- Pages use the components, colors and sizes of the design system. `pnpm verify --only conventions` finds literals.
- Everything must work with a remote: every page has a clear focus.
- The app never handles peer-to-peer: no torrent engine, no magnet links. Such streams are refused with a reason; never add playback for them.
- No text in code, see below.
- Compiler and lint warnings are errors.
- Keep changes small and leave out unrelated refactoring.

## Checks

```bash
./gradlew :core:data:desktopTest --tests '*LegacyTakeoverTest*'
```

```bash
pnpm verify
```

The first runs one test class, the second everything that needs no device. `./gradlew spotlessApply` formats Kotlin; a commit hook does it too, and before a push a hook checks the format and the repository rules. Android Studio offers the test add-ons, the desktop tests, recording the screenshots and the release-like APK as run configurations.

Some tests compare screenshots. After an intended change record them again, look at every changed image, and commit them:

```bash
./gradlew :shared:desktopTest -Pdodo.recordScreenshots=true
```

This works only on macOS, because other systems draw letters a little differently. A failed comparison leaves the current image in `shared/build/screenshots`, with the expected one and the difference beside it.

Without a Mac, leave the images as they are and open the pull request. When a comparison fails there, the run keeps those three images in `reports-tests`, and records new ones on macOS into the artifact `screenshots`. Unpack it at the root of your branch, look at every image, and commit them. CI never accepts an image by itself.

## Translating the app

The texts are in `core/designsystem/src/commonMain/composeResources/`: English in `values/strings.xml`, every other language in its own `values-<code>` directory (German, Portuguese, Spanish, French, Italian, Dutch, Polish, Turkish, Romanian, Czech, Hungarian, Swedish, Danish, Norwegian, Finnish and Indonesian).

To correct a text, change it there and open a pull request. To add a language, please open an issue first, so that nobody does it twice, and then:

1. Copy `values/strings.xml` to `values-<code>/strings.xml`, for example `values-es`.
2. Translate the texts, not the names. Keep placeholders such as `%1$s`.
3. Give every `<plurals>` the forms your language has, for example `one`, `few`, `many` and `other` in Polish.
4. Leave product names as they are: DodoStream, Trakt, Simkl. "My List" and "Continue Watching" are translated.
5. Keep it short: buttons and menus have little room, above all on a phone.
6. Run `./gradlew :core:designsystem:desktopTest --tests '*StringResourcesTest*'`.

Languages with an alphabet the fonts lack (such as Greek, Cyrillic or Japanese) or written from right to left need some preparation in the app; we do that together with you. See [languages](docs/architecture/languages.md).

## Submitting changes

1. Fork the repository and create a branch.
2. Make a focused change, with a test where a test can observe it.
3. Run `pnpm verify`.
4. Open a pull request that says what changed, why, and how you tested it. Add a screenshot if it can be seen.

The title follows [Conventional Commits](https://www.conventionalcommits.org), such as `feat: remember the subtitle size` or `fix: keep the focus after deleting an entry`. It becomes a line in the release notes.

Your contribution is licensed like the rest of DodoStream: under the [GPL 3.0 only](LICENSE), with the [exception for app stores](APP-STORE-EXCEPTION.md). By opening a pull request you agree to this, and confirm that you have the right to contribute the code under these terms. You keep the copyright to your work.

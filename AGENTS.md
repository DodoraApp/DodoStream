# DodoStream agent guide

DodoStream is a media hub for Android TV, phones and tablets, written in Kotlin with Compose Multiplatform. This file is the durable guidance for coding agents; [CONTRIBUTING.md](CONTRIBUTING.md) is the one for people.

## Start here

- **Product principle:** DodoStream is opinionated and just works with sensible defaults; it is not maximally configurable. Check every feature against the [product principles](docs/product-principles.md).
- The [blueprint](docs/architecture/blueprint.md) and the [data architecture](docs/architecture/data-architecture.md) are binding. Where a change departs from them, change the document in the same commit.
- The plan of a larger feature is in `docs/plan/` until it is finished, ideas for later in the [roadmap](docs/roadmap.md). A new idea goes to the roadmap, not into the code.
- All content in this repository is public. Sample titles, artwork and add-ons are our own inventions. Names of others appear only where the app works with them, and in credits that are owed.
- **Nothing here refers to piracy:** no name of a service, add-on, indexer or site that stands for it, and no short ID of one — not in code, tests, docs, file names, branches, commits, issues or pull requests. Write what a field means and invent the example. `scripts/blocked-names.mjs` checks files, commits and pull requests against a list of hashes; add a missing name there as a hash.

## Checkout and permission boundary

- **Always work in a worktree** of your own (`git worktree add <path> -b <branch>`), never in the main checkout and never in the worktree of another session: a shared checkout lets one session commit, revert or overwrite the uncommitted work of another. Stay inside your worktree for the whole task.
- Several sessions may share a checkout. Leave open changes and processes that are not yours alone, and stage only your own files.
- Every change of the interface or of what the user can do needs a live check through the `agent-device` MCP server; tests supplement it but do not replace it.
- Use `agent-device` only through its MCP server: no direct CLI calls, no raw `adb`, no other tool that boots or drives an emulator. Keep one named session per checkout and release it after the check.
- If no session is active, or another agent uses the target, ask the user before acquiring, booting or reusing a device.
- Never claim a command, device observation, CI result or screenshot that was not actually run or observed.
- `github` is the read-only GitHub MCP server, `github-write` the one that can write. Never write (labels, comments, issues, pull requests), push or merge without the user's explicit approval of exactly that action. Both servers read `GITHUB_MCP_PAT`; if it is unset, tell the user.
- Never commit a key, a token or `test-accounts.local.json`.

## Modules

| Module                   | Contains                                                                                                 |
| ------------------------ | -------------------------------------------------------------------------------------------------------- |
| `build-logic/convention` | Convention plugins `dodo.kmp.library`, `dodo.kmp.compose`, `dodo.android.application`, `dodo.versioning` |
| `:core:model`            | Domain and Stremio types, pure logic (no Compose)                                                        |
| `:core:data`             | Networking, persistence, platform values (`PlatformEnvironment`)                                         |
| `:core:designsystem`     | `DodoTheme`, tokens, `DodoFocusIndication`, components, generated strings, fonts                         |
| `:shared`                | Features, navigation, ViewModels, the `App()` root                                                       |
| `:androidApp`            | Android entry point and Android-only implementations (one APK for phone, tablet, and TV)                 |

KMP modules target Android and `jvm("desktop")`. The desktop target exists only so that `commonTest` runs headless and fast as `desktopTest`; there is no desktop app. The live UI is verified on an Android emulator or device through agent-device.

Beside the app, `packages/test-addons` holds local add-ons for tests (TypeScript). The page of the remote control is plain HTML, CSS and JavaScript in `core/designsystem/src/commonMain/composeResources/files/remote`: it only draws what `:shared` describes, and decides nothing itself. `scripts/` holds the repository checks.

## Rules

- Versions live only in `gradle/libs.versions.toml`; the foojay settings plugin is the one exception. Shared build policy lives in a convention plugin, and a module build file contains only what is unique to it.
- Kotlin and Android Lint warnings are errors. Fix the cause. Never add a lint baseline or a blanket suppression. A targeted `@Suppress` or `tools:ignore` needs a comment on the line above that states the reason.
- Feature code lives in `commonMain`. Media3, WorkManager, `Context` and `UiModeManager` belong only in `:androidApp`.
- UI:
  - Material 3 Expressive is the component base. `androidx.compose.material3` may be used only in `:core:designsystem` (theme, components, tests); feature code uses Dodo components. Material 2 is never used. Stock Material 3 components keep their native state layers, ripple and motion: no per-component visual hacks or stacked indications.
  - Colors and typography come from `DodoTheme`, dimensions from `DodoDimens`. Literal colors exist only in `core/designsystem/.../theme`, and dp/sp literals only in `:core:designsystem`.
  - Strings come from native Compose resources (`core/designsystem/src/commonMain/composeResources/values*/strings.xml`) and icons from Lucide (`com.composables.icons.lucide`). Add copy in every locale with matching keys, placeholders and plural forms; `StringResourcesTest` checks parity and the plural forms of each language. Never hardcode UI copy — the one exception is the dev gallery (`feature/devgallery`), whose showcase text is English on purpose and never translated.
  - Wording is plain and concrete: a button or heading names what happens ("Save changes"), never cheerleading ("Get started today") or hype (seamless, effortless, next-gen). No decorative emojis, no filler, no invented metrics or badges that repeat the headline. Empty, loading, error, disabled and permission states name the cause and the next step instead of a generic apology. Translations keep the same register: no stiff anglicisms where plain German or Portuguese fits, and long translations must still fit their button.
  - Focus visuals use stock Material 3 where available; cards and controls show an `onSurface` ring, navigation items the travelling light pill of the chrome. Custom foundation controls pass `DodoFocusIndication.outline` (floating controls) or `.inset` (full-width rows); stock controls keep their state layers and add the ring with `Modifier.dodoFocusRing`. Selection is a `primaryContainer` fill or a check, never a ring or a light fill. Focus springs in (`DodoMotion.focusIn`), fades out, and animates only while drawing or in `graphicsLayer`. Wrap scrolling screens in `ProvideFocusScrollMargin`. Every page, tab and panel sits in `DodoScreenFocus`; controls that open something and the first target take `Modifier.screenFocus(id)`, list items `rememberListFocus`, rails a `focusId`. They bring back the focused item, or its neighbour when it is gone. Every scrolling list has its own `focusRestorer()`: a restorer remembers only its direct focus child, so one on the screen alone forgets the item inside the list. Rows of cards, chips and tabs use `DodoMediaRail`, `DodoChipRow` or `DodoSegmentedControl`, which bring their own focus entry; do not add a restorer to them. The focus target of a full-width row is the whole row, never a small control at its end, because D-pad moves would skip it. A second control in a row goes into its `action` slot, beside the clickable area. Focus indications appear only after key input, so UI tests of the ring in a full screen must first request `InputMode.Keyboard`. `DodoTheme` does not replace Material 3's `LocalIndication`. Feature code never handles keys itself.
  - Messages go through `AppMessages` (one at a time, with `undo` where possible), loading, empty and failed states through `DodoLoadContent`, a missing part through `DodoNotice`. A message with buttons in a panel or sheet uses `DodoPanelContent`. Card actions open with `DodoMenuAnchor` (hold OK or long touch), actions of rows and pages with `DodoOverflowMenu`.
- Generated files are never edited by hand.
- Tests use `kotlin.test` in `commonTest` with backtick names; Compose UI tests use `androidx.compose.ui.test.v2.runComposeUiTest`.
- Prefer the solution closest to the platform with the least custom code: a Compose, Android or Kotlin API first, then a maintained library from the catalog, custom code only when neither fits.
- DodoStream never handles peer-to-peer: no BitTorrent engine, no magnet links, no torrent dependencies. `Stream.isPeerToPeer` in `:core:model` decides and the app refuses such streams; the add-on warning follows `ManifestBehaviorHints.p2p`. `pnpm verify --only conventions` guards this.
- No app-wide `isTv` or device-class flag. Layout follows the window size class; TV specifics live only in the Android integration or the design system.
- Stored data survives every update: a change of `user.db` needs a migration with a committed snapshot, see [data format](docs/architecture/data-format.md#36-migrations).
- No address of an add-on or stream, no token and no user name in logs, tests, evidence or screenshots.

## Builds

- The build type picks app ID and channel. `debug` and `e2e` (release-like with R8, signed with the key in `DODO_TEST_KEYSTORE_*` where set, otherwise with the debug key) are `app.dodora.dodostream.next`, the Dev channel with the gallery, and stand beside a released app. `e2e` with `-Pdodo.testRelease=true` is the file for tests on real devices: as a release, without the gallery and named "DodoStream (Test)". `release` is `app.dodora.dodostream`; its key comes from the environment (`DODO_KEYSTORE_FILE`, `DODO_KEYSTORE_PASSWORD`, `DODO_KEY_ALIAS`, `DODO_KEY_PASSWORD`).
- The version is in `version.properties`. The release workflow writes it; do not change it by hand. See [releases](docs/releases.md).
- Trakt and Simkl are offered only in a build with their client IDs: `TRAKT_CLIENT_ID` and `SIMKL_CLIENT_ID` in the ignored `.env`, or `-Pdodo.traktClientId` and `-Pdodo.simklClientId`, which come first.
- The first start as an update of the versions up to 0.12 takes over profiles and add-ons, see [takeover](docs/architecture/takeover.md).

## Verification ladder

Select the first level that can observe the behavior.

| Level | Command                                                                                                                           | Use for                                         |
| ----- | --------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------- |
| L0    | `./gradlew spotlessCheck <module>:compileKotlinDesktop` and `pnpm verify --only conventions`                                      | Every slice: format, compile, repository rules  |
| L1    | `./gradlew <module>:desktopTest --tests '<Class>'`                                                                                | Logic, data                                     |
| L2    | The same for Compose UI, focus graphs, app flows and screenshots; `./gradlew :androidApp:testDebugUnitTest` for Android-only code | Behavior across modules                         |
| L3    | `./gradlew dodoVerify`                                                                                                            | Before each checkpoint: tests, lint, APK        |
| L4    | An agent-device session with the debug APK                                                                                        | Real focus, D-pad, player, lifecycle, geometry  |
| L5    | `pnpm verify`                                                                                                                     | The final gate: everything that needs no device |

End-to-end tests run on the desktop target, without a device. A flow through the app extends `AppTest` (`:shared:desktopTest`): the real `App` with the real `appModule` at TV, tablet and phone size, where only network, player, connectivity and window are replaced. It answers add-on requests itself and can check how many were sent (`requests`). Android-only code gets Robolectric tests in `:androidApp`.

`assertScreenshot` compares a window with the image in `shared/src/desktopTest/screenshots/`. Add one for a page or state whose look matters, not for every step. Only the CI draws these images and compares them: never record or commit them on your machine. Locally the current images are in `shared/build/screenshots`. On a pull request the CI commits changed images to the branch, so pull, then look at every changed image and say in the pull request which changes are intended. Never raise the tolerance to get a test to pass.

The desktop proves neither the real remote, process death by Android, the on-screen keyboard, video playback nor speed on weak TVs. Those belong to L4, once at the end of each feature, with screenshots for the maintainer. A dialog, sheet or menu is its own window on Android and needs `Modifier.windowTestTags()`, or agent-device finds none of its test tags.

Features that use add-ons, Trakt or Simkl follow the [test setup](docs/test-setup.md): fixed line-ups of several add-ons, and dedicated test accounts, never a private one. The real run needs the maintainer's go-ahead each time.

Never weaken a gate to hide a failure; fix it, or record the debt explicitly. Run `pnpm verify:workflows` whenever `.github/workflows/**` changes.

## Commands

```bash
pnpm install # tools and commit hooks
pnpm check:setup # which tools are missing
pnpm pictures # draw the pictures in media/ again, on a Mac
./gradlew dodoVerify # gate of the app
./gradlew spotlessApply # format Kotlin and Gradle scripts (also a commit hook)
./gradlew :androidApp:assembleDebug # debug APKs
./gradlew :androidApp:assembleE2e # release-like APKs, signed with the test or debug key
./gradlew :core:designsystem:compileKotlinDesktop -Pdodo.composeReports=true # Compose stability reports
pnpm test-addons normal # local add-ons, see packages/test-addons/README.md
pnpm verify # everything that needs no device
```

## Commits and versions

Conventional Commits, because the release workflow reads them. A pull request is squashed, so its title counts:

- `fix` raises the patch version, `feat` the minor one. A breaking change (`feat!`) raises the minor version before 1.0 and the major one after it. Other types raise nothing.
- `feat`, `fix` and `perf` titles become lines in the release notes, so write them for users.
- A `feat` that people notice also goes into What's New, in the same pull request: a `Novelty` in the entry of the next minor version in `News.kt`, with its texts in every locale. `pnpm verify --only conventions` fails when a released minor version has no entry.
- Never write a version or a tag by hand. For a version of choice, a commit gets the footer `Release-As: 1.0.0`.
- Merging the release pull request and publishing a draft are the maintainer's decisions. See [releases](docs/releases.md).

No attribution to an AI tool in commits, squash messages or pull requests: no `Co-Authored-By` line of an agent and no "Generated with" line.

Commit only when the check for the slice is green, and include only formatting caused by the change.

## Workflows

Skills in `.agents/skills/`:

- Any non-trivial change: `slice-development`. A feature from start to finish: `feature-delivery`.
- Choosing a check: `agent-verification`. A check on a device: `android-interactive-verification`.
- A bug report: `bug-reproduction`. Prioritizing issues: `issue-triage`. Ready for review: `pr-handoff`.
- `jetpack-compose-performance`, `navigation-3` and `edge-to-edge` come from `android/skills` and are pinned in `skills-lock.json`. Update them with `npx skills update -p`, never by hand. Where one conflicts with this file, this file wins.

If the user has to step in because an agent did something wrong, find the rule, skill or gate that should have prevented it. Make small corrections with the next checkpoint and propose larger ones.

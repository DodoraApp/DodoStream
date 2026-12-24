# Native app agent guide

`native/` is the Kotlin Multiplatform and Compose Multiplatform rewrite of DodoStream. It is a greenfield native app, not a fork of the RN UI or data layer: [docs/greenfield-audit.md](docs/greenfield-audit.md) registers the RN carryovers in the current base and their disposition. Of the root [AGENTS.md](../AGENTS.md), only the cross-cutting rules apply (worktree boundary, agent-device through MCP, GitHub writes with approval, no unobserved evidence, commit discipline); its RN UI/data invariants describe the RN app. This file adds the native rules.

## Start here

- The plan overview is [docs/migration-plan.md](docs/migration-plan.md); each milestone has a file under [docs/plan/](docs/plan/). The log is [docs/implementation-log.md](docs/implementation-log.md). Read the current milestone's plan file and the log's section for that milestone before you work; where the log refines the plan, the log wins.
- **Current milestone:** the way to the first film, ordered by the maintainer on 2026-12-23: [Home](docs/plan/feature-home.md) with real catalogs → [Media details](docs/plan/feature-media-details.md) → [Stream selection](docs/plan/feature-stream-selection.md) (all built) → **[Player](docs/plan/feature-player.md)**. Library and Search follow. Of the [data foundation](docs/plan/feature-data-foundation.md) only the checks with real add-ons and on the Chromecast HD are open. M0–M3, M5 and the app shell are complete and M4 legacy migration is deferred. The [blueprint](docs/redesign/blueprint.md) and the [data architecture](docs/redesign/data-architecture.md) are binding for every feature.
- **Product principle:** DodoStream is opinionated and just works with sensible defaults; it is not maximally configurable. Check every feature against [docs/product-direction.md](docs/product-direction.md#product-principles). Ideas for later go to [docs/roadmap.md](docs/roadmap.md).
- Port approach: incremental migration from RN to Compose Multiplatform, starting from RN, adding new features and improving everything. Releases are an update of the RN app and take over its profiles and add-ons ([M4](docs/plan/m4-legacy-migration.md)). RN supplies the product reference and E2E fixture, not compatibility contracts. The design foundation, Material 3 mapping, placeholder art and strings are already native-owned; remaining RN-derived M2 screens/tags and network/data behavior are decided in M5 or the owning feature slice.
- No app-wide `isTv`/device-class flag: adapt layout with window size classes and handle focus/IME natively. Platform TV specifics belong only in Android platform integration or the design system where the framework requires them.
- Work only on the active milestone. Each milestone ends in a steering review: stop, present the evidence, and wait for the maintainer.
- After each checkpoint commit, append short factual bullets to the log: what landed, decisions and why, verification actually run, and follow-ups.
- After the base (M0–M3), features are redesigned, not ported. Follow the per-feature milestone procedure in [docs/migration-plan.md](docs/migration-plan.md): audit the RN UI and architecture, rethink UX/architecture with the maintainer (their daily-use experience is product input), write the plan in the feature milestone file, then implement. RN is a reference, never the default answer; legacy migration (M4) is deferred.
- M3's UI kit covers only high-level shared components; feature-specific components are built in the owning feature milestone after its UX is decided.

## Greenfield and migration principle

`native/` is a new app. Before adopting any RN concept (a store, hook, workaround, token, wrapper, string key, constant, or test):

1. State what it is for and what it must guarantee, or whether it exists only for user-data/E2E compatibility.
2. Choose the closest-to-native, configurable, testable, best-practice approach with the least custom code: a Compose, Android, or Kotlin API first, then a maintained library from the catalog, and custom code only when neither fits.
3. Drop the RN mechanism or value when the native platform or the redesign does not need it. Never port a workaround, wrapper, token or constant for its own sake.
4. Record the decision in the log when it differs from the plan.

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

## Rules

- Versions live only in `gradle/libs.versions.toml`; the foojay settings plugin is the one exception. Shared build policy lives in a convention plugin, and a module build file contains only what is unique to it.
- Kotlin and Android Lint warnings are errors. Fix the cause. Never add a lint baseline or a blanket suppression. A targeted `@Suppress` or `tools:ignore` needs a comment on the line above that states the reason.
- Feature code lives in `commonMain`. Media3, libVLC, WorkManager, `Context` and `UiModeManager` belong only in `:androidApp`.
- UI:
  - Material 3 Expressive is the component base (decided in M1). `androidx.compose.material3` may be used only in `:core:designsystem` (theme, components, tests); feature code uses Dodo components. Material 2 is never used. The current `DodoTheme`/token files are the native design foundation (rebuilt greenfield after M2); M3 extends and tunes them. Keep new code on Dodo components/tokens; stock Material 3 components keep their native state layers, ripple and motion: no per-component visual hacks or stacked indications.
  - Colors and typography come from `DodoTheme`, dimensions from `DodoDimens`. Literal colors exist only in `core/designsystem/.../theme`, and dp/sp literals only in `:core/designsystem`.
  - Strings come from native Compose resources (`core/designsystem/src/commonMain/composeResources/values/strings.xml`, `values-de/strings.xml`, `values-pt/strings.xml`) and icons from Lucide (`com.composables.icons.lucide`). Add copy in all three locales with matching keys/placeholders; `StringResourcesTest` checks parity. Never hardcode UI copy; there is no JSON generator.
  - Focus visuals use stock Material 3 where available; cards and controls show an `onSurface` ring, navigation items the travelling light pill of the chrome. Custom foundation controls pass `DodoFocusIndication.outline` (floating controls) or `.inset` (full-width rows); stock controls keep their state layers and add the ring with `Modifier.dodoFocusRing`. Selection is a `primaryContainer` fill or a check, never a ring or a light fill. Focus springs in (`DodoMotion.focusIn`), fades out, and animates only while drawing or in `graphicsLayer`. Wrap scrolling screens in `ProvideFocusScrollMargin`. Every page, tab and panel sits in `DodoScreenFocus`; controls that open something and the first target take `Modifier.screenFocus(id)`, list items `rememberListFocus`, rails a `focusId`. They bring back the focused item, or its neighbour when it is gone. Every scrolling list has its own `focusRestorer()`: a restorer remembers only its direct focus child, so one on the screen alone forgets the item inside the list. Rows of cards, chips and tabs use `DodoMediaRail`, `DodoChipRow` or `DodoSegmentedControl`, which bring their own focus entry; do not add a restorer to them. The focus target of a full-width row is the whole row, never a small control at its end, because D-pad moves would skip it. A second control in a row goes into its `action` slot, beside the clickable area. Focus indications appear only after key input, so UI tests of the ring in a full screen must first request `InputMode.Keyboard`. `DodoTheme` does not replace Material 3's `LocalIndication`. Feature code never handles keys itself.
  - Messages go through `AppMessages` (one at a time, with `undo` where possible), loading, empty and failed states through `DodoLoadContent`, a missing part through `DodoNotice`. A message with buttons in a panel or sheet uses `DodoPanelContent`. Card actions open with `DodoMenuAnchor` (hold OK or long touch), actions of rows and pages with `DodoOverflowMenu`.
- Generated files are never edited by hand.
- Tests use `kotlin.test` in `commonTest` with backtick names; Compose UI tests use `androidx.compose.ui.test.v2.runComposeUiTest`. The root rules for meaningful tests apply.

## Temporary harness contracts

These pieces are intentional while both apps exist (see [docs/greenfield-audit.md](docs/greenfield-audit.md)); do not treat them as design decisions:

- The build type picks app ID and channel: `debug` and `e2e` (release-like, debug-signed) are `app.dodora.dodostream.next`, the Dev channel with the gallery; `release` is DodoStream, `app.dodora.dodostream`, the ID of the RN app. It installs only over an app signed with the same key.
- `pnpm e2e:android:build -- --app native` builds the `e2e` APK. DodoStream Next has no Maestro flows. A dialog, sheet or menu is its own window on Android and needs `Modifier.windowTestTags()`, or agent-device finds none of its test tags.
- Debug signing uses the standard Android debug keystore (no committed key); `release` reads `DODO_KEY*` from the environment. Never commit a release key.
- Version comes from `native/version.properties` (currently 0.1.0), not the RN `package.json`.
- Legacy migration (M4) is deferred; do not add legacy import or persisted RN setting mappings unless that milestone is explicitly scheduled.

## Verification ladder

| Level | Command                                                                                                                           | Use for                                                       |
| ----- | --------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------- |
| L0    | `native/gradlew -p native spotlessCheck <module>:compileKotlinDesktop` and `pnpm --silent verify:agent --only native-conventions` | Every slice: format, compile, repository rules                |
| L1–L2 | `native/gradlew -p native <module>:desktopTest --tests '<Class>'`                                                                 | Logic, data, Compose UI, focus graphs, app flows, screenshots |
| L3    | `native/gradlew -p native dodoVerify`                                                                                             | Before each checkpoint: tests, lint, APK assembly             |
| L4    | agent-device session with the dev APK (see below)                                                                                 | Native focus, D-pad, player, lifecycle, geometry              |
| L6    | `pnpm verify:ci`                                                                                                                  | Final gate (includes `native`, `native-conventions`)          |

End-to-end tests run on the desktop target, without a device. A flow through the app extends `AppTest` (`:shared:desktopTest`): the real `App` with the real `appModule` at TV, tablet and phone size, where only network, player, connectivity and window are replaced. It answers add-on requests itself and can check how many were sent (`requests`). Android-only code gets Robolectric tests in `:androidApp`.

`assertScreenshot` compares a window with the reviewed image in `shared/src/desktopTest/screenshots/`. Add one for a page or state whose look matters, not for every step. After an intended change, record with `native/gradlew -p native :shared:desktopTest --tests '*AppScreenshotTest*' -Pdodo.recordScreenshots=true`, look at every changed image, then commit it. Never raise the tolerance to get a test to pass. The images come from macOS; another system may draw text differently.

The desktop proves neither the real remote, process death by Android, the on-screen keyboard, video playback nor speed on weak TVs. Those belong to L4, once at the end of each feature, with screenshots for the maintainer.

Features that use add-ons, Trakt or Simkl follow [docs/test-setup.md](docs/test-setup.md): fixed line-ups of several add-ons, and dedicated test accounts that are never a private one. The real run needs the maintainer's go-ahead each time.

L4 sequence: `native/gradlew -p native :androidApp:assembleDebug`, then through the agent-device MCP tools `boot` → `install` (`native/androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk`) → `open app.dodora.dodostream.next` → `tv_remote`/`press` → `screenshot` and `snapshot`, then `close`. Keep evidence under `native/build/evidence/`, which is ignored. Ask before booting or reusing a device when no session is active.

## Commands

```bash
native/gradlew -p native dodoVerify                         # native gate
native/gradlew -p native spotlessApply                      # format Kotlin and Gradle scripts (also runs as a pre-commit hook)
native/gradlew -p native :androidApp:assembleDebug          # dev debug APKs
native/gradlew -p native :androidApp:assembleE2e            # release-like APKs (R8), debug-signed
native/gradlew -p native :core:designsystem:compileKotlinDesktop -Pdodo.composeReports=true  # Compose stability reports in build/compose-reports
node scripts/native/verify-conventions.mjs
```

## Skills

- Repository workflow: `slice-development`, `agent-verification`, `android-interactive-verification`, `pr-handoff`.
- Official Android skills from `android/skills`, vendored with `npx skills` and pinned in `skills-lock.json`: `jetpack-compose-performance`, `navigation-3`, `edge-to-edge`. Update them with `npx skills update -p`; never edit them by hand.
- These skills target Jetpack Compose on Android. Where one conflicts with the plan or this file (Material 3 components, Hilt, baseline-profile generation), this file and the log win.

# Native migration implementation log

Running record of the native rewrite. The plan overview is [migration-plan.md](migration-plan.md), with one file per milestone under [plan/](plan/); this log records what actually landed, where it deviates from or refines the plan, and what each later milestone can rely on.

Rules for entries:

- One section per milestone, one sub-list per checkpoint commit, newest last.
- Short factual bullets: what landed, decisions and their reason, verification actually run, follow-ups.
- Never record a check that was not run. Mark skipped checks with the reason.

## M0: bootstrap

### Baseline

- Branch `feat/native-migration`, based on `origin/main` at `ce9c516` (the local `main` ref was 18 commits behind and lacked `scripts/agent-verify.mjs`).
- Plan copied verbatim into `native/docs/migration-plan.md` (Prettier-formatted only).

### M0.1 Gradle skeleton

- Versions: Kotlin 2.5.0, AGP 9.4.1, Gradle 9.8.1, Compose Multiplatform 1.13.0, Hot Reload 1.3.0. AGP 9.5.3 and Gradle 9.9.4 are newer stable releases, but Kotlin 2.5.0 fully supports only AGP 8.8.2–9.4.1 and Gradle 8.14–9.8.1 ([KMP compatibility guide](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)). Move all three together.
- SDK: `compileSdk` 37.2 (`release(37) { minorApiLevel = 2 }`; Compose 1.13 requires at least 37.1), `targetSdk` 37, `minSdk` 26. AGP downloads the platform when missing.
- JDK: toolchain 21 from the catalog `jdk` version, provisioned by the foojay settings plugin (the only version literal outside the catalog). Android bytecode targets 17.
- `compose-rules` is 0.6.10: 0.7.x targets ktlint 2 (`io.github.ktlint`), which Spotless 8.12 cannot run yet. Upgrade both together.
- ktlint `ktlint_official`; the forced multiline chain rule is off because catalog accessors are long chains.
- Build logic: plugins are `compileOnly` in `build-logic` and loaded once by the root `apply false` block (one KGP classloader).
- Kotlin warnings are errors in every module (`allWarningsAsErrors`). Android Lint runs with `warningsAsErrors` and `checkDependencies`; only the version-freshness checks are disabled, because their result changes without a code change.
- Convention split: `dodo.android.application` has SDK levels, lint, Compose, debug signing and launcher artwork (shared with the M1 prototype app). `:androidApp` owns flavors, ABI splits, release signing and the E2E properties.
- Launcher icon mipmaps and the TV banner are generated at build time from `assets/app/` (`generateLauncherResources`); no copies are committed.
- Lint requires a `LEANBACK_LAUNCHER` activity, so `MainActivity` (empty) and the window theme landed here instead of M0.4.
- E2E orientation: a manifest `screenOrientation` lock fails lint (`DiscouragedApi`; Android 16 ignores it on large screens). M0.4 locks it at runtime from `BuildConfig.E2E_ORIENTATION`.
- Release signing: `verifyReleaseSigning` runs before `preNextReleaseBuild`/`preProdReleaseBuild` and fails when any `DODO_KEY*` variable is missing. `dev` uses the Expo debug key in both build types.
- APK names (needed for M2 step 7 and M10): `androidApp-<flavor>-<abi>-<buildType>.apk`, universal `androidApp-dev-universal-release.apk`. The plan's `androidApp-<abi>-prod-release.apk` is actually `androidApp-prod-<abi>-release.apk`.
- `.prettierignore` and the ESLint `ignores` gained the native build/cache directories here (Prettier planned for M0.2; ESLint was linting Gradle's HTML test-report JavaScript) so `pnpm verify:ci` stays green at this checkpoint.
- Known warning: AGP 9.4.1 calls the deprecated `Configuration.setVisible` (fixed in AGP 9.5.0, issue 565740572), so the build cannot use `--warning-mode=fail` yet.
- Verified: `./gradlew -p native dodoVerify` green. `aapt2 dump badging` on the dev debug universal APK shows `app.dodora.dodostream.dev`, versionCode 12003 / versionName 0.12.3, minSdk 26 / targetSdk 37, label "DodoStream (Dev)", icon and banner, `LAUNCHER` and `LEANBACK_LAUNCHER`, and leanback and touchscreen not required. `apksigner` shows the dev release is signed with the Expo key (SHA-256 `fac617…3b9c`). `assembleProdRelease` without the variables and `assembleNextRelease` with one missing both fail with the variable names. With a throwaway key, `assembleNextRelease` produces `app.dodora.dodostream.next` "DodoStream Next" signed with that key. 5 `DodoVersionTest` cases pass.
- `pnpm verify:ci`: every check passes except `expo-deps` and `expo-doctor`. Both already fail on `origin/main`: Expo published SDK 57 patch releases (for example `expo` 57.0.34) after `ce9c516`, and both checks compare against the newest patch. Bumping RN dependencies is outside the migration (RN gets bug fixes only), so this is recorded debt for the maintainer.

### M0.2 Repo gates and CI

- `scripts/agent-verify.mjs` gained `native` (`native/gradlew -p native dodoVerify --console=plain`). `native-strings` and `native-icons` land with their scripts in M0.3 so that this checkpoint stays green.
- `main.yaml` job `test` runs `actions/setup-java` (temurin 21, v6.3.0), `android-actions/setup-android` (v4.0.4) and `gradle/actions/setup-gradle` (v6.5.0), each pinned to its commit SHA, before `pnpm verify:ci`.
- Dependabot `gradle` entry for `/native` groups Kotlin, AGP, Compose and the wrapper (one compatibility range), and groups Spotless, ktlint and compose-rules (one ktlint API).
- Verified: `pnpm verify:workflows` (actionlint, zizmor) reports no findings; `pnpm --silent verify:agent --only native,format` passes. CI itself has not run: that needs a push, which needs approval.

### Scope change (maintainer, during M0.3)

- M0 is trimmed to what M1 needs. M0.4 builds tokens, presets, scaling, fonts, `DodoFocusIndication`, `dodoClickable` and a minimal `PlatformEnvironment` (`isTv`, `appVersion`, `channel`).
- Moved to M2: keep-awake and immersive calls, E2E window behaviour (runtime orientation lock, hidden status bar), `rememberFocusMemory`/`restorableFocus`/`initialFocus`. Moved to M5: the avatar name → icon mapping.
- Icons: the maintainer allowed switching icon sets if keeping Ionicons/MDI needed custom code (it does: an SVG → VectorDrawable importer plus a drift gate). The native app uses Lucide (`com.composables:icons-lucide-cmp` 2.2.1, the vendor of both M1 candidates), so there is no `import-icons.mjs`, `packages/native-assets`, or `native-icons` check. Profiles still persist Ionicons names (`AVATAR_ICONS`), so M5 adds a name → Lucide mapping for the 35 avatars. Lucide has no filled style, so avatars become outlined.

### M0.3 Asset pipelines

- `scripts/native/generate-strings.mjs` writes `native/core/designsystem/src/commonMain/composeResources/values{,-de,-pt}/strings_<ns>.xml` from `src/i18n/<lang>/<ns>.json`. It supports `--check` (fails on drift, including stale `strings_*.xml`) and `--report-unused` (for M9).
- Escaping follows the Compose resources parser, which unescapes only `\\`, `\n`, `\t`, `\uXXXX`. So backslashes are doubled, quotes stay literal, and `& < >` are XML-escaped. Plural forms cover all CLDR categories (only `settings.data.entries_one/_other` exists today). A translation placeholder that English lacks fails the build.
- `:core:designsystem` has a public `Res` in `app.dodora.dodostream.core.designsystem.resources`. Its `desktopTest` `StringResourcesTest` reads every generated string and plural back through Compose resources in en/de/pt and compares it with the i18n text. An edited or out-of-date XML makes it fail (checked by mutating a file).
- Fonts: Outfit and Poppins 400/600/700 from `@expo-google-fonts/{outfit@0.4.3,poppins@0.4.1}` in `composeResources/font/` (`outfit_regular`, …, `poppins_bold`). The OFL texts are in `composeResources/files/licenses/`, not `font/`, because everything in `font/` is treated as a font resource.
- Gates: `native-strings` in `agent-verify.mjs`; `test:e2e:tools` also runs `scripts/native/test/*.test.mjs`.
- Verified: `node --test` (10 generator cases) and `pnpm test:e2e:tools` (18 cases) pass. `pnpm --silent verify:agent --only native-strings,e2e-tools,format` passes. `./gradlew -p native dodoVerify` is green with the resources, the Lucide dependency and the string test.

### Desktop decision (maintainer, during M0.4)

- `:desktopApp` is removed; `jvm("desktop")` stays in `dodo.kmp.library` for tests only, so `commonTest` (Compose UI and focus tests included) runs headless as `desktopTest`. The live app is verified on the Android emulator through agent-device.
- Why: the desktop window launched, but this environment has no Screen Recording or Accessibility permission, so it can't take a screenshot or send keys. The only control library (`io.github.forketyfork:compose-ui-test-server` 0.2.0) has no key input, and our own control server would be about 200 lines of custom code.
- Android Compose Hot Reload: not now. It is experimental and uses adb outside agent-device. Revisit at the M2 review.
- Plan items now obsolete: the `:desktopApp` module, `DODO_FORM_FACTOR`, the desktop keep/drop reviews, and the "Desktop loop" check. The desktop implementations in the "Desktop target contract" are needed only as test fakes.

### M0.4 Theme core and the app root

- Applied the migration principle (added to the plan and to `native/AGENTS.md` at the maintainer's request): migrate purposes, not RN mechanisms.
- Tokens. `DodoColors` keeps the Restyle color names. `DodoThemePresets` holds the 18 presets by their RN IDs; `byId` falls back to Emerald. `DodoDimens` covers spacing, border radii, card sizes, icon sizes and focus. `DodoTypography` is Outfit/Poppins from `Res.font`. `DodoMotion` is 150/250/400 ms with `FastOutSlowInEasing`. `DodoScaling` is 0.8 by default, clamped to 0.4–2.0, and multiplies `LocalDensity`.
- Only shared primitives became tokens. Sizes used by one component (`heroHeight`, `tabBar*`, `toast*`, `qrCodeSize`, …) move into that component when it is built.
- Colors and typography are `staticCompositionLocalOf`, because switching presets is rare. Dimensions and motion are plain objects, so reading them costs no CompositionLocal lookup.
- Focus. `DodoFocusIndication.background()` and `.outline()` are `IndicationNodeFactory`s that animate alpha and stroke width in the draw phase only. `DodoTheme` provides `background()` as `LocalIndication`, so foundation `clickable`/`focusable` and library components get DodoStream focus by default. This replaced the planned `dodoClickable` wrapper. Cards pass `outline()`; a control that draws its own focus passes `indication = null`.
- `PlatformEnvironment` is a data class (`isTv`, `appVersion`, `channel`) in `:core:data`. `BuildConfig.CHANNEL` is typed `AppChannel`; the `RELEASE_CHECK` field is gone, because the release check is simply `channel == Prod`.
- Each entry point calls `startKoin { modules(module { single { environment } }) }`, and `App()` reads it with `koinInject()`. Android detects TV through `UiModeManager`. `MainActivity` calls `enableEdgeToEdge` with dark system bar styles.
- Tooling notes:
  - Compose 1.13 deprecates `runComposeUiTest`; tests use `androidx.compose.ui.test.v2.runComposeUiTest`.
  - Spotless ignores `.editorconfig` properties of custom rule sets, so the compose-rules CompositionLocal allowlist is an `editorConfigOverride` in `native/build.gradle.kts`.
  - AGP warns that `commonTest` has no Android host tests. That is intended: `commonTest` runs as `desktopTest`.
- Verified:
  - `:core:designsystem:desktopTest` passes 5 cases: the string round trip, the scaling factor and its clamp, the persisted preset IDs, the outline color outside a focused card, and the default background indication on a plain `clickable`. Removing the `LocalIndication` line and changing the outline color made both focus tests fail.
  - `./gradlew -p native dodoVerify` is green.
  - agent-device session `native-migration` on the `Android_TV_4K` emulator: installed the dev debug universal APK and launched `app.dodora.dodostream.dev` (1231 ms open round trip). The screenshot shows the `mainBackground` color and "Welcome to DodoStream" in Outfit Bold. Session closed and emulator shut down.
- Not run: Chromecast HD and phone emulator (only the TV emulator was authorized for M0).

### Agent docs, skills and static gates (maintainer request)

- Docs:
  - `native/AGENTS.md` holds the native rules, the migration principle, the verification ladder, commands and skills.
  - Root `AGENTS.md` points to it from the repository layout and the agent workflows.
  - `agent-verification` lists the native phases; `slice-development` points to the native ladder.
  - The plan gained the migration principle and a note that this log wins where it refines the plan.
- Skills are vendored with `npx skills add android/skills -p -a universal` into `.agents/skills/` and pinned by commit `8e780ad` in `skills-lock.json`: `jetpack-compose-performance`, `navigation-3`, `edge-to-edge`. They are in `.prettierignore` because the lock pins their content hash.
- Skills left out:
  - `r8-analyzer`: Snyk rates it medium because it asks for `pip install protobuf`. Revisit for R8 work in M9/M10.
  - `leanback-to-compose-tv-migration` and `adaptive`: built on tv-material and Material 3 adaptive, which the plan rejects.
  - `testing-setup`: centred on Hilt and Roborazzi.
  - `android-profiler`: drives adb and Perfetto outside agent-device. A candidate for M2 jank diagnosis, with approval.
  - JetBrains `compose-ui-control`: there is no desktop app.
  - Kotlin `kotlin-tooling-agp9-migration`: the project already uses the AGP 9 structure.
- `scripts/native/verify-conventions.mjs` (`native-conventions` check, 8 node tests) enforces the rules that ktlint and Lint can't:
  - no Material or Material3;
  - color literals only in design-system theme files, dp/sp literals only in `:core:designsystem` and tests;
  - no literal `Text`/`BasicText` copy;
  - key handlers only in the design system;
  - no Media3, libVLC, WorkManager, `Context` or `UiModeManager` in KMP `androidMain`;
  - no versions outside the catalog, no lint baselines;
  - a reason comment above every `@Suppress`/`tools:ignore`.
- Lefthook `native-format` runs `./gradlew spotlessApply` for staged `native/**/*.{kt,kts}`.
- Tools rejected: detekt (2.0 is alpha, 1.23.8 targets Kotlin 2.0), Konsist (1.0 beta), and the dependency-analysis plugin (partial KMP support). Kotlin `allWarningsAsErrors`, ktlint with compose-rules, strict Android Lint and the conventions gate cover the same ground with stable tools.

### Steering review M0 (maintainer)

- Approved: the stack, the module layout, Lucide icons (outlined avatars), and the M0 scope.
- M1 prototypes run on the Android emulator and the Chromecast HD; their component tests run on the JVM (`desktopTest`). There is no desktop prototype app.
- Android Compose Hot Reload is re-evaluated at the M2 review (added to the plan's M2 decisions). The desktop keep/drop decisions at M1–M3 are removed from the plan.
- Open debt, not part of the migration: `expo-deps` and `expo-doctor` fail on `origin/main` because of new Expo SDK 57 patch releases.

## M1: component-base bake-off

### M1 scaffold and three variants

- Added `:prototype` (shared spec, theme, shell, hero, liquid navigation), `:prototype:unstyled` (B), `:prototype:composablesui` (C), `:prototype:material3` (D) and `:prototype:android` with one flavor per variant; hardcoded English labels were exempt from the conventions gate.
- Each variant renders the four prototype screens: playback settings, addons list, navigation chrome and stream picker.
- D (Material 3 Expressive) became the maintainer's choice during the bake-off. Final D polish (`a740718`): unclipped emerald outline focus ring on the floating navigation capsule, no stretch on the nav offset, focus-indication shapes matching component radii, pointer-only scrims on custom panels, and M3 `DropdownMenu` container parameters.
- Verified on the TV emulator (`native-migration` session, `Android_TV_4K`): B, C and D launched; D settings, addons menu, chrome rail, stream panel and picker/reset dialogs were exercised with D-pad and screenshots; initial focus, focus movement, selection and dialog focus worked. `:prototype:*:desktopTest` and `:prototype:android:assemble*Debug` ran for all three variants.
- Not run: phone emulator, Chromecast HD, and the comparison metrics (LOC, unstable parameters, transitive artifacts, release cadence).
- Stock M3 TV gaps observed: default focus state layers are subtle on TV (the prototype patched them with per-component indications); `OutlinedTextField` consumes D-pad up/down and traps focus between controls.

### M1 decision (maintainer): Material 3 Expressive

- Chosen: **D, Material 3 Expressive** (`androidx.compose.material3` 1.13.0, `MaterialExpressiveTheme`), used as close to stock Material 3 as possible: theme configuration only, thin Dodo wrappers, no per-component visual hacks.
- Kept from the prototypes: the Material 3 Expressive theme adapter (color roles from the active `DodoColors` preset, M3 typography slots from `DodoTypography`, M3 shape scale 8/12/16/24/32 dp, `MotionScheme.expressive()`); the navigation chrome design (translucent floating container, animated emerald selected capsule, emerald outline focus ring); the hero gradient recipe; TV purpose patterns (explicit initial focus per screen/tab/overlay, pointer-only scrims for custom panels, stock M3 `DropdownMenu`/`DropdownMenuItem`, dialog initial focus).
- Not carried over: hand-rolled clickable menu rows, per-component `MutableInteractionSource` + `DodoFocusIndication` overrides on stock M3 controls, the prototype's hardcoded palette and system-font placeholder typography, fake spec/shell, hardcoded English copy.
- Reset: delete all `:prototype` modules, prototype Gradle tasks and conventions exemptions; drop Compose Unstyled and Composables UI from the catalog; allow Material 3 only in `:core:designsystem`.

### M1 reset and adoption

- `DodoTheme` now wraps `MaterialExpressiveTheme`: Material 3 color roles derived from the active `DodoColors` preset (tone roles via `lerp`), M3 typography slots mapped from `DodoTypography` with unspecified colors, M3 shape scale from `DodoDimens.borderRadii` (added `xxl = 32.dp`), and `MotionScheme.expressive()`. Stock Material 3 components keep their native ripple and state layers; `LocalIndication` remains `DodoFocusIndication.background()` for custom foundation controls only.
- `:core:designsystem` depends on `implementation(libs.compose.material3)`; the catalog drops Compose Unstyled and Composables UI and keeps `compose-material3` 1.13.0.
- Deleted all `:prototype` modules, their Gradle includes/tasks and the `LocalPrototype*` CompositionLocal allowlist entries. The conventions gate now confines Material 3 imports and aliases to `:core:designsystem` and rejects Material 2 everywhere.
- Verified:
  - `DodoMaterialThemeTest` (3 cases: color roles follow preset switches, shape radii, typography mapping) plus the existing designsystem tests (8 total).
  - `node --test scripts/native/test/*.test.mjs` (19 cases) and `node scripts/native/verify-conventions.mjs`.
  - `pnpm --silent verify:agent --only native-strings,native-conventions,native` passed, and `./gradlew -p native dodoVerify` was green (format, build-logic tests, designsystem tests, Android lint, debug APK).
  - Dev debug universal APK installed on the Android TV 4K emulator through agent-device (`native-migration`); `app.dodora.dodostream.dev` renders the welcome screen (`native/build/evidence/m1/dev-theme-smoke.png`). Session closed and emulator shut down.
- Not run: phone emulator and Chromecast HD; no production screen uses Material 3 components yet (M2 step 1).
- Follow-up after the native-M3 audit: removed the `LocalIndication` override from `DodoTheme`, which had replaced Material 3's ripple inside the `MaterialExpressiveTheme` subtree. Material's `LocalIndication` now stays intact; custom Dodo foundation controls pass `DodoFocusIndication` explicitly. Updated `DodoFocusIndicationTest` and added a `DodoMaterialThemeTest` case asserting `LocalIndication` is not the Dodo focus indication. Verified `:core:designsystem:desktopTest` (9 tests), `node --test scripts/native/test/*.test.mjs` (19), `pnpm --silent verify:agent --only native-strings,native-conventions,native` (includes `dodoVerify`), Spotless and Prettier.

## M2: validation slice

### M2.1 Design-system components and focus helpers

- Catalog adds Ktor 3.6.3, Coil 3.7.0, DataStore 1.3.0, Paging 3.5.3, Navigation 3 1.2.0, Lifecycle 2.11.0, Media3 1.11.1, Kermit 2.2.1, Robolectric 4.18.1 and Okio 3.18.2; `dodo.kmp.library` applies kotlinx.serialization.
- Added `DodoText`, `DodoButton`, `DodoIconButton`, `DodoTextField`, `DodoCard`, `DodoListItem`, `DodoNavRail`, `MediaCard`, progress components and `DodoToastHost` in `:core:designsystem`. Stock Material 3 stays configured through `DodoTheme`; custom foundation controls use explicit `DodoFocusIndication` (background for rows, outline for media cards).
- Added `FocusMemory`, `restorableFocus`, `initialFocus`, `dodoClickable`, top-pivot bring-into-view support and the portrait placeholder drawable.
- `DodoTextField` releases TV D-pad Up/Down focus and opens the software keyboard on center, closing the known `OutlinedTextField` trap.
- Added `player.seek_backward_10` / `player.seek_forward_10` strings in en/de/pt.
- Verified: `:core:designsystem:desktopTest` 11 tests, `node scripts/native/verify-conventions.mjs`, `node scripts/native/generate-strings.mjs --check`, Prettier, and `./gradlew -p native dodoVerify` green.

### M2.2 Stremio client, cache, paging and addons persistence

- Added `:core:model` Stremio types (`Manifest`, resources in short/full forms, catalogs/extras, meta/video/stream/subtitle, `InstalledAddon`, `AddonsFile`) and pure helpers (addon resource support, required-extra filter, season sorting, stream stable ids, episode/player labels).
- Added `StremioClient` in `:core:data` with per-request timeouts (10/15/15/20/15 s), `Accept: application/json`, `encodeURIComponent` extras, manifest validation, `StremioApiError`, and up to two retries on exceptions or 5xx with 1 s/2 s/10 s cap backoff.
- Added `KeyedCache` (in-flight dedupe, per-entry TTL, no failed-result caching) and `StremioRepository` with RN staleTimes (catalog 10 min, meta 24 h, streams 15 min), fan-out helpers, metadata concurrency limit 3, and a `CatalogPagingSource` keyed by skip (page size 100). Decision: M2 has only three TTL caches with in-flight dedupe; the small in-repo `KeyedCache` keeps the API testable and avoids pulling a preview Store5 API. The staleTimes match the RN hooks verbatim.
- Added `AddonsRepository` and `addons.json` DataStore (`schemaVersion: 1`, install/remove, duplicate rejection, malformed-file default with Kermit warning).
- Recorded fixture responses for manifest, both `e2e-movies` pages, Meridian meta and streams under `:core:data/src/desktopTest/resources/stremio/`.
- Verified: `:core:data:desktopTest` 22 tests (client 9, repository 5, cache 3, addons 5), conventions gate and Spotless green.

### M2.3 App shell, navigation 3 and addons screen

- Added shared Koin module (`appModule`), `PlatformUi` actions (keep-screen-on, immersive, exit), Android `AndroidPlatformUi`, updated `PlatformEnvironment` with E2E fields, and Network permission/cleartext fixture support in the manifest.
- Reworked `App()` onto Navigation 3 (`NavDisplay` with saveable-state and ViewModel store entry decorators), a root tabs route hosting the TV `DodoNavRail` (Home/Addons) and focus memory per entry with last-focused-scope restoration.
- Added `AddonsScreen`: URL validation, install/remove through `AddonsRepository`/`addons.json`, installing progress, `addon-manifest-input`, `addon-install-button`, `addon-card-<id>`/remove tags, and toast feedback.
- `FocusMemory` now tracks the last focused scope so tab switches keep nav-rail focus while returning from child routes restores the content item; added focus-memory tests.
- Verified: `:core:designsystem:desktopTest` 11 tests, `:shared:desktopTest` 3 tests (install/remove persistence, TV D-pad leaving the text field for install, invalid URL toast), Spotless and conventions gate green; `dodoVerify` green.

### M2.4 Home rails, M2.5 streams route and M2.6 player

- Added TV home rails: `LazyColumn` of eligible catalogs (required extras skipped), each with a `LazyRow` of fixed-size `MediaCard`s (`contentType`/`key`), Coil images, no card-level fetching, and `CatalogRowViewModel` enrichment of missing preview fields through the meta store.
- Added the full focus model: nav rail and per-rail `focusRestorer`/`focusGroup`, per-entry `FocusMemory` with last-focused-scope restore, `initialFocus`/`restorableFocus`, top-pivot bring-into-view on focused rows, and a content focus restorer so Left reaches the rail and Right returns to the same card.
- Added `StreamsScreen`/`StreamsViewModel`: meta fan-out, episodes first for series, streams from every compatible addon with addon metadata, direct-URL rows enabled and other rows disabled until M6, and focus restoration to the selected stream after player back.
- Added the player boundary: `PlayerEngine`/`PlayerEngineFactory`, `PlayerViewModel`, fullscreen `PlayerScreen` with hidden controls surface (`player-controls-invisible-area`), controls overlay (`player-controls-overlay`), play/pause, ±10 s, progress, back, keep-awake/immersive via `PlatformUi`; desktop `SimulatedPlayerEngine` and Android `Media3PlayerEngine` (`PlayerSurface(SURFACE_TYPE_SURFACE_VIEW)`).
- Wired Home → Streams → Player into Navigation 3 and Android Koin.
- Verified:
  - `:core:designsystem:desktopTest`: 11 tests; `:shared:desktopTest`: 11 tests (addons 3, home focus 2, streams 2, player controls 1, simulated engine 2, end-to-end App navigation/restore 1); `:androidApp:testDevDebugUnitTest`: 2 Media3 Robolectric tests.
  - `node --test scripts/e2e/test/*.test.mjs scripts/native/test/*.test.mjs`: 29 tests.
  - Native dev release E2E APK assembled; `pnpm e2e:android:build -- --profile tv --app native` selected `androidApp-dev-universal-release.apk` and wrote `artifacts/e2e/tv/artifact.json`.
- Not run: live device/emulator UI verification for M2 (needs agent-device session and authorization), Chromecast HD, and Maestro flows.

### M2.7 Native E2E build and run switch

- Extended `createBuildConfig` and `parseBuildArgs` with `--app rn|native`; native builds run `./native/gradlew -p native :androidApp:assembleDevRelease -Pdodo.e2e=true -Pdodo.e2eOrientation=<orientation>` and select `androidApp-dev-universal-release.apk` (or a device ABI split) from `native/androidApp/build/outputs/apk/dev/release/`; artifacts now record `app`.
- Extended `run-android.mjs` with `--app native` using the same Gradle task and APK directory while keeping the RN path unchanged.
- Verified `pnpm test:e2e:tools` (29 tests), native dev release assembly, and `pnpm e2e:android:build -- --profile tv --app native` selecting the universal APK.

### UI direction and navigation decisions (maintainer, during M2)

- Chose the cinematic slate direction: deep tonal canvas, art-first rounded cards, floating glass panels without blur, restrained emerald focus/selection, Outfit/Poppins hierarchy and more Home-first breathing room.
- Navigation: Home, Search and Library are the primary destinations; the TV/tablet rail is a static 120 dp labeled glass rail (icon over label, M1 prototype style) with logo tile at top and profile avatar at bottom. The avatar opens a profile switcher overlay (profile switch in two clicks from Home; Settings also two clicks, never a primary rail item). Add-ons moves under Settings in the final app; the M2 slice keeps the temporary Addons rail item.
- Navigation visual polish lands in M3: glass gradient shell, highlight border, shadow, sliding emerald selection capsule, outline focus, and labels. M2 keeps the temporary flat rail; the plan's M3 chrome and restyle steps were updated.
- Home: full-bleed interactive hero stage (Up enters hero, Left/Right cycles featured titles, Down reaches Play/Details/My List). Landscape rails come first below the hero (Continue Watching, then landscape-enabled catalogs using `landscapePoster`/backdrop where available), then poster catalog rails. Fresh launch keeps focus on the first rail card; card captions are reserved so focus never shifts the layout.
- Plan updated in `migration-plan.md` (visual direction, glass/selection tokens, navigation chrome, Home and Add-ons targets, M3 steps).

### M2 live verification and fixes (TV emulator)

- Installed the fixture and Cinemeta through the Addons screen on the Android TV 4K emulator (`native-migration`, agent-device). Cinemeta initially failed TLS because the emulator snapshot clock was 21 Sep 2026 and its certificate starts 3 Nov 2026; set the emulator date to 20 Dec 2026 (automatic time off), after which install succeeded. Both addons persist across app/emulator restarts; evidence `native/build/evidence/m2/tv-addons-cinemeta-installed.png`.
- Home renders the installed catalogs and fills Cinemeta poster rails (hundreds of posters; fixture `e2e-movies` has pages of 100 + 12 items). With fixture + Cinemeta there are 7 eligible rails: 3 fixture + 4 Cinemeta; Cinemeta's `year` (movie/series), `last-videos` and `calendar-videos` catalogs require extras and are skipped per the plan. The plan's 9+ rails target therefore needs another catalog addon or a scope decision. Evidence `native/build/evidence/m2/tv-home-cinemeta.png`, `tv-home-row2-down.png`.
- Fixed a TV focus restoration bug found live: Android's automatic focus of the nav rail went through the rail items' `restorableFocus`, overwrote `FocusMemory.lastScope` and caused the rail to win over the remembered content item on fresh launch and on Back. Removed focus memory from `DodoNavRail`; tab selection stays in `TabsScaffold`, and Back still focuses the selected rail item through `tabsBackState`. Live re-verified: fresh launch focuses the first card; Home → Streams (1080p row focused) → Player → Back → stream → Back → card; `HomeScreenTest` and `AppNavigationTest` pass.
- Standardized `DodoCard` stacked content spacing to `spacing.m` (16dp) so the Addons form/list cards get the Material 3 content gap.
- Live TV checks covered D-pad navigation, Home rails, Streams, 1080p MP4 playback with advancing position, player controls (pause, ±10 s seek), and Back focus restoration. The maintainer also confirmed interactive navigation works during the session. Evidence under `native/build/evidence/m2/`.
- Not run: Chromecast HD (agent-device exposes only Android TV 4K and Pixel_9_Pro), phone/tablet emulators, Maestro flows.
- Final gates: `./native/gradlew -p native dodoVerify` passed; `pnpm --silent verify:agent --only native-strings,native-conventions,e2e-tools,format` passed. Full `pnpm verify:ci` still has the known Expo SDK 57 patch-release debt on `origin/main`.

### Post-M2 plan restructure (maintainer)

- M2 is complete (maintainer). The migration is no longer a straight port after the base: the maintainer uses the RN app daily and wants the screens and past architecture decisions reconsidered, not carried over with adjustments.
- Plan split into per-milestone files under `native/docs/plan/`; `native/docs/migration-plan.md` stays the overview/index with shared decisions, rules, verification and assumptions. `native/AGENTS.md` points to the milestone files.
- Base stays M0–M4. M3 is now "UI kit and component gallery": high-level shared components only, plus one dev gallery screen demonstrating all of them (preset picker, scaling slider, all breakpoints). Feature-specific components are built in the owning feature milestone only after its UX is decided.
- New M5 "redesign": audit the RN UI and architecture, rethink the full architecture/UX with the maintainer (including overarching product choices such as My List vs History vs Continue Watching, list search/sort/filter/navigation), write the new feature implementation plan, then review. Outputs: `native/docs/redesign/rn-audit.md`, `native/docs/redesign/blueprint.md`, updated feature milestone files.
- Post-base workflow per feature milestone (one feature each): audit RN surface → rethink UX/architecture with the maintainer → write the implementation plan in the milestone file → implement and verify. Proposed order: App shell and navigation → Profiles, onboarding and profile switcher → Add-ons → Search/catalog → Media details → Stream selection → Player → Library → Home → Settings → Trakt → Simkl → Downloads → Remote control → What's New/About, then release (parity/beta → cutover → remove RN). Dependencies: add-ons need profiles; catalogs, streams and sync need add-ons; Home needs library, streams and player; integrations need history/player; downloads need streams/player/library.
- Old M5–M8 parity details (RN sources, tests, flows, legacy behaviors) moved to `native/docs/rn-feature-inventory.md` as audit input, not a binding plan. Old M9–M11 gates moved to `native/docs/plan/release-*.md`. The RN test-ID/flow-freeze rule is relaxed: flows/tags follow the redesigned UX per feature, baselines re-recorded at the parity gate; logic/data test parity still gates cutover.
- Verified: Prettier and relative-link check over `native/docs` and `native/AGENTS.md`; `pnpm --silent verify:agent --only format`.

### Greenfield audit of the M0–M2 base (maintainer request)

- Reviewed every file in `native/` (Kotlin sources, tests, build logic, resources, `scripts/native`, docs) for RN-opinionated carryovers. Register with file-level findings and dispositions: `native/docs/greenfield-audit.md`.
- Key findings:
  - The design system is an RN port: `DodoColors` uses Restyle token names/palette, `DodoThemePresets` the 18 RN preset IDs, `DodoDimens`/`DodoTypography`/`DodoScaling` exact RN values, `DodoMaterialTheme` lerps RN colors into M3 roles; tests pin the 18 RN IDs and mapping; `no_poster_portrait.png` and the window background come from RN.
  - M2 UI is a throwaway TV validation slice: flat 88 dp icon rail with a temp Addons tab, rail-only Home, single-column global add-ons, episodes-first streams with direct URLs only, minimal hidden-controls player; test tags/strings/copy (`media-card-*`, `addon-*`, `stream-*`, `player-controls-*`, "Show S1E1 – Episode One") and tests are RN-derived.
  - Network/data constants copied from RN: Stremio timeouts (10/15/15/20/15 s), retries, staleTimes (10 m/24 h/15 m), page size 100, semaphore 3, error shapes, episode/player title formatters, `normalizeManifestUrl`. `getStreamStableId` is persisted in `watch_history.last_stream_id` and is a compatibility contract. The M2 global `addons.json` is not RN's DataStore shape yet.
  - Strings are generated from `src/i18n` (RN source/keys) by `scripts/native/generate-strings.mjs`; the conventions gate and `StringResourcesTest` read that path; `native/AGENTS.md` told agents to edit it.
  - Build/identity carryovers: flavors/app IDs, Expo debug keystore, `--app rn` E2E flags, version from root `package.json`, launcher art from `assets/app`, manifest `configChanges`/global cleartext, window theme literal (some are binding migration contracts until cutover).
  - `native/AGENTS.md` imported root AGENTS wholesale (RN UI/data invariants), framed the migration as porting, and stated RN-derived tokens/strings/signing as rules.
- Direction: greenfield boundary documented (RN = product reference + legacy user data + E2E/upgrade harness until cutover only). Updated `native/AGENTS.md` (greenfield rule, root-rule scope, migration-only contracts) and `migration-plan.md` (greenfield baseline, design language marked as RN baseline inputs, M3/M4 scope, strings/assets). Rewrote M3 as "design foundation, UI kit and component gallery" (define native tokens/presets/typography/scaling/M3 theme/string source; replace RN-derived files) and M4 as "data foundation and legacy adoption" (legacy DB/DataStore/download adoption + test-parity tracking; RN utils/clients/constants/formatters deferred to M5/features). M5 blueprint gains greenfield cleanup; feature settings/library and release-remove-RN updated for settings/stream-id migrations and decoupling (Expo key, package.json version, shared art, cleartext).
- No Kotlin/test/build code changed in this pass: M0–M2 stays as validation artifacts until M3/M5 replace the identified pieces. Stale milestone references in code comments (`AddonsRepository` "M5", `StreamsScreen` "M6") remain and are listed in the register.
- Verified: Prettier, relative-link and anchor checks over `native/docs`, `native/AGENTS.md`; `pnpm --silent verify:agent --only format`.

### Greenfield cleanup: native-owned strings (maintainer request)

- Replaced the RN `src/i18n` JSON generator pipeline with native Compose string resources as the source of truth: `native/core/designsystem/src/commonMain/composeResources/values{,-de,-pt}/strings.xml` with native keys/copy for the current validation slice (`common_*`, `navigation_home`, `home_*`, `catalog_*`, `addons_*`, `streams_*`, `player_*`).
- Removed `scripts/native/generate-strings.mjs`, its tests, the `native-strings` check in `scripts/agent-verify.mjs` and all generated `strings_*` XMLs; updated shared screens to the new keys; updated `verify-conventions` text-literal message; rewrote `StringResourcesTest` to verify locale key/placeholder parity across `values`, `values-de`, `values-pt`; `:core:designsystem` desktopTest input now points at `composeResources`.
- Deferred: RN `src/i18n` stays frozen for the RN app until removal. Copy keys may be refined in M3 as the UI kit grows.
- Verified: `native/gradlew -p native :core:designsystem:desktopTest :shared:desktopTest` passed; `node --test scripts/native/test/*.test.mjs` (9 tests) and `node scripts/native/verify-conventions.mjs` passed.

### Greenfield cleanup: native design foundation (maintainer request)

- Rebuilt the design system without RN-derived tokens/values while keeping Material 3 Expressive and the dark emerald/Outfit-Poppins direction:
  - `DodoColors`: Material 3 role-based tokens + app roles (`videoBackground`, `focusBackground`, `disabled`), Emerald default palette (deep green-slate surfaces, emerald accent).
  - `DodoTypography`: native `display`, `headline`, `title`, `subtitle`, `body`, `bodySmall`, `label`, `button`, `pin` scale.
  - `DodoDimens`: native 4 dp spacing/radii/card-size/icon/focus tokens (`poster` 144×208, landscape, profile, episode; focus ring 3 dp, media scale 1.04).
  - `DodoThemePresets`: native registry with Emerald only; RN `18 presets` and `DodoScaling` (density multiplier, 0.8 default) removed; `DodoTheme` no longer alters density.
  - `DodoMaterialTheme`: color roles mapped one-to-one from `DodoColors` (no RN lerp bridge), shapes/typography from the native tokens, `MotionScheme.expressive()`.
  - `DodoFocusIndication`, components and shared screens updated to the new tokens/typography/color names; `MediaCard` uses a tonal tile with the title initial instead of the removed RN `no_poster_portrait.png`; window background updated to the native default; stale RN/milestone comments removed in touched files.
  - Tests updated (`DodoFocusIndicationTest`, `DodoMaterialThemeTest`, `DodoThemeTest`, `HomeScreenTest`).
- Not changed yet: M2 validation screen layouts/behavior/test tags (still throwaway until their features), network/data constants and formatters (content-source/network slice), build/upgrade contracts (migration-only).
- Verified: `native/gradlew -p native dodoVerify` green (format, tests, lint, dev APK), `spotlessCheck`, `node scripts/native/verify-conventions.mjs`, `pnpm --silent verify:agent --only format`. No live device session was active/authorized this turn; device UI check deferred to M3/M5 verification.
- Follow-ups: M3 expands presets, glass/selection/elevation tokens, components/chrome/gallery and tunes values.

### Product direction recorded (maintainer brain dump)

- Added `native/docs/product-direction.md` and integrated it into the migration plan, M5 blueprint, M3 plan and feature files:
  - Home: more customizable; navigable hero; native rail scrolling (focus moves card-by-card and scrolls just enough; no jump-to-end).
  - History and Library: separate History from Continue Watching; History gets its own UI with search/filtering/sorting/cleanup; My List and History become richer; storage architecture is rethought in M5.
  - Details: keep/refine current contents. Player: keep general UI, redesign chapter markers for the seek bar.
  - Overflow "…" menus across cards/rows/screens as the standard management pattern.
  - Meta caching and aggregation rethought; first-class metadata providers (TMDB/TVDB) are M5 architecture hooks, not implemented now.
  - Content sources: Stremio SDK/add-on support is one slice; design the source boundary for other kinds of sources without implementing alternatives now.
  - Downloads marked deferred (status in feature table/file); keep architecture/storage/UI hooks only, revisit before beta/cutover.
  - M3 plan updated for the rebuilt native foundation and native strings; plan/AGENTS/audit/release docs updated accordingly (`native-strings` gate removed, remove-RN string step adjusted).
- Verified: Prettier, relative-link and anchor checks over `native/docs` and `native/AGENTS.md`; `pnpm --silent verify:agent --only native,native-conventions,e2e-tools,format`.

### DodoStream Next app foundation and isTv cleanup (maintainer direction)

- Port approach updated: incremental migration from RN to Compose Multiplatform starting from RN and what was learned, adding new features and improving everything; DodoStream Next is a separate new app for now; legacy migration is deferred (M4); no in-place upgrade or RN test-parity gate in the initial scope.
- App identity/build: release applicationId `app.dodora.dodostream.next` ("DodoStream Next"); dev flavor temporarily keeps `app.dodora.dodostream.dev` ("DodoStream Next (Dev)") for the existing E2E harness; `prod` flavor and `AppChannel.Prod` removed; version moved from root `package.json` to native `version.properties` (`0.1.0`); Expo debug keystore/upgrade signing and custom debug signing removed (standard Android debug signing); launcher icon/banner copied to `native/assets/app/`; build-logic reads them from native assets.
- `isTv` removal: dropped `PlatformEnvironment.isTv`/`isE2e`/`e2eOrientation` and unused E2E `BuildConfig` flags; removed `LocalIsTv` and `DodoTheme(isTv=...)`; `MediaCard` focus scale is focus-driven; `DodoTextField` uses `showKeyboardOnFocus=false` with its key traversal/center-to-open-kb behavior and no TV branch; `DodoApplication` no longer reads `UiModeManager`; tests updated. Adaptive layout via window size classes is planned for M3/M5.
- Plans/docs updated: `product-direction.md` (port approach + Next + no isTv), `migration-plan.md` (standalone Next app, deferred M4/legacy reference, no parity/upgrade gates, native version/signing/flavors, adaptive layout), M4 renamed to deferred `m4-legacy-migration.md`, M3/M5/release/feature/AGENTS/audit docs aligned. `greenfield-audit.md` status records the resolved Next/isTv items.
- Verified: `native/gradlew -p native dodoVerify` green; `node scripts/native/verify-conventions.mjs`; `pnpm --silent verify:agent --only format`; docs links/anchors & Prettier (after docs edits).

### DodoStream Next TV emulator check

- Built `androidApp-dev-universal-debug.apk` (Next 0.1.0, versionCode 1000). The Android TV 4K emulator still had the M2 dev build (versionCode 12003) on the temporary `app.dodora.dodostream.dev` package, so a normal install failed with `INSTALL_FAILED_VERSION_DOWNGRADE`; used agent-device `reinstall` (fresh dev data) in session `native-migration`.
- Opened `app.dodora.dodostream.dev` ("DodoStream Next (Dev)"): Home empty state renders with native tokens/typography/strings (rail Home focused, "No add-ons installed. Add one to start browsing.", emerald Add-ons button); Add-ons screen shows "Install add-on", URL field focused (no keyboard on focus), "Install" button and "No add-ons installed". Evidence: `native/build/evidence/next-tv-empty.png`, `native/build/evidence/next-tv-addons.png`. Session closed; emulator left booted.
- Follow-up: move E2E/dev builds to `app.dodora.dodostream.next` (M3 step 8) to remove the temporary `.dev` package and downgrade/reinstall caveat.
- Next active milestone: M3 design foundation/UI kit/gallery (`native/docs/plan/m3-ui-kit-and-gallery.md`); M4 legacy migration deferred; M5 redesign after M3.

## M3: design foundation, UI kit and gallery

### Maintainer decisions (M3 kickoff)

- Presets: four full dark palettes (`emerald` default, `sapphire`, `amethyst`, `ember`); each owns the whole tonal palette (surfaces and accents), so glass, selection and Material 3 roles follow the preset. No light theme.
- No runtime UI accommodation scale (the RN `scalingFactor` stays dropped): fixed dp/sp tokens, system font scale and adaptive layout; the gallery is reviewed at real phone/tablet/TV window sizes.
- Typography follows Material 3 role metrics with a 14sp floor for every supporting role (below).
- Focus: `DodoFocusIndication.outline` is for media cards **and** custom chrome items (rail/tab items); `.background` is for custom rows and controls; stock Material 3 controls keep their native state layers. This refines the plan's "outline for media cards only" because the selected capsule fills a chrome item and a background indication would be invisible there.
- Adaptive layout uses the official Material 3 adaptive window size class (`org.jetbrains.compose.material3.adaptive:adaptive` 1.3.0, `currentWindowAdaptiveInfoV2`), wrapped as `DodoWindowSizeClass`. NavRail when width ≥ 840 dp and height ≥ 480 dp (TV, tablet landscape); TabBar otherwise (phone portrait/landscape, tablet portrait). Nav3 transitions slide on Compact/Medium (and short-height windows) and fade on wide windows; modals are a bottom sheet on Compact (or short windows) and a dialog otherwise.
- Poster cards become true 2:3 (144 × 216 dp). ContinueWatchingCard owns its captions; MediaCard is art only in two sizes (poster, landscape).
- Switch/Slider rows: the stock Material 3 control is the only focus target; the row is layout and semantics.
- M2 example screens are replaced by gallery-backed samples (Home, Search, Library tabs); the Stremio client/cache/repositories, the add-ons store, the `PlayerEngine` boundary and the Android Media3 engine stay as foundations.
- Gallery is a dev-only fourth destination; the preset picker is `rememberSaveable` only (no DataStore yet; native preset ids are stable for the M5 settings storage). RN Maestro flows stay on `app.dodora.dodostream.dev`; native verification in M3 is agent-device evidence only, and native flows come with the app-shell feature.
- App identity: a single `app.dodora.dodostream.next` application id; build types `debug` (Dev channel, debug signing, gallery), `e2e` (release-like, debug-signed, gallery) and `release` (Next channel, `DODO_KEY*`, no gallery).

### M3.1 Design foundation

- Palettes: `Sapphire`, `Amethyst` and `Ember` join `Emerald` in `DodoColors`; `DodoThemePresets` registers `emerald`, `sapphire`, `amethyst`, `ember` (unknown ids fall back to Emerald). A test asserts 4.5:1 contrast for the key foreground/background pairs of every preset.
- Typography (Outfit/Poppins): display 48/56, headline 32/40, title 22/28, subtitle 16/24, body 16/24, bodySmall 14/20, label 14/20, button 16/22, pin 32/40. A test keeps subtitle/body/bodySmall/label/button at 14sp or above.
- `DodoDimens`: poster 144 × 216, landscape 256 × 144, reserved caption height 44 dp, `Chrome` (rail 120 dp, rail item 72 dp, logo tile 48 dp, tab bar 72 dp, tab item 56 dp, avatar 40 dp) and `Components` (button 48 dp, dialog max width 560 dp, progress 4 dp) groups. The speculative `profile`, `episode`, `avatar` and `streamWidth` card sizes were removed: their features define them.
- New effect tokens in `DodoEffects.kt`: `DodoElevation` (floating shadow, 24 dp radius, 8 dp y offset, scrim colour @ 0.35, via `Modifier.dropShadow` which exists in CMP 1.13), `DodoGlass` (surfaceContainerHigh 97% → surfaceContainer 94% vertical gradient, 1 dp onSurface @ 14% border), `DodoSelection` (primary lightened 12% on top → 65% toward primaryContainer below, 1 dp highlight, onPrimary content) and `DodoScrim` (background 0 → 0.6 → 1.0 vertical, plus a left-to-right fade). All derive from the active preset. Compose stores sRGB alpha in 8 bits, so alpha comparisons in tests use a 1/255 tolerance.
- `DodoMotion` gained `short()/medium()/long()` tween specs, a 24 dp slide distance and push/pop transitions (fade, plus a slide on Compact/Medium).
- `DodoFocusIndication.background` now also shows a lighter pressed state (focus background at 0.7) for touch; `.outline` stays focus-only. Press is driven by `PressInteraction`, so it animates in the draw phase.
- `DodoWindowSizeClass` (width/height buckets, `usesNavRail`, `usesTabBar`, `usesSlideTransitions`, `usesDialogs`) is provided by `DodoTheme` (explicit override for tests/previews).
- The dodo mark is a vector drawable (`composeResources/drawable/dodo_logo.xml`, converted from `assets/logo.svg`: one even-odd path with the green→violet linear gradient) with `DodoLogo`/`DodoLogoTile`; a test renders it and checks the gradient. Chosen over a 1024 px bitmap (4 MB decoded for a 48 dp tile on the 2 GB TV).
- Verified: `:core:designsystem:desktopTest` (22 tests), `:shared:desktopTest`, `:core:data:desktopTest`, `spotlessCheck`, `node scripts/native/verify-conventions.mjs`, and `native/gradlew -p native dodoVerify` (Android lint and `assembleDevDebug` resolve the adaptive library) all green.

### M3.2 High-level UI kit

- New or reworked `:core:designsystem` components, all on stock Material 3 where Material 3 has the component and on Dodo foundations only where it does not (media cards, glass/selection chrome):
  - `DodoButton` (4 variants, token height, one code path), `DodoIconButton`, `DodoTextField` (+ leading icon, supporting/error text), `DodoCard`, `DodoListItem` (+ `leading`/`trailing` slots and a `selected` state: primary title plus a check, so selection stays visible on a focused row), `DodoChip` (interactive stock filter chip, or a static metadata label that never takes focus), `DodoSegmentedControl` (stock single-choice segmented row), `DodoSwitchRow`, `DodoSliderRow`, `SectionLabel`, `DodoAvatar` (outline ring only when clickable), `DodoLogo`/`DodoLogoTile`.
  - Overlays: `DodoDialog` (stock `AlertDialog`; a destructive confirmation focuses the dismiss action, otherwise the confirm action), `DodoBottomSheet` (stock `ModalBottomSheet`, Hidden/Expanded only), `PickerModal` (radio list; sheet on compact windows, dialog otherwise; the selected option takes initial focus), `DodoDropdownMenu` and `DodoOverflowMenu` (stock `DropdownMenu`; the first enabled item takes initial focus; the shared "…" button).
  - Media: `MediaCard` (art only; `MediaCardSize.Poster` 144 × 216 or `Landscape` 256 × 144; focus scale in `graphicsLayer` read in the draw lambda, outline ring, z-order), `ContinueWatchingCard` (16:9 art, flat progress on the bottom edge, title and subtitle in a reserved 44 dp caption area), the designed fallback tile (diagonal gradient tinted by one of the preset's container colours chosen from the title, plus the title initial), `BackdropScaffold` (generated or Coil backdrop with crossfade, preset scrims).
  - Feedback: `DodoToastHost` (glass pill; top-centre beside the rail, bottom-centre above the tab bar with a `bottomInset`), `LoadingIndicator` (pulsing dodo mark via `graphicsLayer`), `DodoSkeleton` with one shared `ProvideSkeletonPulse` (alpha read in the draw phase), `DodoCircularProgress` kept as the compact inline spinner, `DodoLinearProgress*`.
  - `Modifier.dodoGlass(colors, shape)` (floating drop shadow, glass gradient, 1 dp highlight border, never clips) is the shared floating-panel look.
- Focus helpers: `FocusRequester.requestFocusAfterFrame()` and `RequestInitialFocusEffect()` replace the duplicated try/catch focus requests (the `initialFocus`/`restorableFocus` modifiers use them too).
- Material 3 1.13 deprecations resolved instead of suppressed: `Slider` uses the `SliderState` overload (state mirrors the controlled value), the bottom sheet uses `rememberBottomSheetState(initialValue = Hidden, enabledValues = {Hidden, Expanded})`.
- Findings from the headless tests:
  - Stock `Slider` handles D-pad Left/Right on its own (steps and value callback verified), so the slider row needs no key handling.
  - Compose Desktop does not turn arrow key events from `performKeyInput` into focus moves; focus-traversal tests call `FocusManager.moveFocus`, which is what Android's D-pad mapping does.
  - `getBoundsInRoot()` includes `graphicsLayer` scale, so layout stability under focus scale is asserted with the semantics node size and the neighbour's bounds.
  - Infinite animations (`LoadingIndicator`, skeleton pulse) need `mainClock.autoAdvance = false` and manual advancing.
- Verified: `:core:designsystem:desktopTest` (45 tests: tokens, adaptive classes, focus indication incl. pressed, logo gradient, switch/slider rows, chips and segmented control, dialogs and pickers on TV and phone windows, menus, cards, list row, toast placement, loading/skeleton pulse).

### M3.3 to M3.7 Chrome, motion, gallery and strings

- **Look changed from glass to flat.** The working tree this step was finished from had removed `DodoGlass`, `DodoSelection`, `DodoElevation`, `Modifier.dodoGlass`, `DodoLogoTile` and the `focusBackground` colour. This supersedes the M3.1/M3.2 entries above. No maintainer decision for it is recorded here: **confirm it in the steering review.** Now:
  - Chrome, toasts, avatar and the missing-art tile are flat tonal surfaces. `DodoScrim` (artwork only) is the one gradient recipe.
  - Focus is one 3 dp `onSurface` ring: `outline` (outside, floating controls), `inset` (inside, full-width rows) and `Modifier.dodoFocusRing` for stock Material 3 controls. Selection is a `primaryContainer` pill, a tonal fill or a check. Compose shows the ring for key and D-pad input only, not after touch.
- Chrome: `DodoNavigationScaffold` picks `DodoNavRail` (104 dp, 64 dp items) or `DodoTabBar` (72 dp, at most 480 dp wide) from the window size class; content and avatar are movable, so rotation keeps their state. 88 dp cut off the German labels "Startseite" and "Bibliothek".
- Focus entering the rail or tab bar always lands on the selected item (`focusProperties.onEnter`). `focusRestorer` did not meet that contract: it returns to the last item passed over, and it was also attached below `focusGroup`, where it had no effect.
- **Back on the root was broken since M2.** `NavDisplay` handles Back only when there is a previous entry, so Back on tab content left the app instead of moving to the rail. `App` now has its own `NavigationBackHandler` for that one step; leaving the app is the system default, so `PlatformUi.exitApp` is gone.
- Motion: Nav3 push/pop transitions (slide on compact/medium or short windows, fade on wide ones), sliding selection pill, draw-phase focus ring.
- Gallery (`feature.devgallery`, Dev channel only): 15 sections with the preset picker, both chrome variants, overlays and a pushed screen for transitions and focus restoration.
- The M2 screens (Home, Add-ons, Streams, Player) and their view models and tests were removed as decided at kickoff; Home, Search and Library are empty destinations. The Stremio client, repositories, add-ons store, `PlayerEngine` and the Media3 engine stay.
- Tests: `DodoNavigationTest` (chrome per window, focus entry, padding, state across layouts), `AppNavigationTest` (every gallery section at TV, tablet landscape/portrait and phone sizes, Back, focus restoration, gallery only on Dev), focus ring placement and press, scrims.

### M3 focus and motion polish (maintainer request)

- Request: a nicer TV rail and focused items; it should feel good without looking generic or lagging. This refines the M3.3 entries above.
- Rail: no container any more, destinations centred between logo and avatar. One light `onSurface` pill glides between items with the D-pad (spring, about 150 ms per step) over the quiet `primaryContainer` pill of the selected item. Icon and label change colour as the pill reaches them. The tab bar shares the code (`NavHighlight`).
- Cards and controls: focus springs in and fades out. Growth is a length, not a factor (cards 6 dp, controls 2 dp per side), so posters and landscape cards grow alike; `MEDIA_CARD_SCALE` is gone. The ring sits 2 dp off the control. A press gives way by 2 dp. Full-width rows do not grow; they get a faint fill behind the ring.
- Scrolling: `ProvideFocusScrollMargin` keeps focused items 40 dp from the list edge, so the ring is never cut off and the next card peeks in. It replaces the unused top-pivot spec.
- Performance: positions, colours and rings are read only while drawing or in `graphicsLayer`; one D-pad step recomposes the chrome once, not per frame. No blur, shadow or gradient. **Smoothness on the Chromecast HD is not measured or observed yet.**

### M3.8 App identity

- Flavors removed: one id `app.dodora.dodostream.next` with build types `debug`, `e2e` (release-like, debug-signed) and `release`. `verifyReleaseSigning` guards `release` only. An installed `.dev` build is a separate app and can be uninstalled.
- `e2e:android:build --app native` builds `assembleE2e`. The Maestro runner rejects `--app native`, because its flows target the RN package. The unused `-Pdodo.e2e*` properties are gone.

### M3 verification

- Green: `dodoVerify` (including `:core:designsystem:desktopTest` 52 tests, `:shared:desktopTest` 6, `:core:data:desktopTest` 22), `:androidApp:assembleE2e` (R8), and the `verify:agent` phases native-conventions, native, typecheck, lint, format, Jest, android-prebuild, i18n-parity, whats-new-registry, maestro-flows, e2e-tools, e2e-addon-types and e2e-addon.
- Red, not caused by M3: `pnpm verify:ci` stops at `expo-deps`, and `expo-doctor` fails too: Expo published newer SDK 57 patch versions for the RN app. Left for a separate change.
- The gallery was also rendered headlessly at TV and phone size (`native/build/evidence/m3/headless-tv-phone.png`), which exposed the cut-off rail labels, an uneven colour grid and a misplaced tab bar preview, all fixed.
- Live on the Android TV 4K emulator (debug build, 1920 × 1080 at density 320): launch focus, rail, Back to the rail and out of the app, dialogs, picker, menu, push/pop, slider, Ember preset and error toast passed. Four defects were found, fixed and re-checked live:
  - The keyboard opened on focus. Compose ignores `showKeyboardOnFocus` on value-based fields, so `DodoTextField` now takes a `TextFieldState`. With the option off Compose also starts no input session, so center turns it on until focus leaves.
  - The open keyboard squashed the rail. Only the content now gives way to the IME.
  - The bottom sheet focused its drag handle. It now focuses the first control unless the content focuses one itself.
  - Back → rail → Right lost the item inside a list. The gallery list has its own `focusRestorer()`.
- Open: when center opens the keyboard, Android reports an IME inset of 0 until the first letter is typed, so Gboard can cover part of the field until then. Compose follows the reported value. Opening the keyboard on key release or with explicit `WindowInsets.ime` made no difference. Check on the Chromecast HD.
- Not checked live at this point: phone, Sapphire, Amethyst, touch taps on a text field, smoothness on the Chromecast HD.

### M3 UI kit completion and focus audit (maintainer request)

- New shared components: `DodoMediaRail` with `DodoSectionHeader`, "show all" and a matching skeleton, `DodoMediaListItem`, `DodoMessageState` (empty and error), `DodoTopBar`, `DodoSearchField`, `DodoChipRow`, `DodoValueRow`, `DodoBadge`, `DodoMetaRow`. Buttons take an icon and a loading state, icon buttons a tonal and a toggle form, cards a badge, watched mark, progress and long press. Cards are smaller on phones; content runs to the window edges and gets its gutters as `contentPadding`.
- Focus ring: the corner radius now grows or shrinks with the ring (`Outline.grownBy`). It used the control's own radius before, so ring and control were not parallel in the corners.
- Focus state layers and ripples were black outside a `Surface`, because Material 3's `LocalContentColor` defaults to black. `DodoTheme` now provides `onSurface`.
- `DodoSwitchRow`: the whole row is the focus target. The switch alone sat at the far right, and Down from controls on the left skipped the row.
- Rails, chip rows and tabs have a fixed focus entry (`directionalFocusEntry`): the item left before, else the first visible or the selected one. `focusRestorer(entry)` also redirected programmatic focus requests.
- `DodoSegmentedControl` is a tonal track with pill segments; the stock middle segments are square and got a square ring. Menu items are inset and concentric with the menu. The rings of row actions and of the search field's clear button stay inside their container.
- Compose shows focus indications only after key input. A tapped text field therefore shows its stock border in the ring colour, and headless renders of focus states must request `InputMode.Keyboard` first.
- Verified: `dodoVerify` (`:core:designsystem:desktopTest` 67 tests, `:shared:desktopTest` 7), `verify:agent --only native-conventions`, `:androidApp:assembleDebug`; headless renders of the gallery at TV and phone width with every control focused.
- Live on the Android TV 4K emulator (debug build, density 320): D-pad walk through the gallery from the presets to the overlays, long press of OK (opens the menu; releasing triggers nothing), menu, dialog, picker, bottom sheet, toast, typing and clearing a search, Emerald, Sapphire and Amethyst.
- Live by touch on the Pixel 9 Pro emulator (debug build): tabs, scrolling, chip row, segments, switch row, slider, tapping, typing in and clearing a search field, overflow menu, long press on a Continue Watching card, destructive dialog, picker, bottom sheet, error toast, pushed screen and Back, both landscape orientations. No focus ring stays behind after a tap.
- Found and fixed there: tab bar layouts ignored the display cutout in landscape and did not give way to the keyboard (`DodoNavigationScaffold`); the menu had the same tone as the rows below it and is now `surfaceContainerHighest`. Cutout and menu were rechecked live.
- Not checked live: the content giving way to a docked keyboard on the phone (Gboard on the emulator stays in its floating stylus mode, even with "Show on-screen keyboard" switched on), the new menu tone on TV, smoothness on the Chromecast HD.

### M3 steering review (maintainer)

- Accepted, including the flat look instead of glass that M3.3 left open for confirmation.
- Still open from M3: a docked keyboard on the phone, the menu tone on TV, "show all" by touch, smoothness on the Chromecast HD.

## M5: redesign

### M5 kickoff (maintainer)

- Principle: opinionated, just works, sensible defaults; recorded in [product-direction.md](product-direction.md#product-principles).
- Decided: History is a journal separate from the resume position; one My List with a model open for custom lists; Home rows can be moved, hidden and renamed, optionally; stream filters, "More like this" and downloads are in scope.
- Not in scope: ranking streams, live search against add-ons. All new ideas from the kickoff go to [roadmap.md](roadmap.md); none is part of the first version.

### M5 RN audit

- Added [redesign/rn-audit.md](redesign/rn-audit.md): current behaviour, weaknesses with `file:line`, tests and flows per area, the unmerged branches, and a verdict proposal for every setting. Source reading only; the RN app was not run.
- Corrected [rn-feature-inventory.md](rn-feature-inventory.md): downloads and `pending-watch-sync` exist only on `origin/feat/offline-downloads`; the parity tracking files no longer exist; boot order and settings routes match `src/`.
- Open for the checkpoint: downloads on TV, sync without modes, visibility of the player engine choice.

### M5 limits of the services

- Added [redesign/api-limits.md](redesign/api-limits.md) with sources.
- The open Trakt questions are settled from Trakt's own repository: single plays with IDs, playback positions, the 80 % scrobble threshold, related titles without a login.
- For the blueprint: both services count 80 % as watched, RN 90 %. The app and its texts stay neutral about sources.

### M5 checkpoint (maintainer)

- Accepted: the sketches for Home, Details, Player and stream selection; downloads on phone and tablet only; watched at the credits, else 90 %; two-way sync without modes; engine choice under "Advanced".
- Annoyances that became requirements: My List and History, late covers and missing episode labels, no attempt with the next stream, large files, live TV with odd times and progress in Continue Watching.
- Maintainer direction: design loading, storing, caching, history and sync completely anew.

### M5 blueprint and feature plans

- Added [redesign/blueprint.md](redesign/blueprint.md) and [redesign/data-architecture.md](redesign/data-architecture.md): two databases, a journal that only gains entries, one playback recorder, sync by comparison with the last known remote state, live TV as its own kind of playback.
- Every `plan/feature-*.md` has goal, scope, non-goals, slices and proof. New milestone: [data foundation](plan/feature-data-foundation.md), directly after the app shell. The answered rethink questions were removed from the plans.
- Differs from the migration plan: settings live in `user.db` instead of eight DataStores; `KeyedCache` is replaced.
- Causes of the annoyances were found by reading code. The buffer problem with large files is derived, not measured; the player milestone starts with measuring.
- Maintainer on large files: the app reacts slowly, for example the controls appear late after pressing pause. The player plan now has a limit for reaction time under load (100 ms), measured first.
- Open: four questions about Trakt that need a test account, and the device on which large files are slow.

### M5 steering review (maintainer)

- Released: blueprint, data architecture, feature order. Next is the app shell.

## Feature: App shell and navigation

### Slice 1: routes, panels and Back

- `AppNavigator` holds the selected tab and the back stack; both are saved, so they survive process death. Every route is registered in `RouteStateConfiguration`.
- A panel is a route (`PanelSceneStrategy`): a floating side panel on expanded windows, also on a phone in landscape, and a sheet on the others.
- Back on the tabs follows the **input**, not the window: with a remote it goes to the navigation, by touch to Home, then it leaves the app. Before, a tablet used by touch moved focus to the rail.
- Details, player and the other pages register their routes in their own feature; empty placeholder routes were not added.
- Verified headless: `:shared:desktopTest`, `:core:designsystem:desktopTest`. Not checked live yet.

### Slice 2: focus per screen

- `DodoScreenFocus` replaces `FocusMemory`, `initialFocus` and `restorableFocus`. It holds the first target and the last focused item of a page, tab or panel, survives process death, and is not snapshot state, so moving focus recomposes nothing.
- A focused item that is removed, or is gone on return, hands focus to the item in its place. Late content takes focus only while the screen has had none.
- Tabs keep scroll position and focus while another tab is shown. A tab chosen in the rail leaves focus in the rail; Right returns to the item left on that tab.
- Limit: when a whole row disappears together with its last item, focus falls back to the first target of the screen. Moving to the next row belongs to Home, where such rows exist.
- Verified headless: 7 new tests in `ScreenFocusTest`, one in `AppNavigationTest`. With the neighbour logic switched off, three of them fail as expected.

### Slice 3: messages, states and the "…" menu

- Done before the boot sequence, because that reports damaged settings through a message.
- `AppMessages` is the one place for messages: the newest replaces the one on screen. A message with undo stays 7 seconds (start value), others 3.
- With a remote, "Undo" takes focus, because it could not be reached otherwise. Leaving it by any direction returns to the exact item. The first version used the spatial search and landed in the rail; the test found it.
- Offline is said once, after two seconds. A network without internet counts as online, because add-ons can run at home.
- `DodoLoadContent` covers loading (skeleton after 200 ms), empty, failed and ready; `DodoNotice` is the quiet line for a missing part; `DodoMenuAnchor` gives cards their "…" menu.
- Verified headless: undo, focus return, offline and state tests; Android sources compile. Not checked live yet.

### Slice 4: boot

- `start.json` is the small settings file. It holds only the theme so far; the active profile joins it with the Profiles feature.
- The file is read in `DodoApplication`; `MainActivity` holds the first frame until it is there, so the app never shows the wrong theme first. No splash library was added.
- A damaged file gives defaults, is replaced on disk and is reported once as a message. An unreadable file also gives defaults.
- Test tags are resource ids on Android, for agent-device.
- Verified: `StartSettingsRepositoryTest`, two new cases in `AppNavigationTest`, `dodoVerify`. Not checked live yet, including the held first frame.

### Slice 5: end-to-end tests on the desktop target

- Maintainer decision (2026-12-22): DodoStream Next does not use Maestro. Two native flows were written and removed again; they never ran on a device and repeated what the desktop tests show faster. The RN flows stay as they are.
- `AppTest` runs the real app with the real `appModule`; before, the tests had their own small wiring. Only network, player, connectivity and window are replaced. Requests are recorded, and a test checks that starting the app sends none.
- `assertScreenshot` compares home, gallery and panel on TV, tablet and phone with reviewed images. Copy is fixed to English.
- Robolectric now covers the start of the real application and activity, and `AndroidConnectivity`.
- Dialogs, sheets and menus are windows of their own on Android and hid their test tags; `Modifier.windowTestTags()` shows them to agent-device.
- Maintainer feedback on the first screenshots: the buttons in panel and sheet looked misplaced. `DodoPanelContent` now gives them one width below title and text, and the title sits closer to the sheet's handle.

### Slice 6: live check on TV and phone

- Checked with the `e2e` APK through agent-device on `Android_TV_4K` and `Pixel_9_Pro`. Evidence is in `build/evidence/app-shell/`.
- TV: rail, gallery, card menu by holding OK, remove with undo, panel, page from a panel, and Back to the launcher.
- Phone: tabs, theme kept after a restart, landscape and back, sheet with page, card menu by long touch, remove, Back to Home and out of the app.
- Found and fixed: after undo, focus stayed on the neighbour; now it returns to the restored card unless the user has moved on.
- Found and fixed: the focus ring of "Undo" touched the message text.
- Found and fixed: Back from a page opened by a panel ended in the rail, because the gallery's panel button had no `screenFocus` id. The desktop test stopped one step too early and now goes back to the button.
- Found and fixed: undoing the removal of the first card by touch left it out of sight, because the row held on to the next card. `DodoMediaRail` now shows a card that is inserted at its first visible place.
- Not checked live: process death by Android (only simulated headless), the offline message, a damaged settings file, and speed on weak TVs. The held first frame was not observed frame by frame.

### Review notes

- Rows measured on the desktop target at TV size: focus moves card by card, the row scrolls only when the focused card would come closer than about 34 dp to an edge, and the ring is whole on the first, middle and last card. Up and Down keep the title of the row visible.
- Maintainer: a card cut off on the left while the last one has focus is fine.
- Known gap, planned for Home: if a row changes while one of its cards has focus, that card can move to the edge and its ring is cut off. Seen live before the undo fix.
- Added [test-setup.md](test-setup.md) at the maintainer's request: several add-ons at once, real Trakt and Simkl accounts. Concept only, nothing of it is built.
- Changed on the maintainer's wish: in `DodoMediaRail` the focused card stays in the second place until the row ends, then focus moves on to the last card. Up and Down bring every rail to rest with its title 40 dp below the top.
- `scrollsAsWhole` replaces `bringIntoViewOnFocus`: Compose mixes the grown position of a focused card with its normal size, which shifted rails by 6 dp.
- Home plan extended: a more impressive hero, details after staying on a card, a trailer as an attempt.
- Checked on the desktop target only; not yet live on a TV.

### App shell steering review (maintainer)

- Accepted on 2026-12-22.
- Still open, postponed by the maintainer: the live check of the new row scrolling on the TV emulator.

## Feature: Data foundation

### Preparation (maintainer, 2026-12-22)

- Approved: [data-format.md](redesign/data-format.md). Libraries per profile, no Android backup, a daily copy only if easy, data safe from the acceptance of this milestone.
- User feedback about anime seasons researched with real answers: [anime.md](redesign/anime.md). It corrected the merge rule of the data format.
- Hero direction A chosen from three [sketches](redesign/hero/README.md). A second round with a lower stage and smaller posters shows more than one row; the maintainer approved it as drawn. It is built once the data layer stands, not ahead of it.
- Test against productive add-ons added as slice 8; the maintainer supplies the list.

### Slice 1: databases (2026-12-22)

- SQLDelight 2.4.1 builds with Kotlin 2.5 for Android and desktop, with warnings as errors. Room was not needed.
- SQLDelight's compiler knows `new` in triggers only in lower case and not inside a subquery; both triggers were rewritten.
- `UserStore` is the one way to `user.db`: writes one after the other in one transaction each, reads beside them, opened on first use away from the main thread.
- Migrations: the build compares the tables of every committed schema; `UserMigrationTest` opens a filled file of every version and checks that no row is lost.
- A damaged `user.db` is kept aside, the app starts empty and says so once. A damaged or outdated `cache.db` is replaced silently.
- Android backup and device transfer are off. No daily copy yet; it comes last, if easy.
- Verified: `dodoVerify` successful; Android's drivers in Robolectric on API 26 and 35 (write-ahead log, `synchronous=FULL`, foreign keys, damaged file). A test change of a table without a migration failed the build, then was undone.
- Not verified: SQLite 3.18 itself, because Robolectric brings its own version; anything on a device.

### Test add-ons (2026-12-22)

- Added [`packages/test-addons`](../../packages/test-addons/README.md): twelve local add-ons on ports 8770 to 8781 with an invented catalogue, own artwork and clips made by `ffmpeg` on request. TypeScript with the SDK's types; only `broken` leaves them.
- They replace the RN fixture as `main` for this app. `packages/e2e-addon` is unchanged and can run beside them.
- New cast member `anime`: separate titles per season, renumbering by start option, contradicting references.
- Verified: typecheck, 63 protocol tests, ESLint and Prettier for the package; 19 tests of `packages/e2e-addon`. Playback was checked with `ffmpeg` only.
- Not verified: installing and playing in the app or on a device. `ffmpeg` reports "Packet corrupt" between HLS segments; check this in ExoPlayer at the first live test.

### Slices 2a, 2b, 3: scripted add-ons, requests, cache (2026-12-22)

- Slice 2a: `ScriptedAddons` and `LineUps` (`normal`, `rough`) in `:core:data` `desktopMain/testing`. In-memory Ktor mock engine; behaviour depends only on request and count; delays run on the test clock. `AppTest` takes `addons` instead of `answer`.
- Slice 2b: `RequestLayer` orders by importance, allows 4 requests per host and 8 in total, and shares identical requests, which end only when nobody waits. The last two places are kept for hosts without a running request and for opened content, so silent add-ons cannot block the rest.
- Three tries in total for connection errors, 5xx and 429; timeouts are not repeated. `Retry-After` above 10 s becomes a rest (at most 1 h). Three failed requests in a row rest an add-on for 5 min; offline failures do not count.
- `RequestError` replaces `StremioApiError` and never contains an address.
- Slice 3: `ResponseCache` on `cache.db` (gzip, 100 MB, longest unused first, last use written at most hourly). Failures are retried after 1, 2, 4 … 60 min while observed. Streams and subtitles stay in memory.
- "Nothing found" never replaces a usable answer. An unreadable answer is not stored.
- `StremioQueries` builds requests and reads answers tolerantly: unusable entries and fields are dropped one by one. `KeyedCache` and `StremioRepository` deleted.
- `cache.db` table unchanged, `CACHE_VERSION` stays 1.
- Verified: `dodoVerify` successful; `native-conventions` passed; five deliberate faults in cache and request code are each caught by a test (one needed a new test).
- Not verified: real add-ons, devices, the new cache queries on Android's SQLite, start values on the Chromecast HD.

### Slices 5, 6: journal and recorder (2026-12-22)

- Slice 5: pure rules in `:core:model` `rules/` (watched mark, episodes to mark, bulk times, Continue Watching); `JournalStore`, `ListStore` and `JournalQueries.sq` in `:core:data`. Marking, unmarking, removing, hiding and My List are one transaction each with their outbox rows.
- Slice 6: `PlaybackRecorder`, `PlaybackReporter` and `PlaybackQueries.sq`. One recorder is one player session; a viewing counts once per session and episode.
- Undo finds its rows by a stamp that is unique within the title, so two actions in the same millisecond stay separate.
- A position older than a play of the same episode is ignored (`data-format.md` section 2).
- Movies and series share one Continue Watching query. Anime titles of the same IMDb show appear once.
- `CreditsReached` became `CreditsFound(start)`: the recorder must know the credits before 90 % is reached.
- Withdrawing a report deletes unsent outbox rows; `unclear` ones turn around and are looked up first. Channels in My List are never reported.
- A failed save does not stop playback: one message, then a retry at most every ten seconds or at the next pause, seek or exit.
- Verified: case tables; 60 random journals against a naive Kotlin version (four deliberately broken queries were detected); app death after every step and at every statement; query plans without a journal scan; full `dodoVerify`.
- The plan test found that `play` has no complete index starting with `title_id`; queries that include removed plays must also name the profile.
- Not verified: real devices, a real player, SQLite 3.18 itself, volume (slice 7).
- Follow-ups: clock with the build time as its floor, start-up clean-up (`forgetRemovedPlays`, expired stream URLs, unused titles), one of two duplicate "watched elsewhere" queries, sync must set `unclear` before sending.

### Slice 4a: titles, merging, anime (2026-12-22)

- `TitleStore`, `TitleMerge`, `TitleEpisodes`, `TitleQueries.sq` in `:core:data`; title and episode types, `FieldMerge` and `Matching` in `:core:model`. No table changed.
- IDs carry a scope (show or broadcast block). Different scopes, or two IDs of one database, never share a title.
- Maintainer decision (2026-12-22): that split applies to series only. All IDs of a movie mean the same film, so an anime movie from Kitsu and Cinemeta merges once one answer names both IDs.
- Merging moves every table with its own statement, so SQLDelight notifies all observers. Tests check table coverage against `sqlite_master` and notifications per table.
- Renumbered lists are matched by external episode ID, then same number with same real name, then unique release time. An unclear match keeps the old list, or both titles when merging.
- An IMDb or TMDB place is derived from a video ID only if the add-on lists the show under that same ID.
- Placeholders are stored with `released_at = 253402300799000`, because NULL counts as released.
- Verified: `dodoVerify`, 80 new tests. Not verified: real add-ons, devices, volume.
- Follow-ups: Downloads must delete files without a row. Simkl's `remote_key` contains an episode key and is not renumbered; decide in the Simkl milestone. "Watched through another title" covers library titles only.

### Home hero, built ahead (2026-12-22)

- Added `DodoStagePage` to `:core:designsystem`: a hero that shrinks into a pinned stage with a remote, and a freely scrolling page with a swipeable hero for touch. Input mode and window size choose the layout; there is no device flag.
- One progress value drives picture, text and rows in draw and layer phases only. A crossfade holds at most two large pictures, decoded for 1280x720 on the pinned stage.
- The stage follows a card after 700 ms of focus. Until then the previous title stays.
- Titles without a background get a dark field in the poster's main hue. Logos too dark for the canvas are replaced by the name.
- Home uses invented titles in the Dev channel only; release keeps the empty state. Sample artwork is packed into `debug` and `e2e` assets, not `release`. The sample text is still compiled into shared code.
- `AppTest` now moves focus with unused arrow keys like Android, loads pictures synchronously, and can switch to touch mode.
- Verification: `dodoVerify` passed, including 14 `HomeTest` flows at TV, tablet and phone size and 7 new design-system tests. Screenshots were compared with the approved mockups. No device check yet.
- Follow-ups for the device check: smoothness on Chromecast HD, holding OK twice in a row on the hero and on cards, a release APK without `home-sample` assets, and the spacing of the hold hint.

### Merge of the parallel slices (2026-12-23)

- The maintainer approved merging the four branches. One conflict, in the imports of `AppTest`.
- Two queries existed twice. "Watched elsewhere" stays in `JournalQueries.sq`, forgetting removed viewings in `TitleStore.cleanUp`.
- Hero: more room between description and row title; the stage is 156 dp high instead of 150, and the next row still shows more than half of its posters.
- Maintainer decision: a labelled Details button beside the main action replaces the hint "Hold OK for more". Right passes it on the way to the next title; from the rows and the navigation focus always lands on the main action. Holding OK still opens the menu.
- `AppStartTest` now fails on an error while composing. Before, such errors ended only in its log. It draws with Robolectric's native graphics, because the simplified ones cannot create the bitmap that samples a logo.
- Verified: `dodoVerify` on the merged state; the six changed TV screenshots were looked at.
- Not verified: anything on a device.
- Follow-ups: call `TitleStore.cleanUp` at start; a clock that is never earlier than the build; both belong to slice 4b.

### Home hero after the first test on a TV (2026-12-23)

- The maintainer ran the `e2e` build on an Android 14 TV box (armeabi-v7a). It feels smooth; there are few rows and no pictures from the network yet.
- Left and Right no longer change the title. Upright dots at the right edge take focus; Up and Down on them turn the title without an end, OK returns to the main action.
- Focused cards grow by 3 dp instead of 6 dp on each side, so the ring stays clear of the row title.
- The rail shows only icons and is 72 dp wide instead of 104 dp. With focus the labels open over the content, which does not move.
- The stage follows a card after 450 ms instead of 700 ms.
- Fixed: a menu opened by holding OK got the repeats and the release of that press and clicked its first item. A press now counts only if it begins in the menu.
- Fixed: after such a menu the next hold on the same control did nothing, because the control never got the release.
- Fixed: Android can focus the navigation when the window opens. The page takes the first focus now.
- `HeldKeyTest` sends real Android key events to the real activity. It fails without the menu fix.
- Verified: `dodoVerify`; all changed screenshots were looked at.
- Not verified: these changes on a device.

### Slice 4b: filling and artwork (2026-12-23)

- `Filling` loads missing and outdated titles in the background: two at a time, at most 200 in 24 hours for all profiles together.
- Order: never loaded before outdated; then half watched, My List, latest in History. Outdated series can no longer use up the day before new titles get their covers.
- Being offline and a resting add-on do not count as a failed try. A change of the add-ons asks again for every incomplete title.
- An add-on is asked with whichever known ID it accepts. `supportsResource` now respects the types and ID prefixes of a single resource; before, it ignored them.
- Pictures have two disk caches: 250 MB for catalogs, 100 MB for the library. A card of the library passes its address through `libraryArtwork`. In memory a picture exists once.
- `TitleStore.cleanUp` runs at start. The clock is never earlier than the last commit of the build.
- **Not running in the app yet:** `Filling.run` needs the active profile, which the Profiles slices bring. It must run only while the app is visible and stop during playback.
- Follow-up: "visible cards first" comes with the first screen that shows library cards.
- Not verified: devices, real add-ons.

### Merge of volume, stream attempts and profiles (2026-12-23)

- The maintainer approved merging the three branches. One conflict, in `App.kt`.
- `LibraryUpkeep` runs `Filling` for the active profile while the app is visible.
- **Volume (slice 7):** with 20,000 plays and 1,000 titles, `continueFacts` read the episode references of all titles for every title. Fixed in the query; finished titles are now left out in SQL. Median on the desktop 6.9 ms.
- Continue Watching may take 140 to 210 ms on a Chromecast HD (estimate); the target is 50 ms. The measurement is prepared in `volume-measurement.md` and needs the maintainer's device.
- **Stream attempts (Stream selection, slice 3, ahead of its milestone):** pure rules in `core.model.attempts` with a simulated engine. Start values chosen there: 3 seconds for a slow add-on earlier in the list, 60 seconds of steady playback before a failure gets five new attempts.
- Open for the Player: a router without internet counts as online, so working streams get marked as failed; constant short stalls never offer "Try another".
- **Profiles (slices 1 to 3, ahead of the milestone):** store, setup, picker and switcher. `start.json` holds a copy of the profiles for the first frame; `user.db` is the truth. Avatar choice moved from the editor to creation at the maintainer's request.
- The add-on step of the setup is still a stand-in that installs nothing.
- Not verified: devices, German and Portuguese on screen.

### Add-ons, slices 1 and 2: protocol fields and installing (2026-12-23)

- The maintainer asked to continue with the next steps. What is left of the data foundation needs their add-on list and the Chromecast HD, so Add-ons begins.
- `AddonStore` replaces `AddonsRepository` and `addons.json`. Add-ons live in `user.db`, per profile and in order. The address is the identity, so two settings of one add-on stand side by side.
- An address is taken as people paste it: without a scheme, as `stremio://`, as the add-on's page or its `/configure` page.
- The setup installs for real with one request. It names three errors: nobody answers, offline, and an add-on that must be set up on its own page first.
- An app flow proves the chain: install in the setup, then a title of that profile gets its name from the add-on.
- The model reads `bingeGroup`, `proxyHeaders` and `defaultVideoId`. The unused helpers for stream identity from RN are gone; `core.model.attempts` replaces them.
- Deferred: `ContentSource` comes with the first screen that reads from it, `isLive` and the programme fields with channels.
- Not verified: devices, real add-ons.

### Add-ons, slices 3 and 4: order, state and health, without the page (2026-12-23)

- `AddonStore` switches, reorders and removes per profile. A removal can be undone with place and state. The add-on itself goes at the next start, when no profile uses it.
- `RequestLayer.health` replaces `unreachable` and also names the add-ons that answer. `AddonStore.watchHealth` stores it, so "not reachable since" survives a restart.
- `retry` asks an add-on that rests at once.
- Manifests older than a day are loaded again in the background while the app is visible, one after the other. A new catalog of an add-on then appears by itself.
- Next: the page to manage add-ons. Its look needs the maintainer's agreement first. Then slice 5, merging.

### Add-ons: one installation for everybody, and the page (2026-12-23)

- The maintainer decided: add-ons are installed once for the app, and each profile chooses what it uses. This replaces the order and removal per profile of slice 3. The tables stay as they are: every profile has a row with the same place, `enabled` says who uses the add-on.
- The page opens from the panel behind the avatar until there are settings. A press on an add-on opens one panel with everything: who uses it, try again, move, change setup, remove for everybody.
- Installing turns the panel into the new add-on, so the next press gives it to somebody else. A new profile gets a page with switches, preset with the add-ons of its creator.
- Moving: with the remote, Up and Down carry the row, OK puts it down, Back cancels. With a finger, a handle at the end of the row. `DodoReorder` in the design system handles both.
- "Change setup" opens the add-on's own page in the browser and takes the new address. Place and users stay.
- The maintainer wants no explaining texts in the UI. The subtitles of the setup and the profile form are gone.
- Test limit: on the desktop, arrow keys reach only the main window. Moving between the controls inside a panel is checked on the TV emulator, see the next section.
- Verified: `dodoVerify` and `:androidApp:assembleE2e`; app flows for installing, sharing, moving with remote and finger, removing with undo, and a new profile; all new and changed screenshots were looked at.
- Not verified: devices, real add-ons, loaded logos, German and Portuguese on screen. "Change setup" is tested in the store only, not through the page or with a browser.

### Settings, and the add-ons page on the TV (2026-12-23)

- The maintainer decided: Settings is a primary destination and holds the add-ons page. The panel behind the avatar shows profiles only. Settings lists a page once it exists, so for now that is Add-ons with the names of what is installed.
- Wording: "Install add-on" and "Configure" replace "Add an add-on" and "Change setup", in all three languages. The setup page says "Install your first add-on".
- Fixed: the official SDK leaves out `configurable` once the address carries settings, and it has no `/configure` page below them. "Configure" therefore disappeared after the first use. `isConfigurable` and `setupPage` in `core/model` now recognize the JSON in the address.
- Verified on the Android TV emulator with the remote and three test add-ons: installing in setup and from the page, a wrong address, who uses it, a new profile, moving, removing with undo, configuring with a new address, restart, Back from the panel to the rail, and focus back on the avatar.
- Observed: without a browser, Android TV answers "Open website" with its own short message. A QR code for the phone would be the better way on a TV; it belongs to the remote control feature.
- Verified headless: `dodoVerify`, `:androidApp:assembleE2e`, native conventions; every changed screenshot was looked at.
- Not verified: phone and tablet devices, real add-ons, the offline state on a device, German and Portuguese on screen.

### Add-ons slice 5: merging (2026-12-23)

- Field merging, episodes from one add-on and uniting titles by a shared ID already came with the data foundation. What was missing: a changed order reached known titles only at their next renewal, up to a week later.
- `AddonStore` now marks the loaded titles of every affected profile as due in the transaction that changes the add-ons: a new order, switching on or off, removing, or another address. An add-on that only joins at the end is asked for incomplete titles alone, as before, now for every profile.
- `Filling` merges them from stored answers while those are fresh. Such titles cost no request and do not count for the 200 titles a day.
- Open: catalogs and search results that name one movie twice are united by the screens that show them (Home, Search); neither reads add-ons yet.
- Limit: an add-on that was never asked and moves to the top is asked for all titles, at most 200 a day.
- Verified: three new cases in `FillingTest`, `dodoVerify` and `:androidApp:assembleE2e`. Nothing on screen changes yet, so there was no device check.

### Home from real catalogs (2026-12-23)

- The maintainer set the order: Home, Media details, Stream selection, Player, until the first film plays. Library and Search follow.
- Home shows the catalogs of the profile's add-ons, Continue Watching and My List. The sample titles are gone from the app; the tests serve them as the scripted add-on `Cinema`.
- `CatalogStore` and `DetailsStore` read through the response cache. `HomeViewModel` is the first ViewModel; it belongs to the tabs page and survives a change of tab.
- Three rows load at the start, further ones when a row two places before them appears. A second start with fresh answers sends no request.
- A catalog with the same type and titles as an earlier one is left out. Rows of one name say Movies or Series, and the add-on only if that is not enough.
- The hero is chosen once from the first two catalogs in turn, after both answered or after three seconds, and keeps its order from then on.
- Staying on a card loads a missing description once. What a catalog already said about a title in Continue Watching or My List is used without a request.
- An add-on that fails is named in one line at the end with "Try again". If nothing else is there, the page says so.
- Fixed in the design system, found by the new tests: focus was lost when the focused button left with its message; Down in the last row jumped to the avatar in the rail; a row that arrives above the first one stayed hidden below the hero; late content took the focus from a user in the rail; without a hero nothing had the first focus.
- Opening a title still answers with the placeholder message until Media details is built.
- Verified: `dodoVerify`, `:androidApp:assembleE2e`, native conventions; every changed screenshot was looked at.
- Not verified: devices, real add-ons, German and Portuguese on screen.

### Media details (2026-12-23)

- Opening a title on Home shows its page: picture, one main action, My List, "…" for marking, then seasons, episodes, cast and crew, trailers. All windows share `DodoTitlePage`; episodes are a rail everywhere and open at the next episode.
- `mainAction` in `core/model` decides between play, resume, watch live and wait. A title without a release day counts as released. A fully watched series starts again from its first episode.
- `JournalRepository.journal` gives everything a page needs to know about what was seen, read in one transaction after each write.
- The opened title goes through the library first, so Continue Watching and My List know its cover and episodes without another visit. Opening costs one request per metadata add-on, a second look none.
- Marking works for an episode, a season and the whole title, each with undo. Undo now runs in the message host and still works after the page is gone.
- If no add-on can describe a title, the page says so with "Try again". A movie can still be played; a series offers no play button without its episodes.
- The button says "Resume" instead of the blueprint's "Continue", as Home does.
- Trailers open in the browser or the YouTube app.
- Fixed in the design system: a rail with another `focusId` opens anew, so a season starts at its own first episode. On touch, the back button turns into a bar with the name once the picture has left.
- Tests no longer load pictures from the internet.
- Verified: case table for the main action, page flows with remote and finger, `dodoVerify`, `:androidApp:assembleE2e`, native conventions; every new screenshot was looked at.
- Not verified: devices, real add-ons, opening a trailer, unreleased titles and channels on screen, German and Portuguese on screen.

### Stream selection: the list and its filters (2026-12-23)

- Playing from the page of a title opens a panel with the streams, a sheet on compact windows. "Choose stream" in the "…" menu of the title and of every episode leads there too.
- `StreamStore` gives every add-on with streams its place from the start, in the user's order. Each fills its own place; one that fails says so with "Try again", one without streams is left out. One request per add-on, kept in memory only.
- `listStreams` in `core/model` keeps order and text of the add-on. A stream is found again by its torrent, its YouTube ID or a fingerprint of its address, so the database never holds an address as a key.
- Resolution and size are read from the text, because the protocol has no fields for them. A filter is offered only if it separates something. Streams that do not say follow under "Not specified". Filters stay for the series (`series_choice`).
- Links that open another app carry a sign and open by hand. Torrents answer with a message.
- `ResponseCache.renew` asks an add-on again although its answer is fresh, for a link that no longer works.
- Not supported yet: streams that an add-on puts into the metadata instead of answering a request for them.
- Choosing a stream answers with a message until the player exists.
- Verified: unit tests for reading, filters and keys; `StreamStoreTest`; panel flows on the TV window; `dodoVerify`, `:androidApp:assembleE2e`, native conventions; the new screenshots were looked at.
- Not verified: devices, real add-ons, German and Portuguese on screen, opening an external link.

### Player: the first film (2026-12-23)

- The main action of a title plays at once if a stream is remembered for the video or for the series, and opens the list otherwise. A stream picked in the list plays. Back leads to the page playback was started from.
- `PlaybackSession` carries out `StreamAttempts` with the engine, the add-ons and the recorder. It lives in the ViewModel of the page, so the screen may come and go. `Playback` allows one session at a time, because two players are too much for a weak TV, and keeps the marks of streams that did not play until the app ends.
- When no stream is left, or after "Choose myself", the list opens instead of the player, with "Did not play" on what failed and the focus on the first other stream.
- `PlayerEngine` separates what changes rarely (`state`) from the time (`clock`), which only the bar reads. It reports how much data arrived, so a slow stream is not taken for a dead one.
- Media3 sends the headers of a stream, sorts its errors by what the next attempt can do, pauses for other apps that play sound and for unplugged headphones, and returns to the live edge after a long pause.
- `DodoPlayerControls` exist from the first picture on and only appear and disappear while drawing. Hidden: OK pauses, left and right look for a place, up and down show the controls. Several quick steps are one jump. Media keys work.
- "Try again" after a lost network stays a press, as the blueprint says; the button can always take the focus.
- The simulated engine follows a script per address and runs on the clock of the test.
- Not in this slice: statistics, buffer by bytes, libVLC, chapters, audio and subtitles, next episode, live window.
- Verified: `PlayerTest` (choose, resume without a request, next stream, all fail, silence, no network, remote), `Media3PlayerEngineTest`; the new screenshots were looked at.
- Not verified: real playback, reaction with large files, devices, German and Portuguese on screen.

### Home starts playback (2026-12-23)

- "Play" and "Resume" in the hero and a press on a card of Continue Watching start the player, without the page of the title in between. Without a remembered stream the list opens over Home. The menu of the card and "Details" in the hero lead to the page.
- A series nobody has begun still opens its page, because Home does not know its first episode and asking for it would cost a request before the press is answered.
- Verified: `PlayerTest` (Continue Watching with and without a remembered stream), the adapted Home, Details and stream tests, `dodoVerify`.
- Not verified: devices.
- The app tests wait for the threads of the database before they delete its directory. A read that was just cancelled could still write into it, which once failed a profile test.

### The first film on real Android (2026-12-23)

- Checked with the e2e build and the test add-ons on the emulators Android TV 4K (Android 14) and Pixel 9 Pro (Android 17). What was found is fixed below.
- **Add-ons in the home network:** Android 17 lets such requests end in silence unless the user allowed them (`ACCESS_LOCAL_NETWORK`). The app asks when somebody installs an add-on with a home address, and names the reason when it was refused. An address without a scheme gets http there, https everywhere else. A device that takes over installed add-ons without the permission is not asked again yet.
- **Too short:** a stream that ends before the place playback goes on from is not the film. It counted as watched to the end; now the next stream follows at the same place, and nothing is saved.
- **Another stream during the film:** the player that left took the whole screen, the landscape and the screen lock away from the new one. `VideoWindow` counts both.
- **Refused files:** 4xx except 408 and 429 is asked for once instead of four times. Segments of HLS and DASH keep the patience of Media3.
- **Known fault of the emulators:** when HLS changes from 720p to 1080p, the picture is torn or cropped. Their decoder (`c2.goldfish.h264.decoder`) does not survive the change of size; with a fresh decoder the picture was right. The app keeps reusing the decoder, because that is what makes the change seamless. To be checked once on a real device.
- Verified on the TV: play, pause, seek, back, resume, choose another stream, five broken streams in a row, relaunch. On the phone: setup, refusing and allowing the home network, Home, sheet and panel of streams, touch controls, MKV, a stream with its own headers, a stream that is too short, 403, Continue Watching.
- Verified by tests: `ManifestTest`, `AddonStoreTest`, `StreamRetriesTest`, `PlayerTest` (too short, whole screen), `dodoVerify`, `:androidApp:assembleE2e`, native conventions.
- Not verified: the fixes on the TV, sound, 4K HEVC, real devices, real add-ons, large files, German and Portuguese on screen.
- Follow-ups: `stremio://` links from other apps are not handled yet.

### Player: the next episode (2026-12-23)

- 30 seconds before the end the picture shrinks, and the next episode stands beside it with "Play now" and "Keep watching". It starts by itself when the current one ends. The countdown is the time left in the video, so it rests while the video is paused or loads, and no scene is cut off as long as nobody marks the credits.
- "Keep watching", Back or a tap on the small picture bring the whole picture back. Then nothing follows, and the player closes at the end.
- "Next episode" is also in the controls all the time. An episode left early keeps its place.
- `PlaybackSession` changes the episode itself: same player, same page, no navigation. Everything that belongs to one video lives in `Video` and ends with it, so a late answer cannot reach the next episode; attempts are numbered on through the session for the same reason.
- `episodeAfter` in `core/model`: the next released episode nobody has seen, or the following one when a series is watched again. Specials follow only specials.
- The next episode takes a stream of the same `bingeGroup`, then the others in list order. Its add-ons are asked once each when the offer appears, not earlier.
- The offer waits while somebody uses the controls. It never comes before the episode counts as watched, which matters for very short videos.
- Verified: `NextEpisodeTest`, three new flows in `PlayerTest` (offer, requests and start; stay; start early and choose another stream), `dodoVerify`, `:androidApp:assembleE2e`, native conventions; the new and changed screenshots were looked at.
- Not verified: devices, above all how smoothly the video shrinks on a weak TV; German and Portuguese on screen.
- Follow-up: after process death the player opens the episode playback was started with, not the one that was playing.

### Player settings (2026-12-23)

- Settings lists Playback and Subtitles before Add-ons. Playback: match frame rate, start first stream, languages for audio and subtitles, subtitles off. Subtitles: preset and size with a live preview; font, colors, opacities and position under Advanced.
- `SettingsStore` keeps values per profile, and match frame rate per device. Defaults are not stored, so better defaults reach people who never chose. A damaged value falls back only for itself.
- An empty list of languages follows the device; `subtitleLanguages == null` means off. The order in which languages are pressed is their order of preference.
- An adjusted preset shows as not chosen, and pressing it resets the look. Size and position survive.
- `DodoSubtitles` scales with the height of the picture and does not depend on the player.
- Verified: store and damaged values, flows on TV with remote and phone with touch, reviewed screenshots.
- Not verified: devices, German and Portuguese on screen, Android fonts and outline, speed on a weak TV. The player does not use the values yet.

### Audio and subtitles: rules, data and panel (2026-12-23)

- `core/model` picks both tracks at the start from the languages and what the series remembers, reads SRT and WebVTT, and finds the lines for a moment. `TrackLanguage` understands what files and add-ons send, including `pt-BR`, `es-419` and `zh-Hant`.
- `SubtitleStore` asks the subtitle add-ons and loads files; `TrackChoiceStore` remembers the choice per series. Table files are unchanged.
- The panel shows a language as one line with the best subtitle; more of them open in place. Delay is in the same panel.
- The test add-ons answer with subtitles, good and broken ones.
- Verified: unit tests for rules, parser and stores, `TracksPanelTest`, reviewed screenshots.
- Not verified: devices, real add-ons. The player does not open the panel yet.
- For connecting it: if subtitles are off and nothing is remembered for the title, `startSubtitles` is not called, because an empty list could still show forced subtitles.

### Library: My List and History (2026-12-23)

- Two tabs, read from the database alone; opening My List sends no request to an add-on (tested). Downloads can follow as a third `LibraryTab`.
- **My List:** posters with their state ("New", "S2 E4 next", "Up to date", "Watched", time left), four orders, search, and filters shown only when they separate something. The order is chosen once per visit, so nothing moves under the user.
- From three finished titles on (start value) a quiet line offers to clear them up, with one undo. A running series that is up to date is never cleared.
- **History:** timeline by local day; episodes of a series on one day form one entry that opens in place. Search, kind and period. 100 entries per page.
- Single entries, a day of a series, the last 24 hours or seven days are removed with undo; everything only after a confirmation. Manual marks stay.
- The badge says "New" instead of "New episode", which does not fit a poster. Cards grow with focus only in keyboard mode, like the ring.
- Continue Watching shows season and number also when the episode has no name.
- Fixed: a day with more episodes of one series than a page stopped the loading of older entries.
- Verified: flows with remote and touch including undo, reviewed screenshots. On the volume test library (14,951 entries, on the Mac): first page 0.6 ms, 2,000 entries 10 ms, My List 2.3 ms.
- Not verified: devices, on-screen keyboard, scrolling on the Chromecast HD, 12- and 24-hour clock on Android, the check with 100 imported titles.
- Known limit: My List ignores episodes watched through another title (anime in another numbering).

### Search and catalogs (2026-12-23)

- Typing sends no request: suggestions come from recent searches, My List, History and stored catalogs. Recent searches can be deleted, with undo.
- Submitting asks each searchable catalog once, three at a time; a new search cancels the old one. One entry per ID, grouped by kind. Add-ons without an answer are named, with "Try again".
- "Show all" on Home opens a catalog as a grid with pages and genres. Rows with more pages or genres stop at 20 cards, so "Show all" stays within reach.
- Add-ons do not state their page size, so the first page sets it; up to three missing titles are rounded up to the next ten. Paging ends with a page under half that size or one that brings nothing new.
- `DodoTopBar` is one focus group; otherwise Up from the grid skipped the genres and landed on Back.
- Verified: rules, stores, flows with remote and touch including the request counter, reviewed screenshots.
- Not verified: devices, on-screen keyboard, real add-ons, speed on a weak TV, the scroll position of Home after Back on a phone.
- Limits: catalogs that require a genre cannot be reached from Home. Old manifests with `extraSupported` and `extraRequired` are not read, so their search, pages and genres are missing.

### Four branches together (2026-12-23)

- One `languageName` for settings and panel, with region or script (`pt-BR`). The empty page for unbuilt destinations is gone.
- The RN player fork was read completely; what it does and where it goes is in [feature-player.md](plan/feature-player.md#what-the-rn-player-fork-does).

### Audio, subtitles and settings in the player (2026-12-23)

- `PlayerEngine` tells which tracks the file has, changes them, and hands out the text of the chosen one. `PlaybackTracks` applies the rules once per stream; its work ends with the video.
- Add-ons are asked for subtitles only if the rules need them, or while the panel is open. A subtitle file that cannot be loaded is skipped if it was picked by itself; picked by hand, it stays and says so.
- A choice of sound, subtitles or delay counts for the whole title. Changing the sound decides about the subtitles again, as long as nobody chose any.
- "Start first stream automatically", the languages and the look of the subtitles from Settings are in use.
- Subtitles stand above the visible controls. In a tall window they stay in the picture, because the controls lie below it.
- Subtitles that are pictures (PGS) are drawn by the Media3 engine; the look from Settings does not apply to them. The delay of subtitles in the file is a renderer that runs behind the picture.
- Below 840 dp the actions of the player are icons without text: with text, two of the three did not fit on a phone held upright.
- With touch the panel begins at the top, or the sound above the subtitles goes unnoticed.
- `DodoNotice` leaves room for the focus ring of its button.
- Verified: flows with remote, a 360 dp phone, mapping of Media3 tracks, selection and delay as unit tests, reviewed screenshots.
- Not verified: everything on a device, above all real files with several tracks, PGS, the delay while playing, and a change of the sound without a gap.

### What the player fork of the RN app can do (2026-12-23)

- Taken over from the fork: chapters with their kinds, skipping, Dolby Vision profile 7 as HDR10, FFmpeg for sound and small video, matching the frame rate, tunneling, a buffer that follows the app heap, late decoding of picture subtitles, statistics. The table with each point is in [feature-player.md](plan/feature-player.md#what-the-rn-player-fork-does).
- Chapters are segments of the bar; the name stands above the place while the bar has the focus. "Skip intro" is the one button with text, because no icon says what is skipped. It takes the focus while the controls are hidden and goes after ten seconds.
- Credits shrink the picture and the next episode starts after 15 seconds. Without a credits chapter the rule from before applies.
- Player buttons are icons only. The opening screen lost the dodo: title at the bottom left, a thin line, "Choose stream".
- Decided against: largeHeap, a change of the resolution with the frame rate, trimming the image cache (no evidence that it helps), a passthrough switch.
- The 1080p `.mkv` of the test add-ons has an intro and credits, a DTS track and picture subtitles (PGS, drawn by the test package because ffmpeg cannot make them).
- A screenshot test timed out while the APK was built at the same time; the step now waits longer, the tolerance is unchanged.
- Verified on the Android TV 4K and Pixel 9 Pro emulators (e2e build): opening, skip intro, chapter names, credits and next episode, DTS through FFmpeg, PGS, foreign sound brings subtitles, choices follow into the next episode, 4K HEVC, resume, playback with tunneling and frame rate switched on, search, the empty My List.
- Not verified, because an emulator cannot show it: speed on the waipu box and the Chromecast with Google TV, Dolby Vision profile 7, tunneling itself, passthrough, a change of the display mode. TrueHD and FFmpeg video were not played.
- Seen: a stream that is shorter than the resume position ends at once, so the next one is tried.

### Player: episodes, picture, people, IntroDB, live TV (2026-12-23)

- The maintainer tried the build of this day and calls its performance excellent. No values were measured, so slices 1 and 3 stay open, and nothing about buffer, renderers and decoders changed.
- **Episodes** open in a panel over the running video, at the episode that plays, with the seasons. Another one starts in the same player with a sibling stream; the one before keeps its place.
- **Picture:** whole or filling the screen, under "…", remembered for the title. Subtitles stay inside the visible part.
- **People:** a person on the page of a title opens Search with their name, already searched. The focus is on Back, so no keyboard covers the results.
- **IntroDB** is asked for an episode whose file has no intro chapter, once, and only with an IMDb ID. An answer stays 30 days, "nothing known" 3 days. The switch is the last one under Playback, on by default.
- **Live TV:** decided with the first picture. A channel with a length is a film: it has its bar, nothing is saved, and it counts as no visit. A channel without a length is live, also if the engine does not say so, as with an endless transport stream.
- The bar of a live stream is its window, with the time of day of the picture at the left. The live edge goes on like the clock between two updates of the playlist. A stream that started late is not "behind": what it had at the start counts as live. Windows under ten seconds have no bar.
- "Back to live" is there only with the visible controls and does not take the focus, so OK after a pause goes on from there. Play without a window opens the same stream again (`AttemptEvent.Rejoin`), which uses up no attempt.
- Test add-ons: a window of ten minutes, an endless line, one that breaks off after 45 seconds, and a film whose length is unknown.
- Portuguese "AO VIVO" is now "EM DIRETO", like the rest of the app.
- Verified: rules, stores, flows with remote and touch, the live window with a Media3 test player, reviewed screenshots, `dodoVerify`, the tests of the test add-ons.
- Checked on the emulators Android TV 4K (remote) and Pixel 9 Pro (touch) with the release-like `e2e` build and the test add-ons Lantern Row, Back Channel and On Air. TV: the ten-minute window with its bar, pause, falling behind and "Back to live", leaving to the launcher and returning, the episodes panel with the remote, a recording among the channels. Phone: reconnecting by itself each time a stream breaks off, the endless line that joins again after a pause, a person that opens Search and Back to the title, filling the screen with subtitles inside the picture, kept for the next episode.
- Found there and fixed: Media3 calls every file of unknown length live, so a film without a length showed "LIVE" and would have started again after a pause. Only a stream whose window moves is live for the engine now; for everything else the title decides.
- The time of day in the live bar is the clock of the device, but never earlier than the build. The TV emulator was a day behind and therefore showed the time of the build.
- Not verified: real devices, real channels, and the IntroDB button with a real answer, because invented titles have no IMDb ID. Only its switch was seen.
- libVLC is left out for now (maintainer decision) and stands on the [roadmap](roadmap.md#later) as an option; the [facts](plan/feature-player.md#libvlc-the-facts-for-the-decision) are recorded. With one engine there is no engine choice.
- "Now" and "Next" of a programme come later, together with the guide ([roadmap](roadmap.md#later), maintainer decision). Two small flaws, the "Watch live" on the page of a recording and the state layer of focused menu items, are on the [list of fixes before the release](plan/release-parity-beta.md).

### Home: adjusting rows and removed titles (2026-12-23)

- Rows of Home can be moved, renamed, hidden and reset per profile; the hero can be switched off. `HomeLayout` holds the rules, `HomeLayoutStore` the table `home_row`, which already existed, so there is no migration. The rules are in the [blueprint](redesign/blueprint.md#home), the reasons in [feature-home.md](plan/feature-home.md#adjusting-decisions-2026-12-23).
- Different from the blueprint before: with a remote there is no "…" beside the title. The actions are a second level in the menu of the card (`DodoMenuItem.submenu`).
- The page is "Home" in the settings, asked for by the maintainer during the work.
- Repeated catalogs are decided in the automatic order, so moving a row never makes another one appear or vanish.
- `rememberRowFocus` gives focus to the row that takes the place of one that is gone. It applies only to cards; "Try again" still begins at the top.
- Titles removed from Continue Watching come back in the panel "Removed titles". `continueWatching` returns both parts of the row; `showAgain` deletes only the entry in `cw_hidden`.
- Seen: in the desktop tests a touch gives focus to what it presses, the page scrolls and the first tap is lost, for cards as well. The tests press such controls through their semantics.
- Verified: rules and storage as unit tests, flows with remote and touch, reviewed screenshots on TV, tablet and phone, `dodoVerify`.
- Seen on the emulators Android TV 4K and Pixel 9 Pro after the merge: the first tap on "…" opens the menu, a row is dragged by finger, and with the remote a row moves from the card menu and on the page "Home" while the focus stays on it.
- Not verified: a real TV and speed on the Chromecast HD.

### Profiles: editor, PIN and deletion (2026-12-23)

- The settings begin with the page Profile. Name and avatar use the form of the setup; theme and language change with the press, and focus and scroll position stay.
- Theme and language moved from the start settings to the profile and are in the copy for the first frame.
- A PIN is set, changed and removed there, and asked for by the picker and the switcher. The attempts are counted in `user.db`, so a restart does not shorten the pause.
- Deleting is one transaction; the cascades of the schema do the rest. The message about it replaces an "Undo" that would write for the deleted profile.
- Found by a flow: the only profile is active without being chosen, so setting a PIN on it locked out whoever was watching.
- `AppStartTest` hung as soon as it had a second test: Compose keeps its dispatcher for the whole process, and work left in it blocked the next app. `tearDown` now runs that work.
- Verified: rules, store on a real database including that no table keeps a row of a deleted profile, flows with remote and touch, language on Android with Robolectric, reviewed screenshots.
- Seen on the same emulators: theme and language, setting, entering and removing a PIN with the remote, a wrong PIN, a new profile, and deleting a locked one from a profile without a PIN. On the TV the deletion was only cancelled.
- Not verified: real devices, a real remote with number keys, TalkBack, a restart by Android while the PIN is asked for.
- A forgotten PIN: from a profile without a PIN, the panel that asks for the PIN also offers to delete that profile, after the usual question. Not in the picker, where nobody is watching yet, and not from a profile with a PIN.
- Limits: when every profile has a PIN, a forgotten one still locks its profile for good. Accessibility texts inside the Material components keep the language of the device.

### Feedback from the first days of use (2026-12-24)

- Navigation: choosing a destination closes the navigation and puts the focus where it was on that page, or on its first item. Down and Up between the pills, the filters and the list of the Library no longer end in the navigation; the entries of History can be reached. A segmented control is as wide as its longest label.
- Player: play in the middle, everything else at the edges with a name on focus; subtitles and audio in two panels; time of day and "Ends at"; the seek bar and the button of the next episode keep their width while numbers change; "Skip intro" sits at the bottom edge while the controls are hidden. OK on the hidden controls no longer pauses. "Choose stream" is at the bottom right.
- Home: the hero turns by itself, which the blueprint had left open and nobody had built. "Return to automatic" is the first row of Edit Home.
- Details: the opening season, a description that opens as a whole, and episode cards of one height, so that nothing below them jumps.
- Posters: a card is always filled (`ContentScale.Crop`); nothing is cut out of a picture, as the maintainer decided. The reported gap at the bottom was not reproduced: nine solid posters between 200 × 280 and 1000 × 1426 fill their cards on the TV and phone emulators, and `PosterFillsCardTest` sweeps the heights. An affected title is needed to go on.
- Playback settings: explanations below frame rate, tunneling and IntroDB; IntroDB is off by default and names what is sent and its terms. We found no privacy policy of it. Languages are a numbered list. A stored "off" for IntroDB reads as the default now, and somebody who never touched the switch is off too.
- Add-ons: "Configure" only if the manifest says so, straight to `/configure`. When somebody comes back to the app, the manifest and everything stored from that add-on are asked anew at the same address.
- Decided: a movie that was started and not finished stays out of History and is in Continue Watching.
- `:shared:desktopTest` runs in three processes.
- Loading screen: the shape of the player controls, with a line across the whole width and round buttons with their names at the right edge, so nothing jumps when the video starts. Names of player buttons are 12 dp away from them.
- Profile avatar on phones: scrolls away with Home and sits in the heading of Settings; Search and Library show none.
- The clock in the player writes the time as the device does (12 or 24 hours, time zone), asked each time. It showed the date of the last commit on a device whose date is in the past, because it used the corrected time meant for storage; `shownMillis` is now separate from `nowMillis`.
- Checked on the emulators `Android_TV_4K` and `Pixel_9_Pro` with the e2e build and the test add-ons: poster rows, Configure and the return to the app, avatar on Home and in Settings, loading screen with a stream that never answers and the next stream after it, first OK on hidden controls, names of buttons, clock and "Ends at" on a TV set to December 22, separate audio and subtitle panels, navigation closing, History from the pills to an episode, opening season after a finished one. Not checked live: switching the device to 24 hours, real devices, real add-ons.

### About (2026-12-24)

- Settings → About: version and commit, legal text, report a problem, suggest a feature, Discord, source code, licenses.
- A link opens the browser with touch. With a remote it shows a QR code and the address (`DodoQrPanel`, qrose), because a TV has no usable browser. The sign-in of Trakt and Simkl can use the same panel.
- The build collects the libraries (AboutLibraries, offline). A license other than Apache-2.0, MIT or GPL-3.0 fails the build, because it has to fit the GPL of the app and needs its text. `Licenses.kt` adds what is no library of its own: FFmpeg (LGPL 3, read from the binary) and dav1d inside NextLib, Lucide, the two fonts.
- Long texts are lists of paragraphs (`DodoTextPanel`), so a license opens at once on a weak TV.
- The attributions of Trakt and Simkl come with those features.
- Verified: flows with remote and touch, reviewed screenshots, full gate. Not verified: emulators, reading the code with a phone.

### Update in the app (2026-12-24)

- `AppUpdates` reads the releases of the repository at most every 12 hours while the app is visible, takes the newest `next-v…` release with a package for the device, and falls back to the universal one. A release without a SHA-256 digest is ignored.
- Nothing is downloaded unasked. The download goes on when the page is left, counts only with the right size and checksum, and ends after 30 seconds without a byte. The next check removes files of other versions.
- The installer of Android opens by itself after a download, but only while the user is still on the page. Without an installer the page of the release opens.
- When the app opens with an update waiting, a dialog asks: "Open settings" leads to the row in About, "Later" and Back ask again a day later. A newer version asks at once. The answer is a device setting (`update_answered`), so it holds for all profiles. The dialog shows only over the tabs, and not after the update was seen in About.
- A dot on Settings instead of the avatar the blueprint named, because the avatar opens nothing but the profiles.
- Debug and e2e builds look for no updates; `-Pdodo.releasesUrl=…` gives them an address for a check.
- Verified: check, download and reminder without a device, flows with remote and touch, the intent and the file permission with Robolectric, reviewed screenshots. Not verified: emulators, a real installation, the published releases.
- Open: `AppScreenshotTest > a new add-on` failed once in a full run with `SQLITE_BUSY` while an add-on was switched on. The cause is unknown; 41,000 writes beside readers in a test of its own did not bring it back.

### Trakt (2026-12-24)

- The sync engine for both services: comparison as pure logic, one run as described in the [data architecture](redesign/data-architecture.md#sync), and `ServiceClient` as the only part that knows Trakt. Runs start with the app, on return and with a refresh at most every 20 minutes, and 5 seconds after a change here. None runs while something plays.
- Differs from the design: a viewing goes to the service only from the journal, never as a `stop` event. One path cannot report twice.
- Sign-in with a code: QR code, address and code with a remote, a button to the browser with a finger. No client secret. The refresh token works once, so all requests share one refresh, and the new tokens are stored at once.
- Tokens lie in one encrypted file per profile and service. The key is in the Android key store and never leaves the device.
- Settings → Connections, with the last run, rejected entries, the question about many missing entries, and Disconnect. A problem is told once; a dot on Settings stays while a connection needs the user.
- The app offers Trakt only with a client ID (`-Pdodo.traktClientId`). About then names Trakt as its policy demands. The store description needs the same sentence.
- About, licenses and the connections are now registered for state saving; without that, Android could not bring the app back to those pages. `RoutesTest` checks every route.
- `DodoQrCode` shrinks when there is less room; the code to type was cut off on TV.
- Verified against `FakeTrakt`: 60 random sequences on two devices, interrupted runs, limits, lost answers, another account, sign-in and refresh; flows with remote and touch; reviewed screenshots; the encrypted box with Robolectric and a plain key.
- Not verified: the real service, the real Android key store, emulators and devices.

### Simkl (2026-12-24)

- `SimklClient` on the engine built for Trakt, for AUTH V2. A run without changes costs one request; later runs ask only for what changed; a library too large for one answer arrives in pieces.
- Deletions come from the list of IDs. Bulk times of completed series are recognised, and repeat viewings stay here.
- Simkl keeps one entry per title with one status. The app never overwrites a status and never removes an entry that would take viewings or a plan along; see [sending](redesign/data-architecture.md#sending).
- Anime: the blocks of Simkl become a part of the show or stay blocks, depending on the library; see [anime from Simkl](redesign/anime.md#anime-from-simkl). This answers the follow-up about `remote_key`: it keeps the numbers of Simkl and is never renumbered.
- With Trakt and Simkl together, random sequences found an endless back and forth between two devices. An entry that comes back after it was removed here is no longer passed on to the other service; see [two services](redesign/data-architecture.md#two-services).
- The app offers Simkl only with a client ID (`-Pdodo.simklClientId`). About then names and links Simkl.
- Verified against `FakeSimkl`: 60 random sequences on two devices, and 60 more with both services; interrupted runs, limits, the write lock, lost and late answers, sign-in and refresh; an evening of seven episodes below 150 requests; flows on TV and phone; reviewed screenshots.
- Not verified: the real service, repeats with PRO or VIP, emulators and devices.

### The real Simkl (2026-12-24)

- `SimklRealRun` runs the sync engine against the real service with two app databases on one free test account. It checks the user name and the number of entries before it writes, and leaves the account empty.
- Passed, 102 requests: first connection, a run without changes (one request), deletion, a repeat, an answer lost after sending, an anime block and an anime film, a viewing without a known time, two devices writing at the same time, access withdrawn and renewed.
- Found and fixed: `date_from` leaves out the second it names, so a change made by another device in the second of the last look was lost. The first real run failed because of it, or so its requests suggest; the fake now counts the same way and has a test that fails without the fix.
- Remaining gap: if two devices write in the same second and the activity time does not move again, the second change shows up with the next change of the account, or after 30 days at the latest.
- Settled: the client ID from before AUTH V2 works for the new sign-in, no new registration is needed.
- Not verified: Simkl together with the real Trakt, repeats with PRO or VIP, the sign-in through the app, emulators and devices.

### The real Trakt, and both together (2026-12-24)

- Measured on a free account and written down in [API limits](redesign/api-limits.md#trakt): one viewing per title that a later one overwrites, times cut to the minute, the watchlist emptied by every viewing, no pause from 80 %. The fake now does the same. That a VIP account keeps every viewing is an assumption from the contracts.
- Found and fixed, each with a test that failed before: removing one of two viewings removed both; unmarking and watching again before a run lost the viewing; a repeat overwrote the first date on a free account; seasons were missing from the overview, so a deleted episode stayed on the other device; an entry came back twice because Trakt cuts the seconds; every list cost one request more than needed.
- `RepeatTest` holds these cases for Trakt free, Trakt VIP and Simkl. The random sequences ran once with 300 instead of 60 for each service and for both. One of them led to a rule: if an entry disappears before the app has seen it, the viewing stays here.
- `RealRun` is one set of cases for all: Trakt alone, Simkl alone, and both on two app databases. All three pass with at most 200 requests per service and leave the accounts empty. Trakt alone also covers an old viewing, a special, a season that does not exist, and My List with something watched.
- The marks of both services stand beside their names: in Connections, at the sign-in, and in About for Simkl. They follow the rules of [Trakt](https://app.trakt.tv/branding) and [Simkl](https://simkl.com/about/branding/): unchanged, not recolored, with room around them. The action is called "Connect to …", as Simkl asks. Trakt's mark is the new one, not that of the RN app.
- The rare `SQLITE_BUSY` of `AppScreenshotTest > a new add-on` came back. On the JVM a transaction that reads first and then writes fails at once if the file is locked for a moment, whatever the timeout says; who held the lock was not seen. `UserStore.write` now takes the lock first, with a test that failed before. Android's driver takes it at the start anyway.
- Not verified: Trakt VIP, Simkl PRO, the sign-in through the app, the Android key store, emulators and devices.

### Trakt, Simkl and the update on Android TV (2026-12-24)

- Checked with the `e2e` APK on the Android TV 4K emulator, free test accounts at Trakt and Simkl and the test add-ons.
- Trakt, seen live: sign-in with the code, import, "Mark as watched" reaching Trakt, a change from another device reaching the app, removal both ways, and titles Trakt does not know under "Not accepted".
- Update, seen live from 0.1.0 to 0.2.0 with a local release list: the hint at the start with "Later", download, checksum, Android's question about unknown apps, installation. Profiles, Continue Watching, add-ons and the Trakt connection survived.
- Found and fixed: "Not accepted" repeated a series once per episode. The row now names each title once, the panel counts the episodes.
- Found and fixed: Down on the last row of Settings jumped to the account in the rail. Now the end of the content leads nowhere, and Left or Right from beside the account leads to the selected item.
- Learned on the way: `onExit` of `focusProperties` runs only if the search in that direction finds a candidate. A focus group around the whole rail is as high as the window, so it is never "below"; Down from the filters of the library then found nothing. `LibraryFocusTest` caught it. Only the account is a group now.
- After some idle minutes on Settings the app once stood on Home. That was the maintainer using the emulator.
- Simkl, seen live with the 0.2.0 build: sign-in with the code, import, changes both ways. With both services connected, a removal at Simkl left the app and Trakt, and a removal in the app left Trakt. Undo of a removal changed nothing at Trakt.
- Playback, seen live at Trakt with a tiny add-on that offers a test video under a real film: "is watching" after the start, 10 % after the pause at 0:18 of 2:59, one new viewing after the end. Trakt went on showing "is watching" after the end: the app sends no pause above 79 %, because that could count as a second viewing, and Trakt lets the display end after the length of the film.
- Disconnecting, seen live for both, for Simkl while it refused every request. History and My List stayed, and so did the entries at Trakt.
- Found and fixed: moving between the tabs or filters and the first row of History scrolled the list away and took the focus ring along. The `scrollable` around the header brought the focused item "into view" by moving the list. `DodoScrollAwayPageTest` failed before and passes now.
- The checks of that day used up the 500 free requests of the Simkl test account. The app kept the changes and said "overloaded", which was wrong. A wait of more than an hour now reads "Daily limit of Simkl reached", and reports of what plays rest for as long. Seen live with a change waiting.
- Not verified: the removal from the app at Simkl and the delivery of the waiting change after the quota came back (covered by `SimklSyncTest` only), "Open settings" of the update hint, real devices, accounts with VIP or PRO. The Simkl test account keeps its few test entries; the maintainer does not need it emptied.

### M4: taking over profiles and add-ons (2026-12-24)

- Maintainer decisions: app ID `app.dodora.dodostream` and the name DodoStream stay, no DodoTV; profiles and add-ons move along; the first start and the notes of a last RN release say what does not. Remote control belongs to 1.0.0; What's New, "More like this" and trailers on Home follow later.
- `LegacyTakeover` reads the storage of the RN app once and writes everything with its report in one transaction. The page stays until Continue. The details are in [M4](plan/m4-legacy-migration.md#how-it-works).
- `AndroidLegacyStorage` opens the file for writing, because SQLite may have to finish a write the old app was killed in. A damaged file is not touched: Android would delete it by default. Long entries are read in pieces, because Android reads at most 2 MB at once.
- A PIN longer than four digits keeps its first four; the page names the profile. No profile loses its lock.
- On a TV nothing scrolls on the page: from five profiles on, names replace the avatars, and long lists are cut beside their count. German, the longest language, has a screenshot of its own.
- `release` builds have the RN app ID, `debug` and `e2e` builds keep `app.dodora.dodostream.next`.
- Read, not changed: EAS has version code 231, the new app 1,000,000 for 1.0.0. The published APK of 0.4.0 names the fingerprint the key must have.
- One universal file from 1.0 on (maintainer): the update check now looks for `DodoStream-<version>-universal.apk` below `v<version>` and no longer for the processor. A prerelease is offered only below 1.0.
- Read from the published TV APK of 0.12.3: version code 223 and the same key as 0.4.0. One key signs the update on phone and TV.
- Update seen live on the Android TV 4K emulator: published RN TV APK 0.12.3 → `release` build 0.1.0 with R8. Both were signed with the debug key, because Android wants the same key and the release key was not needed for this.
- In the RN app: profile Mia with two test add-ons, profile Jörg with a PIN of six digits and no add-on switched on. After the update the page named both profiles, both add-ons and the shortened PIN, and stayed after a restart until Continue.
- Then: the first four digits opened Jörg, whose Home had no add-on, as before. Mia's Home showed the catalogs, and Play listed the streams of the second add-on. The page did not return at the next start.
- Not verified: a phone, real devices, the release key, playback after the update, damaged data outside the tests.
- Maintainer decision, replaces the one above: no last RN release. The new app reaches everybody as `0.99.0`, whose notes carry the warning; `1.0.0` follows with notes of its own. Read in the RN code: its update dialog shows the notes of the latest release, and it takes any version that differs.
- GitHub, first round (maintainer approved it): milestone `1.0.0`, label `later`, 7 issues and 7 PRs closed, 21 issues sorted; read back afterwards. Spanish belongs to 1.0.0 (maintainer).
- Many more languages belong to 1.0.0, as one of the last things before it, and to the marketing (maintainer). [Plan](plan/feature-languages.md).
- Before the merge to `main` (maintainer): new CI, automatic versions and releases, Renovate, `native/` at the top level, RN removed, `AGENTS.md` for the app as it is. [Plan](plan/release-repository.md).
- Sample streams renamed to invented titles; three stream screenshots recorded again. No macOS runners in CI; Discord hears about minor and major versions only.
- The RN screenshots in `docs/screenshots` and their README section are removed without a replacement (maintainer). New ones for the release show our own sample titles.

### Simkl after the sync guide (2026-12-24)

- Compared with [Simkl's sync guide](https://api.simkl.org/guides/sync). Removed, at the maintainer's decision: the full fetch every 30 days, the second taken off `date_from` (a change of another device in the very second of a look is now missed), and the fetches that confirmed the app's own writes. The app relies on Simkl keeping what it accepted.
- The API rules' link per title stays out: the app syncs and shows no Simkl data.

### Downloads (2026-12-24)

- All five slices of [the plan](plan/feature-downloads.md): queue, WorkManager, Library, seasons, and what happens after watching. The `download` table sufficed; the schema of `user.db` did not change.
- Only single files over HTTP with a known length. HLS, DASH, Smooth Streaming and answers without a length are refused with a message, and live channels are never offered.
- Resume compares the last bytes on disk and the full length with the server's answer instead of an ETag. A web page or JSON in place of the file counts as an expired link: the stream is asked for once more, then the download stops with "No longer available".
- Offered on touch devices that are not a TV, if the shorter side of the window is at most medium. A tablet in landscape keeps them.
- Tested on the desktop: connection lost, app ended and storage full during a download, a server without ranges, a changed file, an expired link, 4xx and 5xx, seasons with gaps, clean-up of files without a row; app flows and reviewed screenshots on phone and tablet; no entry on TV. Notification and connectivity ran with Robolectric. The worker itself has no unit test.
- Seen live with the `e2e` APK on the Pixel 9 Pro emulator and a local add-on: a channel without a download; a request header reaching the server; a cut connection that went on at the very byte; the progress notification in the background; the app closed and the download going on by itself after the next start; "1,221.7 GB more space needed"; a season with one question for the episode without a match, two at a time; waiting for Wi-Fi on mobile data.
- Seen live in airplane mode: the Library opens on Downloads, the file plays and goes on where it stopped, the viewing stands in History, the question after watching, Delete and Undo.
- Found live and fixed: a download that stopped said nothing on the title page; the status was cut off on episode cards and in the Library row of a single episode. The corrected Library row was not looked at again: it came after the live check, and no screenshot shows a single episode there.
- Open: right after installing the APK, on a busy Mac, Android once said the app was not responding. The same steps afterwards showed nothing, and the cause is unknown.
- Not verified: real devices, a tablet emulator, downloads that run for hours, Trakt and Simkl receiving a viewing from offline.

### The new mark (2026-12-24)

- The app has its own new mark: in the app, as adaptive launcher icon with a single-color layer, and as TV banner in five densities.
- 22 reference images of search, updates, connections and the takeover still showed the old mark, so 13 tests failed. They were recorded again; a comparison found changes only where the mark stands.
- Seen live with the `e2e` APK: the icon in the app drawer of the Pixel 9 Pro emulator and the banner in the apps row of the Android TV 4K emulator. The TV launcher kept showing the old banner after the update until the emulator was restarted.
- Not verified: the single-color icon with themed icons switched on, and real devices.

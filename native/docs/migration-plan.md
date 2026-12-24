# DodoStream native migration: Kotlin Multiplatform + Compose Multiplatform

## Context

Rewrite DodoStream (Expo SDK 57 / react-native-tvos 0.86, about 39.6k LOC of app TypeScript) as a native Kotlin app. The reasons: unreliable TV focus, jank when scrolling quickly through a home screen full of posters, and the many UI workarounds needed for performance and appearance.

Decisions already made by the maintainer:

- **Priorities.** Performance on low-end Android TV comes first. Then clean libraries, migrations and versioning, with no hacky or styling workarounds.
- **Look.** A custom DodoStream look built on Material 3 Expressive (tonal dark surfaces, large shapes, expressive motion, Outfit/Poppins, emerald focus), modernised with clean animations and partly redesigned screens. Not plain default Material 3. The floating navigation chrome uses a translucent glass container (border and shadow, no blur); general glass effects are out of scope for now. The UI code must stay easy to maintain.
- **Component base.** Decided in the M1 bake-off: **Material 3 Expressive** (`androidx.compose.material3` 1.13.0, `MaterialExpressiveTheme`), wrapped by `:core:designsystem` in Dodo components and themed from DodoStream tokens. Compose Unstyled (B) and Composables UI (C) were evaluated and dropped.
- **Stack.** KMP + Compose Multiplatform on Android (phone, tablet, TV); `jvm("desktop")` exists only for headless tests. No desktop app, no web target.
- **Port approach.** Incremental migration from RN to Compose Multiplatform. Start from RN and the maintainer's months of daily use; integrate what was learned, add new features and make everything better instead of cloning RN 1:1.
- **An update of the RN app** (maintainer, 2026-12-24). Releases keep the app ID `app.dodora.dodostream` and the name DodoStream. At the first start they take over profiles and add-ons, see [M4](plan/m4-legacy-migration.md).
- **Reference device.** Chromecast with Google TV HD (2 GB). Observational checks only, no benchmarking.
- **Order.** Incremental milestones, each ending in a steering review. The base (M0–M3) covers infrastructure, the component base bake-off, the validation slice, and the native design foundation + UI kit + one demo gallery screen. From there, M5 audits the RN app and other streaming apps, rethinks architecture and UX with the maintainer, and writes the feature implementation plan; each feature milestone then follows audit → rethink → plan → implement.
- **Redesign, not port.** The RN app is the reference product and feature inventory, not the target. The maintainer uses it daily and has opinions on most screens and past architecture decisions; after the base, features are reconsidered before implementation instead of ported with incremental adjustments.
- **Migration principle.** Migrate the purpose, not the implementation. For every RN concept, first state what it is for and what it must guarantee. Then choose the closest-to-native, configurable, testable, best-practice approach with the least custom code: a platform or framework API first, then a maintained library, and custom code only when neither fits. Never port a workaround, wrapper, or token for its own sake. This principle overrides the concrete mechanisms named later in this plan.

[implementation-log.md](implementation-log.md) records how each milestone applied this plan. Where the log refines or replaces a decision here, the log wins. Per-milestone plans live under [plan/](plan/); [rn-feature-inventory.md](rn-feature-inventory.md) indexes the RN surfaces and parity notes the redesign audit starts from.

## Port approach and greenfield boundary

Incremental migration from RN to Compose Multiplatform, starting from the RN app, integrating what the maintainer learned, adding new features and improving everything instead of cloning RN 1:1.

The new app replaces the RN app:

- app ID `app.dodora.dodostream` and the signing key of the RN app for releases, `app.dodora.dodostream.next` for development builds; own version file (`native/version.properties`), native launcher artwork;
- profiles and add-ons move along ([M4](plan/m4-legacy-migration.md)), nothing else. RN tests and flows are reference material, not contracts.

RN supplies only the product reference and the fixture addon for deterministic E2E. Everything else is native-owned: design foundation, strings, architecture, storage, UI and names. [greenfield-audit.md](greenfield-audit.md) records earlier RN carryovers and what has been replaced. No app-wide `isTv`/device-class flag: adapt layout with window size classes and handle focus/IME natively.

The maintainer's product direction is recorded in [product-direction.md](product-direction.md) (Home customization and navigable hero, native rail scrolling, richer History/My List, decoupled Continue Watching, new chapter markers, overflow menus, storage and meta caching rethinking, first-class meta providers, content-source SDKs, deferred downloads).

## Answers

### Is the rewrite feasible?

Yes. The large pieces are:

- Player: ~5.9k LOC.
- Settings content: ~4.6k LOC.
- Sync: ~2.1k LOC.
- Downloads: ~1.75k LOC.
- Watch-history SQL: 920 LOC.

Each maps onto a mature Kotlin library. Compose Multiplatform is stable on Android and desktop JVM (https://kotlinlang.org/docs/multiplatform/supported-platforms.html). Compose Hot Reload 1.0 is stable (https://blog.jetbrains.com/kotlin/2026/01/the-journey-to-compose-hot-reload-1-0-0/). The validation slice (M2) was the go/no-go gate before the bulk of the work.

### How do we make it safe and reviewable?

1. **Base milestones M0–M3, a redesign milestone M5 (M4 legacy migration deferred), one milestone per feature, then release gates** — each ends with evidence and a maintainer decision before the next starts. Each numbered step is one checkpoint commit with its own verification (repo `slice-development` skill).
2. **Stable contracts:**
   - The fixture addon (`packages/e2e-addon`).
   - The fixture texts. The RN flows stay on `app.dodora.dodostream.dev`. DodoStream Next does not use Maestro; each feature adds app flows and screenshots on the desktop target.
   - `packages/remote-ui` and its `/api/v1` contract, unless the Remote control feature deliberately changes both sides.
   - UI copy stays out of Kotlin sources and lives in native Compose string resources (`composeResources/values/strings.xml` plus `values-de`/`values-pt`; `StringResourcesTest` checks locale key/placeholder parity). The RN `src/i18n` generator and keys are gone.
3. **Deterministic gates:**
   - Native tests (Compose UI/focus, Media3 Robolectric, data tests) plus conventions and format gates. RN tests are a reference and are ported or adapted only where they add value.
   - String resource locale parity test (`StringResourcesTest`) and an unused-key audit.
   - SQLDelight migration verification once the native storage schema lands.
   - No test-parity gate and no legacy-schema equivalence requirement unless legacy migration is later scheduled.
4. **E2E:** app flows and screenshots on the desktop target with each feature, with fixed add-on answers; a short live check through agent-device at the end.
5. **Release:** an in-place update of the RN app, see [release](plan/release-cutover.md). RN is frozen until then.

### Do we have enough tests to translate?

- **Logic and data: yes.** 70 test files with ~893 cases. 661 cases (74%) are portable behaviour specs:

  | Area                                                                 | Cases |
  | -------------------------------------------------------------------- | ----- |
  | Pure utils                                                           | 146   |
  | Services with mocked network (Trakt, Simkl, downloads, local server) | 182   |
  | DB query specs                                                       | 182   |
  | Store/hook behaviour                                                 | 151   |

  Add the 81 real-API sync E2E cases and the 19 fixture protocol cases.

- **UI: partially.** 124 RNTL cases: port only the behavioural ones. The Maestro flows (12, 136 baselines) stay with the RN app and are not carried over.
- **Gaps:** the rewrite's motivating areas are barely tested today:
  - Focus: one D-pad flow, and it contains `# TODO fix initial down focus item`.
  - Scroll smoothness: no tests.
  - Player: engines are mocked.
  - Config plugins: 0 tests.

  The plan adds Compose focus tests and Media3 engine tests with Robolectric; RN tests are a reference for valuable behaviors, not a parity requirement.

### Easier vs. harder natively

| Area                        | Native outcome                                                                                                            | Removes / costs                                                                                                                                                                                 |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| TV focus                    | Easier. Compose `focusRestorer`, `focusGroup`, `FocusRequester`, 2D focus search                                          | Removes the node-handle store (`src/store/sidebar-focus.store.ts`), 15 `TVFocusGuideView` traps, `hasTVPreferredFocus` in 50 files, `requestTVFocus` hacks, the search `useTVEventHandler` hack |
| Fast home scrolling         | Easier. `LazyColumn`/`LazyRow` with keys and `contentType`, focus `bringIntoView`, Coil sized to the layout, no JS thread | Removes the tuned `drawDistance`, the 150 ms scroll debounce, the priority-loading gate, per-card fetches during composition                                                                    |
| Focus styling and animation | Easier. An `IndicationNodeFactory` animates in the draw phase, and `graphicsLayer` scaling never re-lays-out              | Removes the outline-instead-of-border workaround (`Focusable.tsx`) and the Moti/Reanimated shims                                                                                                |
| Player                      | Easier. Direct Media3 and libVLC APIs                                                                                     | Removes the forked react-native-video and the VLC remount workaround (`VLCPlayer.tsx:182-197`)                                                                                                  |
| Build/release               | Easier. Plain Gradle                                                                                                      | Removes Expo prebuild, 5 config plugins, the RN patch, the pnpm symlink fix, the 4-profile EAS matrix                                                                                           |
| On-device dev loop          | Harder: Gradle installs instead of Fast Refresh                                                                           | Mitigated by headless `desktopTest` (Compose UI/focus) plus TV emulator sessions through agent-device                                                                                           |
| Scope                       | Harder. Full rewrite with two codebases while Next is developed, plus a redesign after the base                           | Standalone Next app, incremental feature milestones, M5 blueprint; no legacy migration/parity gate in the initial scope                                                                         |
| Platforms                   | iOS/tvOS builds are dropped (tvOS is untested today). KMP keeps iOS possible later; Compose has no tvOS UI                | —                                                                                                                                                                                               |
| Contributors                | The contributor skill set changes from TS/React to Kotlin/Compose                                                         | —                                                                                                                                                                                               |

## Decisions

Each decision below is a starting point that the migration principle may refine. Record every refinement in the implementation log.

### Repository and modules

Same repository. A new Gradle root at `native/` sits beside the RN app until RN removal. Base package is `app.dodora.dodostream`.

| Module                          | Type            | Contents                                                                                                                                                                               |
| ------------------------------- | --------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `native/build-logic/convention` | included build  | Convention plugins: `dodo.kmp.library` (uses `com.android.kotlin.multiplatform.library` with `jvm("desktop")`), `dodo.kmp.compose`, `dodo.android.application`, `dodo.versioning`      |
| `:core:model`                   | KMP, no Compose | Stremio and domain types; ports of the pure modules in `src/utils` and `src/types`                                                                                                     |
| `:core:data`                    | KMP             | Ktor clients, request layer, Paging sources, `user.db` and `cache.db` (see [data architecture](redesign/data-architecture.md)), small settings file, sync, local-server router         |
| `:core:designsystem`            | KMP + Compose   | `DodoTheme`, native tokens, presets, fonts, icons, `DodoFocusIndication`, focus helpers, motion, components on Material 3 Expressive, native Compose string resources                  |
| `:shared`                       | KMP + Compose   | Features (`feature.home`, …), Nav3 routes, ViewModels, Koin modules, the `App()` root, the `PlayerEngine` interface, `feature.devgallery` (dev only). JVM test sources hold test fakes |
| `:androidApp`                   | Android app     | `MainActivity`, `Application`, Media3 and libVLC engines, WorkManager scheduling, Ktor server host, TV launcher integration                                                            |

Gradle settings:

- Version catalog: `native/gradle/libs.versions.toml`.
- JDK toolchain 21. Android bytecode target 17.
- `minSdk 26`. `compileSdk` and `targetSdk` are the latest stable level the chosen AGP supports.
- Latest stable Kotlin, AGP, Compose Multiplatform (≥1.11) and Gradle at bootstrap. Versions live only in the catalog.
- Add a `gradle` ecosystem entry for `/native` to `.github/dependabot.yml`.

### JVM test target contract

- There is no desktop app. `jvm("desktop")` exists only so `commonTest` (Compose UI and focus tests included) runs headless and fast as `desktopTest`; the desktop window, Hot Reload and desktop keep/drop reviews were dropped in M0 (see the log).
- Feature code lives in `commonMain` and uses only KMP libraries plus the interfaces below. Android-only APIs (Media3, libVLC, WorkManager, `Context`, `UiModeManager`, RKStorage) appear only in `:androidApp`.
- Interfaces and their JVM test implementations (the complete test exception list):

  | Interface                                                                                   | JVM test implementation                                                                       |
  | ------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------- |
  | `PlayerEngine`                                                                              | `SimulatedPlayerEngine` (clock-driven position; tracks from the `MediaItem` subtitle configs) |
  | `DownloadScheduler`                                                                         | In-process coroutine running the common downloader                                            |
  | `LocalServerHost`                                                                           | `Unsupported` (the setting shows "unavailable")                                               |
  | `LegacyKeyValueSource`, `RawSqlConnection`                                                  | Empty/in-memory source; JDBC                                                                  |
  | `PlatformEnvironment` (`appVersion`, `channel`, keep-awake/immersive calls on `PlatformUi`) | Test values; keep-awake/immersive calls are no-ops                                            |
  | `SqlDriverFactory`, `DataStoreDirectory`                                                    | JDBC and temp files                                                                           |

- If a feature needs a test-only special case outside this list, re-evaluate the test boundary instead of expanding the list. Live UI is verified on an Android emulator or device through agent-device.

### Library stack

| Concern          | Library (artifact)                                                                                                                                                                                                                   | Replaces                                    |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------- |
| UI runtime       | Compose Multiplatform (foundation, ui, animation) + Material 3 Expressive (`org.jetbrains.compose.material3:material3` 1.13.0), used only inside `:core:designsystem`                                                                | RN, Restyle                                 |
| Component base   | **Material 3 Expressive** (decided in M1): `MaterialExpressiveTheme` with `MotionScheme.expressive()`; Dodo tokens map into MaterialTheme colorScheme/typography/shapes, and Dodo components wrap Material 3 in `:core:designsystem` | RN components                               |
| Navigation       | Navigation 3 (`org.jetbrains.androidx.navigation3:navigation3-ui`) + `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-navigation3`                                                                                              | expo-router                                 |
| ViewModel/state  | JetBrains lifecycle ViewModel, `StateFlow`                                                                                                                                                                                           | Zustand runtime state                       |
| DI               | Koin 4 (`koin-core`, `koin-compose-viewmodel`)                                                                                                                                                                                       | —                                           |
| HTTP             | Ktor client 3 (OkHttp engine) + kotlinx.serialization                                                                                                                                                                                | `fetch`                                     |
| Response caching | `cache.db` (SQLDelight) and the in-repo request layer, see [data architecture](redesign/data-architecture.md#loading)                                                                                                                | React Query                                 |
| Pagination       | AndroidX Paging (`paging-common`, `paging-compose`)                                                                                                                                                                                  | `useInfiniteQuery`                          |
| Database         | SQLDelight 2 (Android driver, sqlite JDBC driver)                                                                                                                                                                                    | expo-sqlite + Drizzle                       |
| Settings         | `user.db`; AndroidX DataStore only for the active profile and theme of the first frame                                                                                                                                               | Zustand `persist` + AsyncStorage            |
| Images           | Coil 3 (`coil-compose`, `coil-network-ktor3`)                                                                                                                                                                                        | expo-image                                  |
| Playback         | Media3 (`exoplayer`, `exoplayer-hls`, `exoplayer-dash`, `datasource-okhttp`, `ui-compose`); libVLC (`org.videolan.android:libvlc-all`)                                                                                               | react-native-video fork, expo-libvlc-player |
| Downloads        | Common downloader (Ktor streaming + okio, Range-resume) + WorkManager on Android                                                                                                                                                     | background-downloader                       |
| Local server     | Ktor server CIO                                                                                                                                                                                                                      | react-native-nitro-http-server              |
| Toasts           | compose-sonner (`io.github.dokar3:sonner`) with a custom DodoStream toast content slot. If the available version lacks a custom content slot, use an `AnimatedVisibility` stack in `:core:designsystem` instead                      | Toast + `toast.store`                       |
| Markdown         | `com.mikepenz:multiplatform-markdown-renderer` (+ coil3 module)                                                                                                                                                                      | react-native-markdown-display               |
| QR               | qrose (`io.github.alexzhirkevich:qrose`)                                                                                                                                                                                             | react-native-qrcode-svg                     |
| Logging          | Kermit (tags = the current `createDebugLogger` tags; release minimum severity `Warn`)                                                                                                                                                | `createDebugLogger`                         |
| Dates            | kotlinx-datetime                                                                                                                                                                                                                     | `Date`                                      |
| Strings          | Compose resources: native `values/strings.xml`, `values-de/strings.xml`, `values-pt/strings.xml` with locale parity test                                                                                                             | i18next                                     |
| Haptics, URLs    | `LocalHapticFeedback`, `LocalUriHandler`                                                                                                                                                                                             | expo-haptics, `Linking`                     |
| Tests            | kotlin.test, kotlinx-coroutines-test, Turbine, Ktor `MockEngine`, Compose `runComposeUiTest`; Robolectric + `media3-test-utils` in `:androidApp`                                                                                     | Jest, RNTL                                  |
| Format/lint      | Spotless + ktlint + `io.nlopez.compose.rules` ktlint ruleset; Android Lint                                                                                                                                                           | ESLint, Prettier (for Kotlin)               |
| Perf diagnosis   | Compose compiler reports/metrics (`composeCompiler { reportsDestination; metricsDestination }`), enabled with `-Pdodo.composeReports=true`                                                                                           | —                                           |

Researched and rejected, with reasons:

| Library                          | Why not                                                                                                                         |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| Material3                        | Material visuals (state layers, ripple, 48 dp minimum targets) would have to be overridden for TV focus and the DodoStream look |
| tv-material                      | Android-only                                                                                                                    |
| Haze, AndroidLiquidGlass         | Glass is out of scope; real-time blur is expensive on API 31/32 and 2 GB devices                                                |
| Compottie (Lottie)               | No Lottie assets exist                                                                                                          |
| compose-shimmer                  | One shared `rememberInfiniteTransition` pulse is cheaper on 100+ cards                                                          |
| orbital, material-motion-compose | Built-in Compose animation and Nav3 `transitionSpec` are enough                                                                 |
| kmPalette                        | Per-artwork CPU cost on the low-end TV                                                                                          |
| MediaMP, ComposeMediaPlayer      | Direct Media3 and libVLC control is required                                                                                    |

### Build variants, versioning, signing

- `release` is `app.dodora.dodostream`, the ID of the RN app; `debug` and `e2e` are `app.dodora.dodostream.next` and stand beside it. No flavors; the build type picks the channel:

  | Build type | Channel | App name              | Notes                                     |
  | ---------- | ------- | --------------------- | ----------------------------------------- |
  | `debug`    | `Dev`   | DodoStream Next (Dev) | Debug signing, gallery                    |
  | `e2e`      | `Dev`   | DodoStream Next (Dev) | Release-like (R8), debug signing, gallery |
  | `release`  | `Next`  | DodoStream            | `DODO_KEY*` signing, no gallery           |

  `e2e` and `release` use R8 (`isMinifyEnabled`, `isShrinkResources`) with only the keep rules library docs require.

- One APK serves phone, tablet and TV:
  - Manifest: `LAUNCHER` and `LEANBACK_LAUNCHER` categories, `android:banner` from `res/drawable-*/banner.png`.
  - `uses-feature android.software.leanback required=false` and `android.hardware.touchscreen required=false`.
- ABI splits: `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`, plus `universalApk = true`, used only for E2E.
- Versioning (`dodo.versioning`):
  - `versionName` is the native `native/version.properties` `version` (currently `0.1.0`), the single source of truth.
  - `versionCode = major*1_000_000 + minor*1_000 + patch`. The build fails if minor or patch is ≥1000.
- Signing:
  - Debug/dev builds use the standard Android debug keystore (no committed key; the RN Expo debug keystore and in-place upgrade path are gone).
  - `release` reads `DODO_KEYSTORE_FILE`, `DODO_KEYSTORE_PASSWORD`, `DODO_KEY_ALIAS` and `DODO_KEY_PASSWORD`; if any is missing the task fails; there is no fallback key.
  - The maintainer provisions the Next release keystore via the `DODO_KEYSTORE_BASE64`, `DODO_KEYSTORE_PASSWORD`, `DODO_KEY_ALIAS` and `DODO_KEY_PASSWORD` secrets when the Next release pipeline is set up.

### Design language

**M3 refinement (the log wins):** the implemented look is flat. Chrome, toasts and panels are plain tonal surfaces; the glass, selection-gradient and elevation tokens described below were built in M3.1 and then removed, and only the artwork scrims remain gradients. Focus is light (`onSurface`), not emerald: a ring on cards and controls, a travelling pill in the navigation. These are steering-review decisions.

**Status:** the design foundation was rebuilt greenfield after M2: native Material 3 role-based color tokens (Emerald default), native Outfit/Poppins typography scale, native dimensions, Material 3 Expressive mapping, native Compose string resources. The RN Restyle token names, 18 RN presets, RN scaling factor, lerped color bridge and RN placeholder asset are gone (see [greenfield-audit.md](greenfield-audit.md)). The visual direction below remains the brief; M3 expands it (presets, glass/selection/elevation tokens, component library, chrome, gallery, tuning) with the maintainer.

**Visual direction: cinematic slate.**

What matters on a 10-foot screen: a deep, calm canvas, one floating piece of navigation, oversized rounded artwork and chrome that appears only when needed. DodoStream keeps its emerald signature, Outfit/Poppins, poster-first catalogs and full-bleed hero.

- **Canvas and depth.** `background` with a subtle tonal gradient (no pure black and no flat grey boxes). Artwork supplies the colour. Panels that float over content (navigation, streams, player chrome, overlays, toasts) use a tinted translucent fill, a 1 dp light highlight border, `xl`/`xxl` radius and a soft `floating` shadow with no blur. The fill is a vertical tonal gradient (`surfaceContainerHigh` slightly lighter at the top, `surfaceContainer` darker at the bottom) derived from the active preset, not literal colours. Ordinary content sits on the canvas or tonal surfaces; avoid card-in-card nesting.
- **Restrained accents.** Emerald is for focus, the primary action and selected navigation, not for large fills or decoration. Selection is a glowing emerald gradient capsule; focus is an outside outline ring; the two never look alike.
- **Art-first cards.** Posters and backdrops are the main visual, with large corner radii and edge-to-edge art; metadata stays minimal and quiet. Missing art falls back to a designed tonal gradient tile with the title initial, not a blank "No Image" box. Overlay scrims are gradients from `background`; text never sits directly on unpredictable artwork.
- **Typography and rhythm.** Outfit for hero and rail titles, Poppins for metadata and labels. Hero title 44–56sp, rail headers 22sp, card captions 14sp with a two-line maximum; TV body text never below 14sp. Generous whitespace: 24dp between rails, 16dp between cards, one consistent content edge, 6–7 cards visible on a 1080p TV with room for the focus ring.
- **Chrome disappears.** Home has no title bar and no settings shortcut. The rail is the only persistent chrome; everything else floats over content when invoked.
- **Tune with the gallery.** The native foundation is the starting point; M3 tunes presets, spacing, radii, card sizes, focus visuals, glass/selection/elevation tokens with the UI-kit gallery and records changes in the log.

**Current native foundation (rebuilt greenfield; tuned further in M3):**

- `DodoColors`: Material 3 role-based tokens (`background`, `surfaceContainer*`, `primary`, `onPrimary`, `onSurface`, `onSurfaceVariant`, `outline*`, `error*`, `scrim`, …) plus app roles (`videoBackground`, `focusBackground`, `disabled`); `Emerald` is the default dark palette (deep tonal green-slate canvas, emerald accent).
- `DodoTypography`: native scale `display`, `headline`, `title`, `subtitle`, `body`, `bodySmall`, `label`, `button`, `pin` in Outfit/Poppins.
- `DodoDimens`: 4 dp spacing rhythm (`xs` 4 … `xxl` 48), radii 8/12/16/24/32, card sizes (`poster` 144×208, `landscape` 256×144, `profile`, `episode`, `streamWidth`), icon sizes, focus ring 3 dp, media-card focus scale 1.04.
- `DodoThemePresets`: native preset registry with Emerald as the only initial preset; M3 adds presets. Persisted RN `themePresetId` values map to native presets/defaults in the settings migration; RN `scalingFactor` is not carried over unless M3 decides to reintroduce a native scale.
- `DodoTheme` provides tokens through `CompositionLocal`s and configures Material 3 Expressive from the native tokens: `dodoColorScheme` maps roles one-to-one, shapes come from the radius scale, typography slots from `DodoTypography`, and `MotionScheme.expressive()`. Stock Material 3 components keep their native interaction, ripple and focus state layers (including `LocalIndication`); custom Dodo foundation components pass `DodoFocusIndication` explicitly.
- Missing art uses a tonal tile with the title initial; no RN placeholder asset.

**Tokens to finalize in M3:**

| Group       | Status / values                                                                                                                    |
| ----------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `motion`    | exists: `short` 150 ms, `medium` 250 ms, `long` 400 ms; easing `FastOutSlowInEasing`                                               |
| `scrim`     | `scrim` token exists; gradients to finalize (`background` @ 0 → 0.6 → 1.0 vertically, plus a left-to-right stop on TV)             |
| `elevation` | M3: `floating` uses Compose `Modifier.dropShadow` (black @ 0.35, 24 dp)                                                            |
| `glass`     | M3: `surfaceContainerHigh`/`surfaceContainer` gradient (97% → 94% alpha, top lighter), 1 dp highlight border, soft shadow; no blur |
| `selection` | M3: emerald gradient capsule from the active preset (`primary` lighter at top → darker at bottom), 1 dp highlight                  |

These are tuned at the M3 review and frozen after it.

**Animations.** The performance budget goes here. All are built-in Compose APIs, and on TV only draw-phase or `graphicsLayer` properties animate:

- Focus: the indication animates alpha and stroke width over `motion.short`.
- Media cards on TV: `graphicsLayer` scale 1.0 → `focus.MEDIA_CARD_SCALE` (1.04) with `Modifier.zIndex(1f)` while focused, over `motion.short`.
- Tab bar and rail: the selection indicator animates its position over `motion.medium`.
- Screen transitions: Nav3 `transitionSpec` with fade plus 24 dp horizontal slide over `motion.medium` on phone and tablet, and fade only on TV. Pop transitions are the reverse.
- Hero rotation: `Crossfade` over `motion.long`.
- List changes in My List, Library and addon reorder: `Modifier.animateItem()`.
- Player chrome: controls and up-next use `AnimatedVisibility` with fade and slide over `motion.medium`.
- Skeletons: one `rememberInfiniteTransition` alpha pulse per screen, shared via `CompositionLocal`.
- Images: Coil `crossfade(motion.short)` on hero and details backdrops only; never on rail cards.

**Navigation chrome** (M1 prototype starting point; M3 re-decides the final chrome from the native design foundation):

- Shared floating glass container: vertical `surfaceElevated` gradient (97% → 94% alpha), 1 dp light highlight border, `xl`/`xxl` radius and the `floating` shadow, with no blur. It sits visually above the canvas, never as a flat opaque bar.
- Selected item: moving emerald gradient capsule from the `selection` tokens that slides between positions over `motion.medium`; icon and label switch to the capsule's foreground colour.
- Focus: emerald outline ring drawn outside the item bounds (`DodoFocusIndication.Outline`), so focus stays distinct from the selected fill and the ring is never clipped by the container clip.
- **TV, and tablet in landscape:** a static floating rail (120 dp wide, `xl` radius) with a 48 dp logo tile at the top, Home, Search and Library as icon + label items (icon over 14sp label, M1 prototype style), and the circular profile avatar at the bottom. The rail never expands into a drawer. Settings became a rail item on 2026-12-23, see the [blueprint](redesign/blueprint.md#navigation).
- **Phone, and tablet in portrait:** a floating pill bottom tab bar with Home, Search and Library (icon + label), inset above the system navigation inset; the profile avatar sits in the top bar; content gets matching bottom padding.
- **Account overlay:** the avatar opens a focus-trapped glass overlay (`ProfileSwitcher`) with the profiles only. Switching profile is avatar → tile (two clicks from Home). Switching profile closes the overlay, reloads destinations for that profile and returns Home to the top.
- **M2/M3:** the M2 slice used a temporary flat two-item rail (`DodoNavRail`: 88 dp icon-only). M3 builds the final chrome (rail/tab, labels/icons, glass/selection/focus/avatar slot) from the native design foundation; the `ProfileSwitcher` overlay content is delivered by the Profiles feature milestone.
- On TV, the first screen's content takes initial focus; Back from tab content focuses the selected rail item, and Back on the rail exits. The shell never steals focus while the user navigates content.

**Screen starting points (inputs to the M5 redesign):**

**Superseded by the [blueprint](redesign/blueprint.md) and the [data architecture](redesign/data-architecture.md); where they differ, those win.** The targets below were written for the M2/M3 example screens and are starting points for the M5 redesign, not final designs. The M2 screens in `:shared` are throwaway validation artifacts (see [greenfield-audit.md](greenfield-audit.md)); M3 re-decides the design foundation/chrome first, and the RN audit and per-feature rethink may keep, change or drop any target. Special UI components are built in the owning feature milestone after its UX is decided.

- **Home (the flagship screen; maintainer direction: more customizable, navigable hero, native rail scrolling):**
  - Full-bleed hero at roughly 56% of the viewport height: backdrop, left-to-right and bottom-to-top scrims, and a left info column (max 580dp) with an eyebrow, title or logo, meta chips (year, rating, genres, runtime), a 2–3 line overview and the Play / Details / My List pills. Background and text crossfade on rotation; rotation pauses while the hero has focus or after manual interaction.
  - The hero is navigable, not a static banner. Fresh launch focuses the first rail card; Up from the top rail enters the hero (stage → action row). Left/Right on the hero stage cycles featured titles and updates backdrop, title, meta and actions; Down reaches Play, then the other pills; a subtle `3 / 8` indicator shows position. The hero draws from the configured hero catalog(s). Home customization decides rail order/visibility and hero sources per profile.
  - Rails overlap the hero's lower edge with a gradient hand-off, never a hard panel boundary. **Landscape rails come first:** Continue Watching (16:9 cards, progress bar on the bottom edge, title and episode below), then landscape-enabled catalog rails using `landscapePoster`/backdrop when the source provides it. Poster catalog rails follow. Landscape cards are 16:9 with the caption row (title + meta) below; poster cards show no titles in the rail except the focused card's reserved caption row (title + year). Catalogs with only portrait art stay poster rails.
  - Media cards keep fixed sizes. On TV, focus applies the native `MEDIA_CARD_SCALE` `graphicsLayer` scale, an emerald outline outside the bounds and `zIndex(1f)`; caption rows stay reserved so focus and image loading never move the grid. Rail images do not crossfade; placeholders and skeletons hold the exact card bounds.
  - **Native rail scrolling (maintainer direction):** the focused card stays in the second place until the row ends; never jump to the end of the row or inherit RN scroll quirks. Up/Down restores each rail's column and keeps the row header visible; Left reaches the rail; Right returns to the same card. Returning from Streams or Player restores the card and scroll position; switching profile resets Home to the top.
- **Add-ons (home: Settings → Add-ons):** two-pane glass layout on TV: install panel on the left with helper copy, URL field and emerald install action; installed list on the right with a logo/monogram tile, name, manifest URL, catalog-count chips and a destructive remove icon. Inline progress, empty state, toast feedback; phone stacks the install panel over the list.
- **Details:** full-bleed backdrop, a left info column (logo or title, chips, description with "Show more"), action pills (Play/Resume with progress, My List, Trailer) and overflow "…" menus, segmented Episodes/Cast/Trailers control, season chips. Maintainer direction: keep the general contents and refine. Downloads adds its action with its own milestone.
- **Streams:** a right-side floating panel over the dimmed details backdrop on TV and tablet (bottom sheet on phone), with glass fill and a 28dp radius. Header title/episode; stream rows grouped by source with add-on/source logo/name and quality badges from `stream-info`, disabled rows muted; first playable stream focused; overflow "…" menus for secondary actions; Back closes and restores the originating card.
- **Player:** minimal chrome over video: top fade with back, title and episode/quality; bottom glass control bar with elapsed/total times, seek bar and ±10 s / play-pause cluster. Maintainer direction: keep the general UI, redesign chapter markers (segmented seek bar, clear chapter labels/skip affordances, focus previews). Auto-hides while playing; first input reveals it; controls keep the `player-controls-overlay` / `player-controls-invisible-area` tags.
- **Search:** a large search field, with results grouped as rails; meta aggregation/caching and first-class meta providers are M5 architecture questions.
- **Library:** maintainer direction: separate History from Continue Watching, give History an intuitive UI with search and filtering, and make My List and History richer. Downloads is in scope since the M5 kickoff.
- **Settings:** a primary destination; its pages are listed there and pushed.
- **Profiles:** "Who's watching?" with large avatars and outline focus.
- **Modals:** dialogs on TV, bottom sheets on phone.
- **Toasts:** pill toasts, top-centre on TV and above the tab bar on phone.

**Component set (`:core:designsystem`, built on Material 3 Expressive):**

Stock Material 3 components and their native state layers, motion and semantics come first. A Dodo component is a thin wrapper that supplies strings, sizing tokens, initial focus and semantics; custom foundations are used only where Material 3 has no component (navigation chrome, media cards) or where a stock component fails on TV (documented in the implementation log). The table is M3's starting list: component names, APIs and sizing are native-owned. M3 builds the high-level shared components; feature-specific components are created in the owning feature milestone after its UX is decided.

| Component                           | Notes                                                        |
| ----------------------------------- | ------------------------------------------------------------ |
| `DodoButton`                        | `Primary`, `Secondary`, `Tertiary`, `Destructive`; height 48 |
| `DodoIconButton`                    | —                                                            |
| `MediaCard`, `ContinueWatchingCard` | Outline focus, TV scale                                      |
| `DodoListItem`                      | Background focus                                             |
| `DodoSwitchRow`                     | —                                                            |
| `DodoSliderRow`                     | —                                                            |
| `DodoTextField`                     | —                                                            |
| `DodoChip`                          | —                                                            |
| `DodoSegmentedControl` (tabs)       | —                                                            |
| `DodoDialog`, `DodoBottomSheet`     | —                                                            |
| `DodoDropdownMenu`                  | Context/overflow "…" menus across the app                    |
| `PickerModal`                       | Radio list                                                   |
| `DodoProgress`                      | Linear and indeterminate                                     |
| `ToastHost`                         | —                                                            |
| `LoadingIndicator`                  | Logo animation                                               |
| `Skeleton`                          | —                                                            |
| `SectionLabel`                      | Applies `uppercase()`                                        |
| `TabBar`, `NavRail`                 | —                                                            |
| `BackdropScaffold`                  | —                                                            |

Layout:

- Adaptive layout uses native window size classes (Material 3 adaptive / Compose: Compact/Medium/Expanded plus height/posture) rather than an app-wide `isTv`/device-class flag. Input modality comes from the focus system; TV-specific behavior lives only in platform integration or the design system where Android requires it (e.g. IME handling). Repository rules carry over: tokens only, string resources only, and focus and selected states stay distinct.

**Fonts and icons:**

- Fonts: Outfit and Poppins 400/600/700 TTFs and OFL texts are native Compose resources in `composeResources/font/` and `files/licenses/` (copied from the public font packages in M0.3). M3 tunes the native typography scale with the gallery.
- Icons: Lucide (`com.composables:icons-lucide-cmp`) is chosen, so there is no Ionicons/MDI importer, no `packages/native-assets`, and no `native-icons` check. The Profiles feature maps the 35 persisted Ionicons `avatarIcon` values to Lucide or a new avatar set (user-data mapping, not an icon-set commitment).

### Focus model

These patterns live once, in `:core:designsystem` `focus/`. Feature code never handles navigation keys itself. Each feature plan defines its own focus graph with these primitives. The Compose mechanisms (focus groups/restorers, `FocusRequester`, draw-phase indication) are native and likely stay; the M2 visuals/scales/top-pivot rules are starting points for M3.

- `DodoFocusIndication.Outline`, `.Background` and `.None` are `IndicationNodeFactory` nodes:
  - They observe `FocusInteraction` and animate in the draw phase only.
  - `Outline` draws a `focus.borderWidth` rounded stroke (radius `l`, `primaryBackground`) outside the bounds. It is used for `MediaCard` and `ContinueWatchingCard` only.
  - `Background` draws a `focusBackground` rounded rect behind the content.
  - These replace `Focusable.tsx:89-121` for custom foundation components. Stock Material 3 components keep their native Material 3 focus state layers; no per-component indication overrides on top of Material 3 controls.
- `Modifier.dodoClickable(onClick, onLongClick = null, indication)` wraps `combinedClickable(interactionSource = null, indication)`.
- Rails, the nav rail and menus use `Modifier.focusRestorer().focusGroup()`. Left from content reaches the nav rail through 2D search; right restores the last content item.
- `rememberFocusMemory()` plus `Modifier.restorableFocus(key, memory)` keep the last focused key in `rememberSaveable` and refocus it when the screen re-enters composition. Nav3's saveable-state decorator keeps the key and `LazyListState`.
- `Modifier.initialFocus()` attaches a `FocusRequester` and requests focus in `LaunchedEffect` when there is no memory. It replaces the `index === 0 && Platform.isTV` pattern.
- Rails use `scrollsAsWhole(atStart = true)` inside `ProvideFocusScrollMargin`: every rail comes to rest at the same height with its title visible. Focusing the hero scrolls to the top.
- Back on tab content focuses the nav rail; back on the nav rail exits the app (`BackHandler` in the tabs scaffold). This reproduces `ResponsiveLayout.tsx:40-49`.
- Text fields: the design-system field releases focus on Up/Down and opens the keyboard on center via `LocalSoftwareKeyboardController.current?.show()`, with `showKeyboardOnFocus = false`; touch taps use the platform IME. No `isTv` flag.

**Material 3 TV rules (from the M1 bake-off):**

- Keep stock Material 3 components, shapes, state layers and motion. Dodo wrappers add strings, token sizing, semantics and initial-focus orchestration; they do not restyle components or stack a second indication on top.
- Screens, tabs, dialogs and panels request initial focus on TV with a `FocusRequester` and `LaunchedEffect` (first control, selected nav item, first option in an overlay, Cancel in destructive confirmation). This uses the `initialFocus()` helper where memory applies.
- Overlays that are not stock Material 3 modal components use a pointer-only scrim (`pointerInput` + `detectTapGestures`), never a `clickable` scrim that would become a D-pad target. Stock Material 3 dialogs and bottom sheets keep their own scrim and focus trap.
- Context menus use stock Material 3 `DropdownMenu` and `DropdownMenuItem` with the Material 3 shape/container/elevation parameters. The prototype's hand-rolled clickable menu rows and per-row `MutableInteractionSource` indication overrides are not carried over.
- M3 `OutlinedTextField` consumes D-pad up/down and traps focus between controls on TV. The Dodo text field needs a TV traversal and IME strategy (foundation-based field only if the stock component cannot be made traversable with supported parameters).

### Persistence and legacy adoption (deferred reference)

The new app has its own storage, designed in M5 and built with its features. What it takes over from RN is decided and built in [M4](plan/m4-legacy-migration.md). The notes below are older and only reference. Schema freeze applies once the native schema ships its first release.

- **SQLite.**
  - SQLDelight `.sq` files declare the exact final RN schema: tables and indexes of `src/db/drizzle/migrations.ts` m0000–m0008 after all `ALTER`s, with column order following the ALTER order.
  - This baseline is schema version 1. Later changes are `1.sqm`, `2.sqm`, … with `verifyMigrations = true` and committed `.db` snapshots.
  - The file is `filesDir/SQLite/dodostream.db` on Android (expo-sqlite default, `SQLiteModule.kt:36`) and `~/.dodostream-dev/dodostream.db` in JVM tests. It runs in WAL mode.
- **`LegacyDatabaseAdopter`** (commonMain, behind `RawSqlConnection`), run before the SQLDelight driver opens:
  1. If `PRAGMA user_version >= 1`, do nothing.
  2. Else, if `__drizzle_migrations` exists:
     1. Read `max(created_at)`.
     2. Apply, in order and in one transaction, every entry of the journal embedded in `src/db/drizzle/migrations.ts` (9 entries idx 0–8, tags and `when` values verbatim) whose `when` is greater than that maximum. Split statements on `--> statement-breakpoint`.
     3. Set `user_version = 1`, leaving `__drizzle_migrations` in place.
  3. Else, do nothing: SQLDelight creates version 1.
- **Settings.** There are eight typed DataStores under `filesDir/datastore/`, each model with `schemaVersion: Int = 1`. Each has a `DataMigration` importing from `databases/RKStorage`, table `catalystLocalStorage(key, value)` (`ReactDatabaseSupplier.java:25-32`; `AsyncStorage_useNextStorage` is unset). The import runs only when the DataStore file doesn't exist and the key does. It parses the Zustand envelope `{"state":…, "version":N}` and applies a Kotlin port of that store's `persist.migrate`.

  | DataStore           | RKStorage key                                            | RN source                         |
  | ------------------- | -------------------------------------------------------- | --------------------------------- |
  | `profiles.json`     | `profiles-registry`                                      | `src/store/profile.store.ts`      |
  | `addons.json`       | `addon-storage` (v3)                                     | `src/store/addon.store.ts`        |
  | `playback.json`     | `playback-storage` (v2, `migratePersistedPlaybackState`) | `src/store/playback.store.ts`     |
  | `integrations.json` | `integrations-registry` (v2)                             | `src/store/integrations.store.ts` |
  | `home.json`         | `home-settings-storage`                                  | `src/store/home.store.ts`         |
  | `ui.json`           | `ui-settings-storage`                                    | `src/store/ui.store.ts`           |
  | `app-settings.json` | `app-settings-storage`                                   | `src/store/app-settings.store.ts` |
  | `local-server.json` | `local-server-store`                                     | `src/store/local-server.store.ts` |

  RKStorage is opened read-only and never modified.

- **Pre-SQLite history import.** Port `src/db/migrations.ts`: when RKStorage `sqlite-migration-v1-done` is not `'1'`, import `watch-history-storage`, `continue-watching-storage` and `my-list-storage` once after adoption. `legacyHistoryImported` in `app-settings.json` marks it done.
- **Downloads.** Files stay in `filesDir/downloads/<file_name>` (`RNBackgroundDownloaderModuleImpl.kt:277` + `DOWNLOADS_DIRECTORY_NAME`).
- **Schema freeze.** Models change freely until the first `next` (beta) release. After that, every change needs a `schemaVersion` bump with a `DataMigration`, or a `.sqm` file. The native schema is designed in M5; the legacy adoption notes above apply only if M4 is later scheduled.

## Milestones and workflow

### Phases

1. **Base (M0–M3).** Infrastructure, the component base bake-off, the validation slice, and the native design foundation + UI kit + one gallery screen (M3). M4 (legacy user-data migration) is deferred. RN feature logic/clients are not ported before M5; feature work starts only after the base is complete.
2. **Redesign (M5).** Audit the RN UI and architecture (plus the maintainer's daily-use learnings), rethink the full architecture and UI with the maintainer (including the overarching product choices and greenfield cleanup from [greenfield-audit.md](greenfield-audit.md)), and write the new feature implementation plan. Output: `native/docs/redesign/{rn-audit,blueprint}.md` and the feature milestone files.
3. **Feature milestones.** One feature per milestone. Order and grouping are set by M5 from dependencies; the proposed order below is the starting point. Each milestone still audits and rethinks its own surface before writing the plan and implementing.
4. **Release gates.** Release proof and beta, DodoStream Next release; RN retirement and optional legacy migration are decided later.

### Per-feature milestone procedure

Before implementation, each feature milestone completes these steps and writes the result into its milestone file:

1. **Audit the RN app.** Look at the current UI and architecture for this feature: routes/screens/overlays, components, stores/hooks, data flow, navigation, tests, Maestro flows, known pain points, and the maintainer's daily-use opinions. [rn-feature-inventory.md](rn-feature-inventory.md) is the starting index, not a substitute for reading `src/` and asking the maintainer.
2. **Rethink UX and architecture.** Decide with the maintainer what the feature should be now, not just how to port it: goals, TV/tablet/phone layouts and flows, information hierarchy, focus/navigation, loading/empty/error/offline states, data/state ownership, module boundaries, and what RN behaviour to keep, change or drop (with reasons). Overarching product choices from the M5 blueprint are binding until deliberately revised in the blueprint.
3. **Write the implementation plan.** Fill in the milestone file with the agreed scope and non-goals, UX/architecture spec, checkpoint slices, data/compatibility notes, test/flow plan and acceptance evidence. Do not code before the plan is agreed in the milestone kickoff/steering review.
4. **Implement and verify.** Follow `slice-development`: one observable behaviour per checkpoint commit, lowest meaningful verification level, live TV/phone/tablet checks through agent-device, app flows and screenshots on the desktop target, then the milestone steering review.

The maintainer is part of steps 1–2. Their experience with the current RN app is product input; the RN implementation is never the default answer.

### Rules for every milestone

- Each numbered step is one checkpoint commit (Conventional Commit subject). It leaves `native/gradlew -p native dodoVerify` and `pnpm verify:ci` green.
- Each milestone ends with a steering review. The implementer stops, presents the listed evidence, and waits for the maintainer's decision.
- Until the Remove RN milestone, `src/` changes only for RN bug fixes.
- Every screen has TV, tablet and phone layouts in the same composables.
  - Reuse an RN `testID` as `testTag` when the same control survives; redesigned controls get descriptive stable tags. `semantics { testTagsAsResourceId = true }` at the root. The fixture addon contract and dev app ID stay.
  - RN tests are reference material: port or adapt the behaviors that add value and add native tests for new behavior. There is no test-parity gate in the initial scope.
  - Add `desktopTest` `runComposeUiTest` focus tests driving `FocusManager.moveFocus` for each new focus graph.
  - Add app flows and screenshots on the desktop target in the owning feature milestone (`AppTest`, `assertScreenshot`).
- **UI kit.** The native design foundation was rebuilt after M2; M3 extends and tunes it, ships the high-level shared components, final chrome and one gallery screen. Feature-specific components are created in the owning feature milestone after its UX is decided.
- **Strings.** Never hardcode UI copy. Add copy directly to `native/core/designsystem/src/commonMain/composeResources/values/strings.xml` plus matching `values-de/strings.xml` and `values-pt/strings.xml` entries; keep keys and format placeholders identical across locales (`StringResourcesTest` checks parity). Key names are native-owned and follow feature areas; no JSON generator.

### Milestone index

`built` means that everything possible without the maintainer is in the app and only a real-world check is missing; `started` means that some slices are in the app.

The order below was set in M5: each feature depends only on earlier ones. The data foundation was added because every later feature relies on it. Feature files are named by slug so reordering does not renumber them.

| Milestone                                    | File                                                            | Status              | Focus / dependencies                                                                                                                  |
| -------------------------------------------- | --------------------------------------------------------------- | ------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| M0: bootstrap                                | [m0-bootstrap.md](plan/m0-bootstrap.md)                         | complete            | Gradle skeleton, repo gates, asset pipelines, theme core                                                                              |
| M1: component-base bake-off                  | [m1-component-bake-off.md](plan/m1-component-bake-off.md)       | complete            | Material 3 Expressive chosen                                                                                                          |
| M2: validation slice                         | [m2-validation-slice.md](plan/m2-validation-slice.md)           | complete            | Add-ons, many catalogs/cards, streams, player, E2E switch                                                                             |
| M3: design foundation, UI kit and gallery    | [m3-ui-kit-and-gallery.md](plan/m3-ui-kit-and-gallery.md)       | complete            | Extend/tune native foundation (presets, glass/selection/elevation), high-level components, one demo gallery screen, chrome/animations |
| M4: legacy user-data migration               | [m4-legacy-migration.md](plan/m4-legacy-migration.md)           | built               | Profiles and add-ons, a page at the first start, app ID of the RN app; the real update needs the signing key                          |
| M5: redesign                                 | [m5-redesign.md](plan/m5-redesign.md)                           | complete            | RN audit → architecture/UX blueprint + product direction + native storage/meta/source architecture → feature plan                     |
| Feature: App shell and navigation            | [feature-app-shell.md](plan/feature-app-shell.md)               | complete            | Boot, routing, nav chrome, back/focus, toasts, language, overflow-menu pattern; needed by all                                         |
| Feature: Data foundation                     | [feature-data-foundation.md](plan/feature-data-foundation.md)   | active              | Databases, request layer, cache, journal, playback recorder; needs app shell                                                          |
| Feature: Profiles, onboarding and switcher   | [feature-profiles.md](plan/feature-profiles.md)                 | built               | Setup wizard, profile gate/PIN, editor/avatars, profile switcher; needs app shell                                                     |
| Feature: Content sources and add-ons         | [feature-add-ons.md](plan/feature-add-ons.md)                   | built               | Stremio SDK/add-ons first, source abstraction open for other kinds; per-profile config; meta caching/aggregation; needs profiles      |
| Feature: Search and catalog browsing         | [feature-search.md](plan/feature-search.md)                     | active              | Search fan-out, meta aggregation, grouped results, catalog grid/paging; needs content sources + profiles                              |
| Feature: Media details                       | [feature-media-details.md](plan/feature-media-details.md)       | built               | Info, seasons/episodes, cast/trailers, actions (My List, mark watched); needs add-ons + profiles                                      |
| Feature: Stream selection                    | [feature-stream-selection.md](plan/feature-stream-selection.md) | built               | Stream list/grouping/filtering, episodes, external handoff; needs details + add-ons                                                   |
| Feature: Player                              | [feature-player.md](plan/feature-player.md)                     | active              | Session, controls, new chapter markers, resume/progress, audio/subs, skip, up-next, VLC fallback; needs streams                       |
| Feature: Library (History, My List, CW)      | [feature-library.md](plan/feature-library.md)                   | active              | Separate History from Continue Watching; rich History search/filter + My List; needs profiles, details, player data                   |
| Feature: Home                                | [feature-home.md](plan/feature-home.md)                         | started             | Customizable Home, navigable hero, native rail scrolling, rails; needs content sources, details/streams/player, library               |
| Feature: Settings                            | [feature-settings.md](plan/feature-settings.md)                 | started             | Settings IA, appearance/playback/subtitle/data pages, wiring feature settings; needs shell/player/library                             |
| Feature: Trakt                               | [feature-trakt.md](plan/feature-trakt.md)                       | built, devices open | Sync engine for both services, sign-in by code, playback events; needs data foundation, library, player                               |
| Feature: Simkl                               | [feature-simkl.md](plan/feature-simkl.md)                       | built, devices open | Same shared sync core; needs Trakt milestone shared pieces                                                                            |
| Feature: Downloads                           | [feature-downloads.md](plan/feature-downloads.md)               | built, devices open | Offline downloads for episodes, seasons and movies; needs streams, player, library, settings                                          |
| Feature: Remote control                      | [feature-remote-control.md](plan/feature-remote-control.md)     | planned             | Part of 1.0.0 (maintainer, 2026-12-24). Local server router + embedded remote UI + pairing/PIN; needs add-ons/shell/settings/player   |
| Feature: What's New, About and release check | [feature-whats-new-about.md](plan/feature-whats-new-about.md)   | started             | About, release check and update are built; What's New comes after 1.0; needs settings/shell                                           |
| Feature: More languages                      | [feature-languages.md](plan/feature-languages.md)               | planned             | Part of 1.0.0 (maintainer, 2026-12-24), once all texts are final; Spanish first                                                       |
| Release: release proof and beta              | [release-parity-beta.md](plan/release-parity-beta.md)           | planned             | Native tests/strings audit, app flows and screenshots, Next beta build; no parity or upgrade gate for now                             |
| Release: DodoStream 1.0                      | [release-cutover.md](plan/release-cutover.md)                   | planned             | Pipeline, signing, assets; installs as an update of the RN app; 0.99.0 comes first                                                    |
| Release: repository, CI, automation          | [release-repository.md](plan/release-repository.md)             | planned             | Before the merge to `main`: CI, releases, Renovate, `native/` to the top level, docs of the state as it is                            |
| Release: remove RN                           | [release-remove-rn.md](plan/release-remove-rn.md)               | planned             | Part of the row above                                                                                                                 |

## Critical files and anchors

- `src/db/drizzle/migrations.ts`: legacy migration SQL and journal `when` values (reference only; M4 legacy migration deferred).
- `src/store/*.store.ts` `persist({ name, version, migrate, partialize })`: legacy RKStorage keys/versions (reference only; M4 deferred).
- `src/components/basic/Focusable.tsx:89-121` and `src/theme/theme.ts:48-282`: RN focus/token reference only; the native design foundation was rebuilt greenfield.
- `scripts/e2e/android-build.mjs` and `scripts/e2e/build-release.mjs:66-100`: where `--app native` plugs into the E2E route.
- `src/components/video/VideoPlayerSession.tsx`: the player session logic audited in the Player milestone.
- [rn-feature-inventory.md](rn-feature-inventory.md): RN routes, components, stores, hooks, tests and flows per feature; starting index for M5 and each feature audit.
- [greenfield-audit.md](greenfield-audit.md): RN carryovers in the M0–M2 base and their disposition; input to M3/M4/M5 and every feature.
- [product-direction.md](product-direction.md): maintainer product direction and deferred architecture hooks (Home customization, hero, rail scrolling, History/My List, chapter markers, overflow menus, storage/meta caching, TMDB/TVDB, other kinds of sources).
- [roadmap.md](roadmap.md): ideas after the first version, with the reason and prerequisite for each.

## Verification

- **Every checkpoint:** `pnpm --silent verify:agent --only native,native-conventions` from the repo root. Run `pnpm verify:workflows` when `.github/workflows/**` changes.
- **Live UI:** install `:androidApp:assembleDebug` through an agent-device session on the emulator (the L4 sequence in `native/AGENTS.md`). There is no desktop app.
- **Bake-off (M1, done):** variants B, C and D ran on the TV emulator through agent-device; D (Material 3 Expressive) was chosen. Phone emulator and Chromecast HD runs and the comparison metrics were not done before the decision.
- **Validation (M2, done):** the steering-review list and M2 live checks were exercised on the TV emulator; Chromecast HD, phone/tablet emulators and Maestro flows remain open (see the log).
- **Legacy safety (M4, only if scheduled):** `native/gradlew -p native :core:data:desktopTest --tests "*LegacySchemaEquivalenceTest*" --tests "*Legacy*Migration*"`.
- **Focus:** `desktopTest` `runComposeUiTest` tests per feature focus graph. Example from M2: on Home, `moveFocus(Down)` ×2, `Right` ×3, `Left` ×5 → the nav-rail Home item is focused; `Right` → the rail-2, column-4 card is focused again.
- **Flows:** `AppTest` flows and `assertScreenshot` on the desktop target; no Maestro. Each feature adds its own.
- **Release:** release-proof/beta gate, then the Next release pipeline; no in-place upgrade from RN unless legacy migration is scheduled later.

## Assumptions and contingencies

- **Assumptions:**
  - iOS and tvOS builds are dropped.
  - Integration tokens stay unencrypted, as today.
  - No PiP and no media notification; neither is used in `src/` unless the M5 blueprint changes it.
  - The active profile isn't persisted across cold starts (revisit in the Profiles rethink).
  - No benchmarking or baseline-profile generation; library baseline profiles apply via ProfileInstaller.
  - No blur-based glass effects; glass panels are translucent gradient fills.
- **Contingencies:**
  - **The chosen base lacks a component in the set**, or a primitive doesn't respond to D-pad keys. Build that component in `:core:designsystem` on Compose foundation (`focusable`, `onKeyEvent` inside the component only), with the same API shape as its siblings.
  - **`AndroidSqliteDriver` rejects the absolute DB path.** Run `PRAGMA wal_checkpoint(TRUNCATE)`, then copy `dodostream.db` once into `getDatabasePath("dodostream.db")`, keeping the original.
  - **`LocalBringIntoViewSpec` isn't in commonMain** for the chosen Compose Multiplatform version. Provide the pivot spec via `expect val` from `androidMain`/`desktopMain`.
  - **`Modifier.dropShadow` is missing** in the chosen Compose Multiplatform version. Use `Modifier.shadow(elevation, shape)` with the `elevation.floating` token.
  - **The EAS keystore can't be exported.** Stop before the beta release and ask the maintainer: an in-place upgrade is impossible without it.
  - **The Chromecast HD reports only `armeabi-v7a`.** Install that split APK; all ABIs are built regardless.

# Greenfield audit: RN carryovers in the native base

Audit of everything in `native/` (code, tests, build logic, scripts, docs) that came from the React Native app and would otherwise bias the native rewrite. The goal is a **greenfield native app (DodoStream Next)**: RN is the product reference and the E2E fixture source, not the design system, architecture or behavior spec. Legacy user-data compatibility is deferred to an optional later milestone (M4).

Rule of thumb: anything RN-derived may change in M3 (design foundation), M5 (redesign) or the owning feature milestone. Current M0–M2 screens are validation artifacts, not a baseline to preserve.

## Status after cleanup

Resolved in the post-audit cleanup:

- **Design foundation replaced** (commit `b8dc922`): native `DodoColors` (Material 3 role names, Emerald default), `DodoTypography` (native `display`…`pin` scale), `DodoDimens` (native 4 dp rhythm/radii/card sizes/focus), `DodoThemePresets` (Emerald only), one-to-one Material 3 mapping, no density scaling, tonal initial fallback instead of the RN placeholder asset, native window background. The "Design system: theme, tokens, presets" and "Components and focus helpers" findings below describe the pre-cleanup state; remaining component/chrome/gallery work is M3.
- **Strings/i18n replaced** (commit `4813f6e`): native Compose resources (`values/strings.xml`, `values-de/strings.xml`, `values-pt/strings.xml`) with native keys/copy and a locale key/placeholder parity test. Removed `scripts/native/generate-strings.mjs`, its tests, the `native-strings` gate and all `src/i18n`-generated XML files. The strings findings below are historical.
- **Stale/RN comments cleaned** in touched code; `native/AGENTS.md` and plans updated (greenfield rule, native design foundation, native strings, product direction in [product-direction.md](product-direction.md)).
- **DodoStream Next app foundation**: native app labelled DodoStream Next, release applicationId `app.dodora.dodostream.next`, one application id for every build type since M3 (the temporary `.dev` package is gone), own version source `native/version.properties` (0.1.0), standard debug signing (Expo debug keystore/upgrade path removed), native launcher artwork under `native/assets/app/`, `prod` flavor and release-check channel removed for now.
- **`isTv`/device-class plumbing removed**: no `PlatformEnvironment.isTv`, `LocalIsTv`, E2E orientation fields or `DodoTheme(isTv=...)`; focus scale is focus-driven, text-field IME/keyboard handling no longer branches on TV, and adaptive layout is planned with window size classes.

Still open (decided later):

- M2 validation screens/tags/copy and example behavior (replaced by feature milestones and the M5 blueprint).
- Network/data constants, formatters, Stremio client tunables (content-source/network slice: Stremio SDK first, with a boundary for other kinds of sources and meta aggregation; see [product-direction.md](product-direction.md)).
- E2E harness moving from the temporary dev package id to Next and rewriting flows/selectors.
- Tests/fixtures pinned to RN flows/strings where they still exercise validation UIs.
- Legacy migration (M4) deferred: legacy SQLite/DataStore/download import and persisted RN setting/identifier mappings (`themePresetId`, dropped `scalingFactor`, `avatarIcon`, `last_stream_id`).

## Temporary harness contracts (until the E2E harness moves to Next)

- **RN flow package** `app.dodora.dodostream.dev` (RN app only since M3) and fixture addon (`packages/e2e-addon`, `/manifest.json` readiness probe), universal dev-release APK and `--app rn|native` runner path. Test tags, selectors and Maestro flows are not contracts: rewrite them with each feature and re-record baselines.
- **Release identity** is now `app.dodora.dodostream.next` (DodoStream Next) with `DODO_KEY*` signing for `nextRelease`; debug/dev builds use standard Android debug signing. `prod` flavor and RN upgrade signing/Expo debug keystore are gone.
- **Version** comes from `native/version.properties` (0.1.0), independent of the RN `package.json`.
- **Repository coexistence**: `native/` beside the RN app; shared root tooling stays until RN retirement is decided. Root `AGENTS.md` RN UI/data invariants describe the RN app only.

## Deferred legacy migration (M4, only if scheduled)

If importing RN user data is scheduled later, these become requirements again (see [m4-legacy-migration.md](plan/m4-legacy-migration.md) and the reference section in [migration-plan.md](migration-plan.md)):

- Legacy SQLite adoption (RN schema m0000–m0008, `LegacyDatabaseAdopter`, pre-SQLite history import), downloads directory layout.
- Legacy DataStore import from the eight RKStorage envelopes.
- Persisted identifier/setting mappings: `themePresetId`, dropped `scalingFactor`, Ionicons `avatarIcon` names, `watch_history.last_stream_id` / `getStreamStableId`, `lastSeenWhatsNewId`, language, other settings.

## RN-derived carryovers in the current base

### Build, identity and assets

- `AndroidManifest.xml`: `android:configChanges` is commented as matching the RN app; `usesCleartextTraffic="true"` is global (fixture HTTP); `singleTask`; theme is platform `android:Theme.Material.NoActionBar`.
- `themes.xml`: `window_background` literal `#FF181A20` = RN `DodoColors.mainBackground`; must follow the native theme once defined (or use a theme resource).
- `GenerateLauncherResources.kt`: resized the RN app artwork. **Dropped 2026-12-24:** Next has its own mark; the adaptive icon and the TV banner are resources of `:androidApp`.
- `native/gradle/libs.versions.toml`: Lucide comment frames the icon choice as replacing RN Ionicons/MDI. The choice stands; the framing is historical.
- `DodoBuild.kt`: base package `app.dodora.dodostream` and `repositoryRoot` (parent of `native/`); fine while the RN app shares the repo.
- `KmpComposeConventionPlugin.kt`: comment says Compose "never Material"; stale since Material 3 is allowed in `:core:designsystem`.

### Design system: theme, tokens, presets

All of these were copied from `src/theme/theme.ts` / `src/theme/theme-presets.ts` and are **RN baseline values, not approved native design decisions**:

- `DodoColors.kt`: 25 token names follow RN Restyle (`mainBackground`, `cardBackground`, …); `Palette` values from RN; `Emerald` default.
- `DodoThemePresets.kt`: "the 18 presets of the React Native app, keyed by the same IDs" (accent presets and 6 novelty themes); `DodoThemeTest` asserts all 18 RN IDs.
- `DodoDimens.kt`: spacing 4/8/16/24/32/40, radii 6/12/16/24/32, card sizes 140×200 / 240×140 / 140×180 / 240×120, stream width 340, icon sizes, focus scales 1.01/1.05/1.1 and 4/3 dp borders — from RN.
- `DodoTypography.kt`: exact RN families/weights/sizes/line heights mapped into `header`, `subheader`, `sectionLabel`, `cardTitle`, `pinCode`, `body`, `bodySmall`, `caption`, `button`. Fonts come from `@expo-google-fonts/*` packages.
- `DodoTheme.kt`: `DodoScaling` default 0.8, range 0.4–2.0, step 0.05, applied by multiplying density — from RN's persisted scaling factor.
- `DodoMaterialTheme.kt`: Material 3 color roles are synthesized by `lerp` from RN token colors; Material typography slots map RN styles; Material shapes map RN radii. This is a token bridge, not a designed Material 3 color/type system.
- `DodoMotion.kt`: 150/250/400 ms + `FastOutSlowInEasing`; a native starting point (not RN), tune in M3.
- Tests that pin RN values: `DodoThemeTest` (18 RN preset IDs, scaling), `DodoMaterialThemeTest` (role/typography mapping), `DodoThemePresets` comments.
- `no_poster_portrait.png` in `composeResources/drawable` is copied from RN `assets/no-poster-portrait.png`.

### Components and focus helpers

High-level components exist, but their sizing, state visuals and some structures are RN ports; special components are still missing (they belong to M3/features):

- `DodoButton.kt` / `DodoIconButton`: 50 dp height, 24 dp horizontal padding, variant colors; no expressive button shapes/sizes yet.
- `DodoCard.kt`, `DodoListItem.kt`: `DodoListItem` is a custom foundation row (RN-style background focus) rather than a Material 3 list component; `DodoCard` is a flat `Surface` with 16 dp padding.
- **Resolved in M3.3** (labelled adaptive rail and tab bar). Previously: `DodoNavRail.kt`: 88 dp icon-only flat rail, 56 dp items, `nav-<key>` test tags, no labels/glass/selection capsule/logo/profile slot. The plan's M3 chrome is not implemented; M2's temporary Addons entry is still in `TabsScaffold`.
- `DodoTextField.kt`: `onPreviewKeyEvent` handling for TV Up/Down/Center — a workaround for the stock `OutlinedTextField` TV focus trap. Re-evaluate with the design foundation (native API or documented workaround).
- `DodoToastHost.kt`: 3000 ms hardcoded duration, RN-style toast chrome, `dodo-toast` tag. Replace with the native toast design and tokenized timing.
- `MediaCard.kt`: 140×200 from `DodoDimens.cardSizes.media`, 1.05 TV scale, 4 dp outline focus, RN placeholder asset; test tags are added by screens (`media-card-<id>`).
- Focus helpers (`FocusMemory`, `restorableFocus`, `initialFocus`, `bringIntoViewOnFocus`, `TopPivotBringIntoViewSpec`, `DodoFocusIndication`) encode M2/RN focus-restoration and top-pivot behavior. The Compose mechanisms (focus restorer, focus groups, draw-phase indication, `FocusRequester`) are native and likely stay; the specific visuals/scales and top-pivot rule are design decisions for M3.
- `scripts/native/verify-conventions.mjs`: good native maintainability rules (Material 3 only in designsystem, literals confined, no key handling in features), but its `text-literal` message and the string pipeline point at `src/i18n`. Keep the rules, update paths/wording when the string source moves.

### Strings / i18n

- `scripts/native/generate-strings.mjs` reads `src/i18n/{en,de,pt}/*.json` (RN source of truth), maps RN keys/namespaces to `strings_<ns>.xml`; `native/core/designsystem/build.gradle.kts` and `StringResourcesTest.kt` read the same RN directory; generated XML headers reference `src/i18n/...`.
- String keys and namespaces are RN keys (`navigation_home`, `settings_menu_addons_title`, `settings_addons_*`, `player_*`, `media_*`, …). Most are unused until features; copy is RN wording.
- `native/AGENTS.md` tells agents to edit `src/i18n/<lang>/*.json`; under greenfield the native app should own its string source and be free to rename/re-key copy. Move the source to a native-owned location in M3/M5 (RN file copy stays frozen for the RN app until removal) and update generator, test input and gate.
- Persisted UI settings (`themePresetId`, `scalingFactor`, language) need a mapping to native identifiers, not preservation of RN preset names.

### M2 example screens and navigation (throwaway validation artifacts)

TV-only, single-form-factor, built to prove the M2 slice; not the final UX:

- `App.kt`: one `TabsRoute` hosting `TabsScaffold` with Home and temporary Addons tab; root back moves focus to the rail then exits (RN `ResponsiveLayout` behavior). No profile gate, Search/Library/Settings/account overlay, no phone/tablet layouts, no `LocalBreakpoint`.
- `TabsScaffold.kt`: flat two-item `DodoNavRail` (Home, Addons); `nav-home`/`nav-addons` tags.
- `HomeScreen.kt` + `CatalogRowViewModel.kt`: catalog rails only (no hero, Continue Watching, My List, landscape rails, hero settings, skeleton); one rail per eligible catalog; focused title line under header; enrichment through meta store with 3 concurrent requests; tags `media-card-<id>`, item key `catalog:<addonId>:<type>:<catalogId>`, top-pivot scroll.
- `AddonsScreen.kt`: global add-ons only, `addons.json` (not RN's per-profile `addon-storage` shape yet), single-column form, URL must end with `manifest.json`, tags `addon-manifest-input`, `addon-install-button`, `addon-card-<id>`, `addon-remove-<id>`, toast text built from RN success/error strings. M4 must replace the model; M5 decides UX.
- `StreamsScreen.kt` + `StreamsViewModel.kt`: episodes-first list then streams, direct URLs only (`isStreamPlayable`), non-direct rows disabled with a comment "until M6", RN tags `streams-back`, `episode-<id>`, `stream-<stableId>`, RN episode/player title formatting (`S1E1 – Title`). No panel/grouping/badges/filtering/autoplay/external handoff.
- `PlayerScreen.kt` + `PlayerViewModel.kt`: minimal TV controls, starts hidden and reveals on center click, no auto-hide, no scrub bar/panels/subtitles/up-next/stats/resume, RN tags `player-controls-invisible-area`, `player-controls-overlay`, `player-back`, `player-play-pause`, `player-seek-backward`, `player-seek-forward`.
- `Routes.kt`: only `TabsRoute`, `StreamsRoute(type, metaId, videoId)`, `PlayerRoute(url, title, headers)`.
- `Media3PlayerEngine.kt`/`SimulatedPlayerEngine.kt`: thin M2 boundary; `PlaybackRequest.headers` is currently ignored by `Media3PlayerEngine`; Media3/exo config is minimal (feature Player milestone owns real config).
- `AppNavigationTest`, `HomeScreenTest`, `AddonsScreenTest`, `StreamsScreenTest`, `PlayerScreenTest` pin RN test tags, RN strings (`"Show S1E1 – Episode One"`), focus restoration flow and fixture IDs; rewrite with each feature.

### Data / network behavior copied from RN

- `StremioClient.kt`: timeouts 10/15/15/20/15 s, Accept header, two retries on exceptions/5xx with 1 s/2 s (capped 10 s) backoff, manifest URL must end `manifest.json`, manifest required fields, `StremioApiError` message shape (`Request failed: ...`), JavaScript `encodeURIComponent` clone, base URL regex, `DodoJson` leniency flags. Stremio protocol rules stay; the tunables/error shapes/retry policy are starting points for M5/feature architecture.
- `StremioRepository.kt`: RN staleTimes (catalog 10 min, meta 24 h, streams 15 min), page size 100 keyed by `skip`, `Semaphore(3)` metadata limit, meta fan-out returning first success in addon order, stream add-on annotation, specials-last season sort. Page size and cache/concurrency policy need a native decision; not compatibility contracts.
- `KeyedCache.kt`: mechanism is native; comment references RN staleTimes. Keep mechanism, re-decide TTLs.
- `StremioApiError.kt`: comment "matching the RN error shape"; UI error mapping can change.
- `Streams.kt`: `normalizeManifestUrl` (stremio:// → https, matches RN install hook; protocol UX, keep or re-derive), `getStreamStableId` (persisted `last_stream_id` — compatibility), `isStreamSelected`, `formatEpisodeLabel`/`formatPlayerTitle` (UI strings, redesign), `isStreamPlayable` (temporary direct-URL-only rule).
- `Stremio.kt` types mirror `src/types/stremio.d.ts` including `app_extras`, `landscapePoster`, `trailerStreams`; keep protocol fields, but naming/shape can be cleaned up as features need them.
- `AddonsRepository.kt` comment says profiles/per-profile arrive "in M5" (stale milestone reference; profiles are a feature milestone) and `AddonsDataStore.kt` uses temporary M2 `addons.json` schema, not the RN DataStore import yet.
- Fixtures under `native/core/data/src/desktopTest/resources/stremio/` were recorded from `packages/e2e-addon` (manifest, catalog pages, Meridian meta/streams). Good protocol fixtures; new UX tests should not inherit fixture-only assumptions (e.g. 100-item page size, specific titles as product expectations).

### Docs and agent rules

- `native/AGENTS.md`: root AGENTS applies wholesale (root has RN-only UI/data invariants); "Migration principle" is framed around porting RN concepts; UI rules bake in the current RN-derived tokens/M3 mapping and `src/i18n`; signing bullet states the Expo key without marking it migration-only. Fixed by the greenfield section added with this audit.
- `native/docs/migration-plan.md`: "Kept identity" listed RN tokens/presets/fonts/scaling as commitments; Material 3 mapping from RN tokens; M3 component table and M4 "port keeping names and behaviour" were port-flavored; release docs should decouple RN-owned assets/versioning/signing after cutover. Updated alongside this audit.
- `native/docs/rn-feature-inventory.md` is intentionally RN reference input; it is not a design/behavior contract.
- `native/docs/implementation-log.md` historical entries describe what landed; they are records, not rules.
- Root `AGENTS.md` is RN-centric; only its cross-cutting worktree/permission/evidence/commit rules apply to `native/` until RN removal.

## Disposition summary

- **M3 (design foundation + UI kit + gallery)**: extend/tune the rebuilt native foundation (presets, glass/selection/elevation, typography, dimension, focus), define adaptive window-size-class layout with no `isTv`, complete the high-level component set/chrome/animations, build the single dev gallery screen, refine native string resources; treat M2 screens as throwaway styling validation.
- **M4 (legacy migration, deferred)**: optional later import of RN SQLite/DataStore/downloads/settings; not part of the base and no test-parity gate unless explicitly reintroduced.
- **M5 (redesign blueprint + cleanup)**: audit RN and what was learned, decide architecture, native storage/meta caching/content-source and provider hooks, adaptive layout, data/client policies, test/flow strategy, and record keep/change/drop for every RN behavior.
- **Feature milestones**: own UX, special components, test tags, Maestro flows, copy, and any deferred legacy-id mapping (`avatarIcon`, `last_stream_id`, theme/language) if M4 is scheduled.
- **RN retirement (optional, deferred)**: decide later whether/when to remove the RN app, `--app rn` path, shared fixtures/flows and RN-only rules from native docs. Expo debug key, package.json version coupling and shared launcher artwork are already removed.

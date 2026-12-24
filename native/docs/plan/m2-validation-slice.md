# M2: validation slice (add addons → many catalogs and cards → play)

**Status:** complete. The [implementation log](../implementation-log.md) records the live verification and fixes.

Scope:

- TV layout only. No profiles. Addons are global in `addons.json` (`{ schemaVersion, addons: [{ manifestUrl, manifest, installedAt }] }`).

Steps:

1. **Adopt Material 3 Expressive in the design system.**
   - `:core:designsystem` depends on `libs.compose.material3` (already in the catalog); `DodoTheme` provides the Material 3 Expressive theme from the tokens (M1 keep list).
   - Add the component set as thin wrappers over stock Material 3 components, or custom foundation components where Material 3 has none or fails on TV, with string resources, token sizing, initial-focus orchestration and focus tests.
   - Port the kept prototype pieces as they are needed: navigation chrome (`TabBar`, `NavRail`) and the hero recipe.

   Verify: `dodoVerify`.

2. **Stremio client** (`:core:data` `stremio/`). Port `src/api/stremio/client.ts`:
   - Manifest fetch plus required-field validation.
   - Catalog, meta and stream URLs with extras encoding.
   - Ktor `HttpTimeout` per request type.
   - `HttpRequestRetry`: up to 2 retries on exceptions or 5xx, exponential backoff 1 s to 10 s.
   - `Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }`.
   - Types from `src/types/stremio.d.ts`, including `app_extras`, `landscapePoster`, `trailerStreams` and `behaviorHints`.
   - Errors from `src/api/errors.ts`.
   - Store5 stores for manifest, meta and streams, with staleTimes verbatim from `src/api/stremio/hooks.ts`.
   - A Paging 3 `PagingSource` per catalog, keyed by `skip` (page size 100).

   Verify: `MockEngine` tests against recorded `packages/e2e-addon` responses (manifest, `e2e-movies` pages, `the-meridian-archive` meta and streams).

3. **Addons screen:** URL field `addon-manifest-input`, install button `addon-install-button`, list entries `addon-card-<id>` with remove; failures show a toast. Verify: desktop, install the fixture and Cinemeta (`https://v3-cinemeta.strem.io/manifest.json`); both persist across restarts.
4. **Home rails, TV:**
   - `NavRail` with Home and Addons.
   - A `LazyColumn` with one item per catalog of every installed addon. Skip catalogs with required extras, per `src/utils/addons.ts`.
   - Item key `catalog:<addonId>:<type>:<catalogId>`, `contentType = "catalog-row"`.
   - Each row has a header and a `LazyRow` of `MediaCard`s: fixed `cardSizes.media`, Coil `AsyncImage`, `no-poster-portrait.png` placeholder, `media-card-<metaId>`.
   - `CatalogRowViewModel` fills in missing name or poster via the meta store behind a `Semaphore(3)`; cards never fetch.
   - The full focus model and the focus animations apply.

   Verify: desktop focus tests.

5. **Streams:**
   - `StreamsRoute(type, metaId)`.
   - For `series`, first list `meta.videos` (`S<season>E<episode> – title`).
   - Streams come from every addon whose manifest supports `stream` for the type and id prefix.
   - Rows without `url` are disabled until M6.
6. **Player.**
   - `PlayerEngine`: `prepare(PlaybackRequest)`, `play()`, `pause()`, `seekTo(ms)`, `state: StateFlow<PlayerState>`, `release()`.
   - `Media3PlayerEngine` uses `PlayerSurface(SURFACE_TYPE_SURFACE_VIEW)`.
   - Controls: play/pause, ±10 s on left/right, a progress bar, back. Tags `player-controls-overlay` and `player-controls-invisible-area`.
   - Keep the screen on and hide system bars while playing.

   Verify: desktop simulated playback; `Media3PlayerEngineTest` (Robolectric).

7. **E2E build switch.**
   - `createBuildConfig({ profile, addonManifestUrl, app = 'rn' })` in `scripts/e2e/android-build.mjs`, and `--app rn|native` in `build-release.mjs` and `run-android.mjs`.
   - `native` runs `./gradlew assembleDevRelease -Pdodo.e2e=true -Pdodo.e2eOrientation=<orientation>` in `native/` and selects the universal APK from `native/androidApp/build/outputs/apk/dev/release/`. Confirm the AGP file name after the first build and encode it in `selectReleaseArtifact`.
   - Extend `scripts/e2e/test/android-build.test.mjs`.

   Verify: `pnpm test:e2e:tools`, then `pnpm e2e:android:build -- --profile tv --app native`.

**Steering review M2 (go/no-go).** Present an agent-device session on the Chromecast HD (`tv_remote`, `record`, `screenshot`) showing:

- The fixture (`http://<host-ip>:8765/manifest.json`) and Cinemeta installed, with 9+ rails and hundreds of posters.
- D-pad Down held through all rails, then Right across a 100-card rail. Exactly one focused card is always visible, posters fill in, and the layout never shifts.
- Up/Down restores each rail's column. Left reaches the nav rail; Right returns to the same card.
- "The Meridian Archive" → "1080p MP4 (Direct)" plays with an advancing position. Back restores focus on the stream, then on the card.

Decisions:

- **Go:** RN feature freeze, continue to M3.
- **No-go:** stop. No-go applies if focus loss, jumps or visible jank remain after fixing root causes, found with Layout Inspector recomposition counts, Compose compiler reports and Coil request sizes. Key throttling, debouncing and prefetch tuning are not allowed as fixes.
- **Android Compose Hot Reload:** evaluate `:androidApp:hotRun` on the TV emulator (it is experimental and drives adb outside agent-device). Adopt it for the dev loop, or keep Gradle installs.

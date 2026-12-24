# RN feature and test inventory (redesign audit input)

Starting index for the M5 RN audit and each feature milestone's audit step. It records what exists in the RN app (`src/`) and what the pre-redesign parity plan noted about behavior, tests and flows. It is **not** a binding design or implementation plan: RN is the reference product, not the target. The redesign may keep, change or drop any behavior; record decisions in the feature plan. Findings, weaknesses and the settings verdicts are in [redesign/rn-audit.md](redesign/rn-audit.md).

## Routes and shared surfaces

- Boot/shell: `src/app/_layout.tsx`, `src/app/index.tsx`, `src/app/(app)/_layout.tsx`, `src/app/(app)/(tabs)/_layout.tsx`, `src/components/layout/{ResponsiveLayout,TVSidebar}.tsx`, `useBreakpoint.ts`, `useTVBackButton.ts`.
- Primary tabs: `(tabs)/index.tsx` (Home), `(tabs)/search.tsx`, `(tabs)/library.tsx`.
- Feature routes: `(app)/details/[id].tsx`, `(app)/streams.tsx`, `(app)/play.tsx`, `(app)/catalog.tsx`.
- Settings: `(app)/(tabs)/settings/{index,subtitles,ui,home,playback,profiles,about,addons,data,integrations}.tsx`; `src/components/settings/*`.
- Setup: `src/app/setup/{welcome,index,integrations,playback,addons,ui,profile,home,complete}.tsx`; `src/components/setup/*`; `src/store/setup-wizard.store.ts`.
- Components by domain: `src/components/{basic,layout,media,profile,settings,setup,video}`.
- Stores: `src/store/{profile,addon,playback,integrations,home,ui,app-settings,local-server,setup-wizard,toast,sidebar-focus}.store.ts`.
- Hooks: `src/hooks/*` (DB reads/writes, media navigation, autoplay, player controls/seek/diagnostics, sync badges/log, GitHub release, What's New, subtitle cues/style, watch status).
- Tests: 70 TS test files (~893 cases; 661 logic/data behavior specs), 124 RNTL cases, 12 Maestro flows with snapshots in `.maestro/snapshots/{phone,tablet,tv}`. The per-case parity tracking (`test-parity.json`) no longer exists.

## App shell and navigation

- Boot order from `src/app/_layout.tsx`: database → SQLite data migration → UI store → profiles → add-ons.
- Profile gate in `src/app/(app)/_layout.tsx`; responsive layout in `ResponsiveLayout.tsx` (Back on tab content focuses the nav rail; Back on rail exits; TV sidebar minimal); `ToastHost`/`toast.store.ts`.
- Theme preset, scaling and language from `ui.store.ts`/`app-settings.store.ts`; in-app language override needs the Compose resources `LocalAppLocale` pattern.
- `sidebar-focus.store.ts` and `TVFocusGuideView`/`hasTVPreferredFocus` workarounds are replaced by the native focus model.
- E2E behaviors: deterministic hero, no auto-scroll, hidden status bar, locked orientation from `PlatformEnvironment`.
- Flow: `tv-navigation.yaml` (also exercises player).

## Profiles, onboarding and profile switcher

- `profile.store.ts` + `src/store/__tests__/profile.store.test.ts`; `components/profile/{ProfileSelector,ProfileCard,ProfileEditor,ProfileAvatar,PINPrompt}.tsx`; `ProfileSwitcherCard.tsx`.
- Setup wizard steps + `setup-wizard.store.ts`; profile gate; first-run onboarding; in-place upgrade checks.
- 35 persisted Ionicons `avatarIcon` names need an Ionicons-name → Lucide mapping (outlined avatars).
- Flows: `onboarding.yaml`, `select-profile.yaml`.

## Add-ons management

- `settings/addons.tsx`, `AddonsSettingsContent.tsx`, `src/store/addon.store.ts` (`configsByProfile`, `addonOrderByProfile`, Home/Search catalog toggles, reorder, configure link), `src/utils/addons.ts`.
- Pre-redesign parity notes: per-profile config/order/toggles, configure link, two-pane layout; install/remove/duplicate validation; add-ons are needed by catalogs, streams and metadata resolution.

## Home

- `(tabs)/index.tsx`: hero, catalog rails and Continue Watching/My List rails; `home.store.ts` (hero settings/catalog config); `useContinueWatching`, `useMediaCompletedState`, `useHomePriorityLoading`, `useHomeScroll` (priority loading/scroll workarounds to drop natively).
- Hero rotation interval from `src/constants/ui.ts`; E2E deterministic hero; flow `home.yaml`.
- M2/M3 Home starting points and focus/rail model: [migration-plan.md](migration-plan.md#design-language).

## Search and catalog browsing

- `(tabs)/search.tsx`, `(app)/catalog.tsx`; search asks every searchable catalog and groups results by catalog (the intended `Semaphore(3)` limit has no effect, see the audit); catalog grid uses paging.
- `src/api/stremio/__tests__/hooks.test.ts`; flow `search.yaml`; catalog grid reached from Home rails.

## Media details

- `(app)/details/[id].tsx`; `components/media/{MediaInfo,EpisodeList,EpisodeItem,MediaButtons,CastTab,...}.tsx`; `useMediaDetailsActions.ts` + test.
- Seasons/episodes, cast, trailers via `Linking`, long-press menu, mark watched, My List.
- Flows: `details.yaml`, `edge-cases.yaml`.

## Stream selection

- `(app)/streams.tsx`; `StreamList.tsx`; stream/stream-info utils; `useMediaNavigation`, `useAutoPlay`, `useAutoPlay.race` + tests.
- External/YouTube via `Linking` and `setLastStreamTarget`; autoplay; rows without a direct URL disabled in the M2 slice until the Player/handoff work.
- Flow: `streams.yaml`.

## Player

- `components/video/{VideoPlayerSession,PlayerControls,TVSeekBar,PlayerStatisticsOverlay,SubtitlePickerModal,ChapterLabel,SkipChapterButton,CustomSubtitles,VLCPlayer,RNVideoPlayer}.tsx`, `UpNextPopup`.
- Hooks: `usePlayerSeek`, `useControlsVisibility`, `usePlayerMenuController`, `usePlaybackDiagnostics`, `useSubtitleCues`, `useSubtitleStyle` + tests.
- Behavior: resume, throttled progress persistence, last stream target, audio/subtitle auto-selection, fit mode, skip targets (chapters + IntroDB), error classification; Media3 config parity with `DodoraApp/react-native-video#77549e6` (buffers 30 s/120 s, tunneling, passthrough, software decoding, match frame rate, workarounds); one-shot ExoPlayer→VLC fallback (`VideoPlayerSession.tsx:712-760`); VLC attach/detach on lifecycle; freetype/caching options.
- `VLCPlayer.test.tsx` remount case is excluded as "workaround removed".
- Flows: `player.yaml`, `tv-navigation.yaml` (contains `# TODO fix initial down focus item` key workarounds to remove).

## Library

- `(tabs)/library.tsx`; History and My List segments (a Downloads segment exists only on `origin/feat/offline-downloads`); `HistoryCard.tsx`, `ContinueWatchingItem.tsx`, `useContinueWatching`, `useContinueWatchingActions`, `useMediaCompletedState`, `useWatchHistoryDb`, `useMyListDb`, `useMediaWatchStatus` + tests; `watchHistory`/`myList` queries.
- Long-press remove; flow `library.yaml`.

## Settings

- Routes listed above; `components/settings/{SettingsShell,SettingsMenu,SettingsLink,SettingsSwitch,OrderableListSection,PlaybackSettingsContent,SubtitlesSettingsContent,SubtitleStyleSettings,LanguagePreferenceModal,SyncLogCard}.tsx`.
- Stores: `ui.store.ts`, `app-settings.store.ts`, `home.store.ts`, `playback.store.ts`.
- Flow: `settings.yaml`.

## Trakt

- `src/api/trakt/*` (client, rate-limiter, id-resolver + tests), trakt sync-service + tests.
- `use-pin-auth`, `use-integration-sync` + test, `sync-guard`, `useSyncProviderBadges` + test, `integrations.store.ts`, integrations settings, sync log.
- `scripts/sync-e2e`: 81 real-API cases, runs only with `DODO_SYNC_E2E=1`, keeps `.e2e-tokens.json` format and fixed media; port to `:core:data:syncE2eTest`.

## Simkl

- `src/api/simkl/*` (client, id-resolver, sync-service incl. e2e + tests); shares `sync-guard` behavior with Trakt; integrations settings and sync log.

## Downloads

Nothing of this is in `src/`. It exists only on the unmerged branch `origin/feat/offline-downloads`, where it is enabled on phone and tablet but not on TV.

- `pending-watch-sync` / `PendingWatchSync`: sends offline watches to Trakt or Simkl once the device is online again.
- `download-manager.ts` core, `DownloadItem`, `WatchedDownloadsPrompt`, downloads DB queries/schema, Android background download module.
- Files stay in `filesDir/downloads/<file_name>`; `MAX_CONCURRENT_DOWNLOADS`; season downloads (`needs_stream`); download-after-watching; restart recovery; downloads settings; `library.yaml` downloads segment.
- Android `DownloadScheduler` plan: one `CoroutineWorker` per download with `setForeground` (progress notification, type `dataSync`).

## Remote control

- `src/api/local-server/{router,handlers}.ts` + tests; `packages/remote-ui` (`/api/v1` contract); `local-server.store.ts` + test.
- Native plan from before the redesign: Ktor CIO host on `0.0.0.0:7676`; QR code (qrose); PIN lifecycle; embedded remote UI asset (Gradle task `buildRemoteUi` copies `packages/remote-ui/dist/index.html` into generated assets).

## What's New, About and release check

- `components/layout/WhatsNewModal.tsx`, `GithubReleaseModal.tsx`; `useWhatsNew.ts` + test; `useGithubReleaseNotification.ts`, `useGithubReleaseStatus.ts`, `useAppInfo.ts`; `utils/github-release-asset.ts`.
- `src/constants/whats-new/*.md` + `scripts/generate-whats-new-registry.mjs` / `verify-whats-new-registry.mjs`; `settings/about.tsx`; data settings page.
- What's New cursor `lastSeenWhatsNewId`; production-only update check with asset matching (`production_tv` on TV, else `production`).
- Generated resources plan: read `src/constants/whats-new/*.md` skipping `_`-prefixed files; filename regex `^(\d{4})-(v[\d.]+)-(.+)$`; first duplicate ID wins; title is first H1, body is markdown without it; image priority `.webp` > `.png` > `.jpg`; write `files/whats-new/index.json` + images.
- Flows: `settings.yaml`, `full-journey.yaml`.

## Legacy and compatibility anchors

- `src/db/drizzle/migrations.ts` is the authoritative legacy migration SQL and journal `when` values; ignore `src/db/drizzle/meta/_journal.json` (idx 3 missing).
- `src/store/*.store.ts` `persist({ name, version, migrate, partialize })` defines the RKStorage keys/versions/migrations reproduced in M4.
- Legacy data reference (only relevant if M4 legacy migration is scheduled later): profiles, add-ons/per-profile config, My List, watch history/continue watching, settings (theme/scaling/language/playback/Home/integrations/local server).
- Maestro flows: 12 flows (`details`, `edge-cases`, `full-journey`, `home`, `library`, `onboarding`, `player`, `search`, `select-profile`, `settings`, `streams`, `tv-navigation`) with snapshots per profile. The redesign updates selectors/navigation with each feature; the fixture addon contract and dev app ID stay.

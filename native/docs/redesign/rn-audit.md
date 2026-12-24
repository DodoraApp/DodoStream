# RN audit for the redesign (M5)

What the React Native app does today, where it falls short, and which settings deserve to survive. Input for the blueprint, not a specification: RN is reference only. The file index is in [rn-feature-inventory.md](../rn-feature-inventory.md), the principles in [product-direction.md](../product-direction.md).

Method: source reading of `src/`, plus read-only reading of selected remote and local branches. Nothing was run for this audit, so runtime effects are derived from code unless stated otherwise. Line numbers refer to the state of `feat/native-migration` at `638efcb`.

## Main findings

1. **Resuming waits for the slowest add-on.** The remembered stream is known locally, but autoplay returns early while any stream add-on is still loading (`src/hooks/useAutoPlay.ts:131-142`, `src/api/stremio/hooks.ts:566`).
2. **One history row does four jobs**: viewing record, resume position, remembered stream and Continue Watching state (`src/db/schema.ts:39-66`). Most history defects follow from this.
3. **The next episode does not follow the chosen release.** RN reads `behaviorHints.group`; the protocol field is `bingeGroup` (`useAutoPlay.ts:169`, `useMediaNavigation.ts:188`, `src/utils/stream.ts:31`).
4. **Useful protocol data is ignored**: `proxyHeaders`, `cacheMaxAge` and `defaultVideoId` have no reader in `src/`; the player never passes `videoHash`, `videoSize` or `filename` to subtitle add-ons.
5. **The user configures what the app could decide**: five decoder and output switches, four switches per add-on, three sync modes and nine setup screens.
6. **Loading is all or nothing in key places**: Home hides behind a spinner, search waits for every catalog, the subtitle list waits for every add-on.

## App shell

**Today.** Fonts, database, data migration, UI store, profiles and add-ons load in sequence before the first screen (`src/app/_layout.tsx:84-118`). Then a profile gate leads to setup, profile selection or the tabs (`src/app/(app)/_layout.tsx:31-39`).

**Weaknesses**

- An animation covers the whole sequential start; no stored content is shown meanwhile (`src/app/_layout.tsx:112-118`).
- An initialisation error is only logged; all stores are then marked ready (`src/app/_layout.tsx:98-103`).
- Update and What's New dialogs are mounted at the root and can interrupt the start (`(app)/_layout.tsx:44-45`).
- Focus depends on global node handles and a sidebar focus store, for example in `search.tsx:177,213`.

**Evidence.** Layout test folder; flows `tv-navigation.yaml`, `full-journey.yaml`.

## Profiles and setup

**Today.** Setup runs language, welcome, UI, profile, integrations, add-ons, Home, playback, complete (`src/store/setup-wizard.store.ts:3-12`). A single profile without PIN starts directly (`src/store/profile.store.ts:245-251`).

**Weaknesses**

- Nine screens before the first title; only the profile is mandatory. Skipping add-ons raises an alert (`src/app/setup/addons.tsx:29`).
- The PIN is stored as plain text and has no attempt limit (`profile.store.ts:21,74,148`).
- Deleting a profile leaves its playback, Home, add-on and integration entries behind (`profile.store.ts:111-136`).

**Evidence.** Store tests; flows `onboarding.yaml`, `select-profile.yaml`.

## Add-ons

**Today.** Add-ons are global, their configuration is per profile (`src/store/addon.store.ts:16-19`). Each has four switches: active, catalogs on Home, catalogs in search, subtitles.

**Weaknesses**

- Only URLs that end in `manifest.json` are accepted (`src/api/stremio/client.ts:39`, `AddonsSettingsContent.tsx:79`), so `stremio://` links and URLs with a query fail.
- The same manifest ID cannot be installed twice, not even with a different configuration (`addon.store.ts:99`).
- The user's order applies to Home (`(tabs)/index.tsx:123-130`) but not to streams, search or metadata, which use insertion order (`stremio/hooks.ts:300,400,486`).
- A failing add-on is not visible as such: search drops empty and failed catalogs alike (`stremio/hooks.ts:346`).
- The request timeout ends when headers arrive, so a stalled body has no limit; callers cannot cancel a request (`stremio/client.ts:18-30`).

**Evidence.** Stremio hook tests, add-on fixture protocol test; flow `settings.yaml`.

## Home

**Today.** Hero, Continue Watching, My List, then every catalog of every enabled add-on in add-on order (`(tabs)/index.tsx:197-284`).

**Weaknesses**

- With add-ons installed, the whole page is a spinner until the priority catalogs are ready, although Continue Watching and My List are local (`(tabs)/index.tsx:391-394`).
- Rows cannot be moved, hidden or renamed individually; only whole add-ons, Continue Watching, My List and the hero can be switched.
- Row titles are the raw catalog names (`(tabs)/index.tsx:214`); duplicate titles across rows are not handled.
- Hero "Play" passes the series ID as the episode ID (`src/components/media/HeroSection.tsx:158-166`).
- The hero rotates on a timer without regard to focus (`HeroSection.tsx:134-136`).

**Evidence.** Media and hook tests; flow `home.yaml`.

## Search and catalog

**Today.** A search runs on submit, one request per searchable catalog, and is cached for 15 minutes (`stremio/hooks.ts:296-333`). The catalog grid pages by 100 (`stremio/hooks.ts:205-238`).

**Weaknesses**

- The limit of three parallel requests does not work: `return fetchCatalog(...)` without `await` releases the slot before the answer arrives (`stremio/hooks.ts:318-324`). The metadata query awaits and is correct (`:412-441`).
- Results appear only when all catalogs have answered (`stremio/hooks.ts:350`, `search.tsx:147-154`).
- Results are grouped by catalog, so one title can appear several times.
- Before the first search the page is empty; there are no recent searches or local suggestions (`search.tsx:284-300`).
- Genre filters offered by add-ons are not available in the grid.

**Evidence.** Stremio hook tests; flow `search.yaml`.

## Media details

**Today.** All matching add-ons are asked for metadata, three at a time; the result is cached for 24 hours and written to SQLite (`stremio/hooks.ts:395-449`).

**Weaknesses**

- The first successful answer in add-on insertion order wins; nothing is merged (`stremio/hooks.ts:452-456`).
- "Mark as watched" on a series marks every video, including specials and unreleased episodes, and stores a duration of one second (`src/hooks/useMediaDetailsActions.ts:100-102,144-157`).
- There is no "mark as unwatched"; the only way back is "remove from history", which deletes the record (`useMediaDetailsActions.ts:113-134`).
- "In My List" checks loaded pages of 30 entries only (`src/hooks/useMyListDb.ts:33,44-51`), so older entries can appear as not added.

**Evidence.** Details action tests; flows `details.yaml`, `edge-cases.yaml`.

## Stream selection

**Today.** All stream add-ons are asked in parallel; their entries are appended per add-on (`stremio/hooks.ts:521-554`). The last stream per episode is remembered.

**Weaknesses**

- Finding 1: resuming and autoplay wait for all add-ons.
- Because order follows the add-on index, a late answer from an earlier add-on inserts entries above the focused one (`stremio/hooks.ts:538-554`).
- The stable ID contains the full URL when there is no `infoHash` (`src/utils/stream.ts:23-37`). Links that change per request are therefore not recognised again.
- If no stream matches the binge group, autoplay reports "no playable stream" although others exist (`useAutoPlay.ts:167-181`).
- External links create a history row as soon as they open (`useMediaNavigation.ts:140-151`).
- One error text is hardcoded in English (`useMediaNavigation.ts:156`).

**Evidence.** Autoplay race and stream tests; flow `streams.yaml`.

## Player

**Today.** `VideoPlayerSession.tsx` owns state, resume, tracks, skip targets, engine fallback and up next in 1,037 lines; `PlayerControls.tsx` has another 1,170. Progress is saved every five seconds (`VideoPlayerSession.tsx:442`).

**Weaknesses**

- The source is only a URL, so streams that need `proxyHeaders` can fail (`RNVideoPlayer.tsx:264`).
- Leaving the player does not force a final save, so up to about five seconds of progress are lost, and the sync that starts at that moment sends the older state (`play.tsx:71-78`).
- The next episode leaves the player and goes through the streams page (`VideoPlayerSession.tsx:474`).
- Up next appears at a fixed ratio, 95 % for series and 90 % for movies, not at the credits (`src/constants/playback.ts:13-14`), and shows the series image instead of the episode (`UpNextPopup.tsx:83,113`).
- Only intro and credits can be skipped, and only after switching it on (`VideoPlayerSession.tsx:386-416`). Touch shows no chapters (`PlayerControls.tsx:295`).
- Subtitle choice is stored per profile, not per series (`VideoPlayerSession.tsx:313,884`); a manual audio choice, subtitle delay and picture fit are not remembered (`:840-849,199,210`).
- Subtitles appear only after all add-ons answered (`:108`).
- Seeking differs: 15 seconds by button, 10 by D-pad (`constants/playback.ts:30,46`).
- Live streams are not recognised. Whatever length the engine reports is shown and saved as progress, so channels reach Continue Watching with a meaningless bar (`VideoPlayerSession.tsx:553-562`; confirmed by the maintainer in daily use).
- After a playback error no other stream is tried; the list opens with autoplay off (`play.tsx:61,88-99`).
- Above a certain bitrate the buffer cap is smaller than the ten seconds required after a stall (`RNVideoPlayer.tsx:266-273`); derived from code, not measured.
- With large files the controls appear late after pressing pause (maintainer, daily use). Hidden controls are removed and built anew on the next press (`PlayerControls.tsx:929`), and every progress event updates the whole player screen (`VideoPlayerSession.tsx:549`). The cause was not measured.
- The engine fallback also runs for unknown errors, not only for decoder errors as its comment says (`VideoPlayerSession.tsx:705-707`, `src/utils/player-errors.ts:99-105`). HTTP status errors reported as `error_code_io_…` match the network list first and get the network message (`player-errors.ts:54-69`).

**Evidence.** Nine test files under `components/video`; flow `player.yaml` has screenshots but no visibility assertions.

## Continue Watching, history and My List

**Today.** `watch_history` holds one row per profile, title and episode; a repeat viewing overwrites the previous one (`schema.ts:62`, `src/db/queries/watchHistory.ts:217-239`).

**Weaknesses**

- Imports store titles without episodes, and cards fetch metadata only if the name is missing (`ContinueWatchingItem.tsx:27`, `HistoryCard.tsx:30`). Covers and episode labels therefore stay empty until Details was opened.
- Hiding a title sets every episode to `dismissed` and so loses its watched state in Details (`watchHistory.ts:285-296,683`). `undismissFromContinueWatching` has no caller (`:298`). Playing the title again brings back only that episode.
- Hidden titles still appear in History, and so do rows without progress (`watchHistory.ts:489-541`).
- "Up next" exists twice with different rules: SQL ranks by `updatedAt` (`watchHistory.ts:776-779`), the Details hook by `lastWatchedAt` (`src/hooks/useContinueWatching.ts:169-173`). Imports and remembered streams change `updatedAt`.
- A finished series returns to the list only through a cached next episode; there is no refresh for newly released ones.
- History is a poster grid without dates, search or filters; My List has neither filters nor sorting (`library.tsx:102-300`).
- Watching a title cancels its pending My List removal at Trakt or Simkl (`watchHistory.ts:241-244`).

**Evidence.** Six database test files, hook tests; flow `library.yaml`.

## Trakt and Simkl

**Today.** One of the two can be connected per profile (`src/store/integrations.store.ts:57,95`). Sync runs on mount and on return to the foreground, at most every 20 minutes (`src/constants/ui.ts:83`, `use-integration-sync.ts:143-167`), and each time the user leaves the player, without that limit (`src/app/(app)/play.tsx:71-78`). There is no scrobbling.

**Weaknesses**

- Three sync modes and an optional "clear local first", which wipes history and My List (`sync-guard.ts:67`), are decisions a user can hardly judge.
- `sync` has no `catch`: if the activity check throws, the status stays on "syncing" (`use-integration-sync.ts:80-95,137-140`).
- A failed sync does not update the last sync time, so every return to the foreground tries again and shows another message (`:128-147`).
- If the token refresh fails, sync continues with the old token (`src/api/trakt/hooks.ts:115-118`).
- Trakt imports store invented progress of 100 of 100 seconds (`src/api/trakt/sync-service.ts:145-146,209-210`).
- Entries missing remotely are deleted locally if they came from that service (`trakt/sync-service.ts:331-368`).
- Tokens are stored in unencrypted AsyncStorage. Debug output includes connections with tokens (`integrations.store.ts:54,92`), but only in development builds (`src/utils/debug.ts:6-7`).

**Evidence.** Four test files per service; opt-in `scripts/sync-e2e`.

## Settings, What's New and remote control

- Nine settings pages in two groups (`src/constants/settings.ts:5-75`), named after technology rather than tasks.
- What's New shows all old entries on first launch (`src/hooks/useWhatsNew.ts:58`).
- The remote server listens on all interfaces at port 7676, only while its page is open. The six-digit PIN is reused, comes from `Math.random`, has no attempt limit and is part of the QR link (`src/store/local-server.store.ts:19,63`, `src/api/local-server/router.ts:38`).
- Remote answers contain full manifest URLs, which can include personal keys, over plain HTTP (`src/api/local-server/handlers.ts:54`).
- The remote manages profiles and add-ons only; typing and searching are not possible.

**Evidence.** Local server, store and release tests; flow `settings.yaml` has screenshots but no visibility assertions.

## Unmerged branches

| Branch                               | Content                                                                                  | Use for the redesign                                                                                                            |
| ------------------------------------ | ---------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| `origin/feat/stream-filters`         | Resolution and maximum size, read from free text and `videoSize`                         | Keep the parsing rules. Streams without a stated value vanish while a filter is active; the redesign must say so.               |
| `feature/more-like-this`             | Trakt related titles first, then the add-on category `similar`                           | Keep as a row, loaded when reached.                                                                                             |
| `origin/feat/offline-downloads`      | Queue of three, season download, recovery, clean-up after watching, watches synced later | Strong base. Matching compares language, resolution and size and prefers the binge group. **Enabled on phone and tablet only.** |
| `origin/feat/context-menu-popup`     | Short menus as a popup                                                                   | Covered by the M3 menus.                                                                                                        |
| `origin/fix/various-bugs-and-issues` | Embedded chapters                                                                        | Base for chapter segments.                                                                                                      |

## Settings inventory

Verdicts: **automatic** (the app decides), **keep**, **advanced** (kept under "Advanced"), **in place** (moves to where it is used), **drop**. These are proposals for the checkpoint and the blueprint.

| Setting (RN default)                        | Verdict   | Reason                                                        |
| ------------------------------------------- | --------- | ------------------------------------------------------------- |
| Player engine (ExoPlayer)                   | advanced  | Escape hatch for unusual devices.                             |
| Automatic fallback (on)                     | automatic | Always sensible, limited to decoder errors.                   |
| Match frame rate (off)                      | keep      | A visible mode switch is a matter of taste and TV.            |
| Tunneling (off)                             | advanced  | Depends on the device; wrong use breaks playback.             |
| Audio passthrough (off)                     | advanced  | Detect support first, override by hand.                       |
| Decoder workarounds (on)                    | automatic | No user can judge this.                                       |
| Software decoding (off)                     | automatic | A step of the fallback, not a choice.                         |
| Playback statistics (off)                   | in place  | Belongs in the player menu.                                   |
| Start first stream automatically (off)      | keep      | Decided: remains a switch.                                    |
| Skip intro (off)                            | automatic | The button always appears when data exists.                   |
| Skip data from IntroDB (on)                 | advanced  | External request, so it stays controllable.                   |
| Preferred audio languages                   | keep      | Default from the device language, then remembered per series. |
| Preferred subtitle languages                | keep      | As above.                                                     |
| Subtitle preset                             | keep      | Real matter of taste, with preview.                           |
| Subtitle size                               | keep      | Readability.                                                  |
| Subtitle font, colours, opacities, position | advanced  | Presets cover the usual cases.                                |
| Theme                                       | keep      | Part of the profile.                                          |
| Language (device)                           | keep      | Default follows the device.                                   |
| UI scaling                                  | drop      | The native design follows the device size and font scale.     |
| Continue Watching and My List on Home (on)  | in place  | Row menu on Home.                                             |
| Hero on Home (on)                           | in place  | Same menu.                                                    |
| Hero item count (5)                         | drop      | Fixed good value.                                             |
| Hero sources                                | automatic | Taken from the first Home catalogs.                           |
| Add-on active                               | keep      | Needed to switch one off quickly.                             |
| Add-on catalogs on Home                     | in place  | Replaced by hiding single rows.                               |
| Add-on catalogs in search                   | automatic | Follows from the manifest.                                    |
| Add-on subtitles                            | automatic | Follows from the manifest.                                    |
| Add-on order                                | keep      | Applies everywhere: Home, streams, metadata.                  |
| Sync mode (pull, push, full)                | automatic | Two-way; the first connection explains what happens.          |
| Clear local data before the first sync      | drop      | Destructive and hard to judge.                                |
| Clear history, clear My List                | in place  | Moves to the library, with confirmation.                      |
| Clear poster, metadata and ID caches        | advanced  | One action instead of three.                                  |
| Reset Trakt or Simkl data                   | in place  | Part of disconnecting.                                        |
| Check for updates at start (on)             | automatic | A quiet hint; manual check stays in About.                    |
| What's New at start (on)                    | automatic | A quiet hint instead of a dialog.                             |
| Remote control PIN                          | automatic | New secret per pairing.                                       |
| Downloads: continue in background (branch)  | automatic | Expected behaviour.                                           |
| Downloads: after watching (branch)          | keep      | Ask, delete or keep.                                          |

## Checkpoint with the maintainer

- The verdicts above are accepted. Downloads stay on phone and tablet, sync has no modes, the engine choice moves to "Advanced".
- Most annoying in daily use: My List and History, covers and episode labels that load late, no automatic attempt with the next stream, large files, live TV.
- The way data is loaded, stored, cached and synced is to be designed anew, see [data-architecture.md](data-architecture.md).

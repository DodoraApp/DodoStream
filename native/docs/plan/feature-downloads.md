# Feature: Downloads

**Status:** built, seen live on the phone emulator. Open: real devices and a tablet. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Content sources, Stream selection, Media details, Player, Library, Settings.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Maintainer direction

- Downloads are part of the current scope. Pick a stream, done: no quality ranking of our own. A season follows the `bingeGroup` of the first choice, and episodes without a match ask.

## Audit inputs

- RN, only on the unmerged branch `origin/feat/offline-downloads`: `download-manager.ts` core, `DownloadItem`, `WatchedDownloadsPrompt`, downloads DB queries/schema, Android background download module, `MAX_CONCURRENT_DOWNLOADS`, season downloads (`needs_stream`), download-after-watching, restart recovery, downloads settings, `library.yaml` downloads segment. See [RN inventory](../rn-feature-inventory.md#downloads).

## Implementation plan

**Goal:** Pick a stream, done; offline the app shows by itself what works.

Binding spec: blueprint [downloads](../redesign/blueprint.md#downloads); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Titles and episodes, seasons by `bingeGroup`, one question for the rest
- Queue with resume, Wi-Fi only, storage check
- Continuing after app or device restart, notification
- Offline playback with position and History, reported later
- Clearing up after watching

**Not in this feature**

- TV, ranking or automatic quality choice, live streams

**Slices**, each one commit with its own proof

1. Single download and offline playback
2. Queue, resume, restart
3. Library tab and offline start
4. Seasons
5. Storage and clearing up

**Proof:** Connection lost, app ended and storage full in the middle of a download, live on the phone.

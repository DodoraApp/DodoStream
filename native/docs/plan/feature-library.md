# Feature: Library — History, My List and Continue Watching

**Status:** active. My List and History are built and wait for a check on devices. Downloads are their own feature. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Data foundation, Profiles, Media details, Player.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- `src/app/(app)/(tabs)/library.tsx`, `HistoryCard.tsx`, `ContinueWatchingItem.tsx`, `useContinueWatching`, `useContinueWatchingActions`, `useMediaCompletedState`, `useWatchHistoryDb`, `useMyListDb`, `useMediaWatchStatus` and their tests, `watchHistory`/`myList` queries, flow `library.yaml`. See [RN inventory](../rn-feature-inventory.md#library).
- Legacy `watch_history.last_stream_id`/`getStreamStableId` is only relevant if M4 legacy migration is scheduled later; the native library schema is designed greenfield.

## Maintainer direction

- History needs an intuitive dedicated UI with search and filtering.
- History and Continue Watching are too coupled today; separate them.
- My List and History are too simple; make them richer to browse and manage.
- Use overflow "…" menus so list items and screens expose management actions easily.
- Storage architecture is rethought greenfield in M5; the library reads the new native store. Legacy import is deferred (M4) and not an initial requirement.

## Implementation plan

**Goal:** My List that shows what is new, and a History one can find things in.

Binding spec: blueprint [library](../redesign/blueprint.md#library), [complete cards](../redesign/blueprint.md#complete-cards), [continue watching](../redesign/blueprint.md#continue-watching); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- My List with sorting, filters, search, states and clearing up
- History as a timeline with search, filters and removal by entry or period
- Continue Watching as a computed row with hide and undo
- Place for Downloads on compact and medium windows

**Not in this feature**

- Custom lists, statistics, yearly review

**Slices**, each one commit with its own proof

1. My List
2. Sorting, filters, search
3. Timeline and series groups
4. Removal and undo
5. Continue Watching

**Proof:** Import of 100 titles without opening Details: all labels at once, all visible covers without interaction. 20,000 entries scroll smoothly on TV.

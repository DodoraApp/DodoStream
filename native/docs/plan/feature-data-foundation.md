# Feature: Data foundation

**Status:** active; [data format](../redesign/data-format.md) approved on 2026-12-22. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** App shell.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Maintainer direction

- Loading, storing, caching, writing history and syncing are designed anew. RN's data layer is no starting point.

## Audit inputs

- [Why start over](../redesign/data-architecture.md#why-start-over) lists the RN failures this milestone rules out. Existing native code and what happens to it: [blueprint](../redesign/blueprint.md#what-happens-to-the-validation-code).

## Implementation plan

**Goal:** Everything later features read and write has one reliable place, before any screen depends on it. No visible feature of its own.

Binding spec: blueprint [data loading and sync](../redesign/blueprint.md#data-loading-and-sync), [complete cards](../redesign/blueprint.md#complete-cards); data rules in [data-architecture.md](../redesign/data-architecture.md); tables, queries and refined slices in [data-format.md](../redesign/data-format.md), which wins where it differs; anime in [anime.md](../redesign/anime.md).

**Scope**

- `user.db` and `cache.db` with SQLDelight, migrations, small settings file
- Request layer: importance, limits, shared and cancellable requests, resting add-ons
- Response cache with fresh, stale and usable-on-error times
- Titles, aliases, episodes; filling of missing fields; artwork caches
- Journal, positions and the rules for watched, next episode and Continue Watching
- Playback recorder against a simulated player

**Not in this feature**

- Screens, connection to Trakt and Simkl, downloads; the outbox table exists, sending does not

**Slices**, each one commit with its own proof

1. Both databases, profile scope, migration check
2. Scripted add-ons with the line-ups `normal` and `rough` from the [test setup](../test-setup.md#several-add-ons-at-once), then the request layer against them
3. Response cache on a virtual clock
4. Title records, aliases, merging, filling
5. Journal rules as tables of cases
6. Playback recorder including app death at every step
7. Volume test with 20,000 entries
8. Check against real, productive add-ons from the maintainer

**Proof:** All rows of the [test table](../redesign/data-architecture.md#tests) except services and live playback; volume target measured on the Chromecast HD.

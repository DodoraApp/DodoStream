# Feature: Media details

**Status:** built (slices 1–4); not yet checked on a device. "More like this" and the "Now" and "Next" of channels are open, see [Deferred](#deferred); "More like this" comes after 1.0 (maintainer, 2026-12-24). **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Add-ons, Profiles, Search/catalog entry points.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/app/(app)/details/[id].tsx`, `src/components/media/{MediaInfo,EpisodeList,EpisodeItem,MediaButtons,CastTab,...}.tsx`, `useMediaDetailsActions.ts` and its test, flows `details.yaml`, `edge-cases.yaml`. See [RN inventory](../rn-feature-inventory.md#media-details).
- Library semantics (My List, watched/completed state) and Stream selection/Player handoff come from the M5 blueprint.

## Maintainer direction

- Keep the general contents of the current details screen (info, actions, episodes/seasons, cast, trailers) and refine them.
- Use overflow "…" menus for secondary/management actions.
- Meta caching/aggregation and first-class meta providers (TMDB/TVDB) are architecture hooks for M5; the rethink decides how details consume aggregated metadata.

## Implementation plan

**Goal:** One main action that is always right.

Binding spec: blueprint [details](../redesign/blueprint.md#details); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Header, main action, seasons, episodes, cast, trailers
- Mark as watched and unwatched for episode, season, series, with undo
- My List
- "More like this" from Trakt or `similar`, loaded when reached
- Channel page with "Watch live", "Now" and "Next"

**Not in this feature**

- Person pages, collections, ratings by the user

**Slices**, each one commit with its own proof

1. Header and main action
2. Seasons and episodes
3. Marking with undo
4. Cast and trailers
5. "More like this"
6. Channels

**Proof:** Table of cases for the main action: new, started, watched, unreleased, live. Live on TV and phone.

## Deferred

- **"More like this"** (slice 5): the `similar` links of an add-on carry only names, no titles to open. It comes with the [Trakt](feature-trakt.md) milestone.
- **"Now" and "Next"** (slice 6): moved to the [roadmap](../roadmap.md#later), together with the programme guide. A channel shows "Watch live" only.
- **Playing:** the main action and the episodes answer with a message until [stream selection](feature-stream-selection.md) and the [player](feature-player.md) exist.

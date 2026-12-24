# Feature: Stream selection

**Status:** active; the list, its filters and the attempts are built; the [player](feature-player.md) carries them out. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Media details, Add-ons.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/app/(app)/streams.tsx`, `StreamList.tsx`, `src/utils/stream*.ts`, `useMediaNavigation`, `useAutoPlay`, `useAutoPlay.race` and their tests, external/YouTube handoff with `setLastStreamTarget`, flow `streams.yaml`. See [RN inventory](../rn-feature-inventory.md#stream-selection).

## Maintainer direction

- Streams come through the content-source abstraction (Stremio SDK/add-ons first; other kinds of sources are hooks for later), not a Stremio-only data path. Meta aggregation is shared with Search/Details/Home.
- Use overflow "…" menus for secondary actions.

## Implementation plan

**Goal:** Choose once, afterwards it just starts; and if a stream fails, the next one is tried.

Binding spec: blueprint [stream selection](../redesign/blueprint.md#stream-selection), [starting a stream](../redesign/blueprint.md#starting-a-stream); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Panel with sections per add-on in the user's order
- Filters for add-on, resolution and size, with "Not specified"
- Remembered stream and `bingeGroup`
- Order of attempts, limits, loading screen "Stream 2 of 5"
- Marks for failed streams
- External links, only by hand

**Not in this feature**

- Ranking streams

**Slices**, each one commit with its own proof

1. Sections that fill independently
2. Remembered stream without waiting
3. Attempts as pure rules with a simulated engine
4. Loading screen and marks
5. Filters

**Proof:** Fixture streams that are refused, silent, unreadable, slow but alive; device offline. Checked live with real failures on TV.

# Feature: Settings

**Status:** started: Profile, Playback, Subtitles and Add-ons. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** App shell, Profiles, Player, Library; feature-owned sections are wired as their milestones land.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/app/(app)/settings/{index,subtitles,ui,home,playback,profiles,about,addons,data,integrations}.tsx`, `src/components/settings/*`, `ui.store.ts`, `app-settings.store.ts`, `home.store.ts`, `playback.store.ts`, flow `settings.yaml`. See [RN inventory](../rn-feature-inventory.md#settings).
- Feature-owned pages: Add-ons, Trakt/Simkl integrations, Downloads, Remote control, What's New/About.

## Maintainer direction

- The whole storage architecture is rethought in M5; Settings exposes the resulting data/storage management (caches, history, lists, provider data) cleanly.
- Overflow "…" menus are used for secondary actions where appropriate.
- Downloads is in scope; its settings page is owned by the Downloads feature.

## Implementation plan

**Goal:** Few pages in everyday words; nothing has to be set before the app is good.

Binding spec: blueprint [settings](../redesign/blueprint.md#settings); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Pages as in the blueprint, two columns on wide windows
- Subtitle preview
- "Advanced" with engine, output and caches

**Not in this feature**

- Search in the settings, unless testing shows a need

**Slices**, each one commit with its own proof

1. Structure and navigation: a primary destination that lists its pages, Add-ons first (built ahead)
2. Profile, playback, subtitles
3. Advanced and clearing caches

**Proof:** Clearing caches leaves library, covers' records and progress unchanged. Focus walk on TV.

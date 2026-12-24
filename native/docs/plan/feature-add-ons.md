# Feature: Content sources and add-ons

**Status:** built; slice 8 with real add-ons needs the maintainer’s list. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Data foundation, Profiles.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Maintainer direction

- Stremio SDK/add-on support is one slice. Design the content-source boundary so other kinds of sources can be added later without rebuilding Home/Search/Details; do not implement those alternatives in this slice unless the rethink decides to.
- First-class metadata providers (TMDB/TVDB) are an architecture hook for M5, not an implementation task here.
- Meta caching and aggregation are rethought in this slice's architecture questions.

## Audit inputs

- RN: `src/app/(app)/settings/addons.tsx`, `AddonsSettingsContent.tsx`, `src/store/addon.store.ts` (`configsByProfile`, `addonOrderByProfile`, Home/Search catalog toggles, reorder, configure link), `src/utils/addons.ts`, setup wizard add-ons step. See [RN feature inventory](../rn-feature-inventory.md#add-ons-management).
- M2 has a global install/remove screen (temporary rail entry) and a validation-level Stremio client; the native content-source model replaces it.

## Implementation plan

**Goal:** Installing is enough; one order counts everywhere, and a broken add-on is named.

Binding spec: blueprint [add ons](../redesign/blueprint.md#add-ons), [source interface](../redesign/blueprint.md#source-interface); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Source interface and `StremioSource`
- Install by URL, `stremio://` and with a query; identity by URL
- Order, on or off, configure, remove, health line
- Metadata merging in add-on order
- `proxyHeaders`, `isLive`, programme fields and cache hints in the model

**Not in this feature**

- Implementations of other kinds of sources, TMDB/TVDB

**Slices**, each one commit with its own proof

1. Local add-on line-ups from the [test setup](../test-setup.md#several-add-ons-at-once); source interface, protocol fields, client changes
2. Install and errors
3. Installed once for everybody, in one order; each profile chooses what it uses
4. Health and retry
5. Merging

**Proof:** Line-ups `normal` and `rough` scripted and live, two configurations of one add-on, then the maintainer's real add-ons by hand. No manifest URL in logs.

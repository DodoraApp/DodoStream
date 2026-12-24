# Feature: App shell and navigation

**Status:** complete. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** M3 design foundation/UI kit.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/app/_layout.tsx`, `src/app/index.tsx`, `src/app/(app)/_layout.tsx`, `src/app/(app)/(tabs)/_layout.tsx`, `src/components/layout/ResponsiveLayout.tsx` and `TVSidebar.tsx`, `useBreakpoint.ts`, `useTVBackButton.ts`, `toast.store.ts`, `ui.store.ts`, `app-settings.store.ts`. See [RN inventory](../rn-feature-inventory.md#app-shell-and-navigation).
- Boot: native app start (settings, profile state, content sources as they land); no legacy import in the initial scope. E2E determinism comes from test/dev configuration, not device-class flags.

## Implementation plan

**Goal:** The app opens straight into stored content, and Back and focus behave the same everywhere.

Binding spec: blueprint [navigation](../redesign/blueprint.md#navigation), [back](../redesign/blueprint.md#back), [focus](../redesign/blueprint.md#focus), [window sizes](../redesign/blueprint.md#window-sizes), [states](../redesign/blueprint.md#states); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Tabs, routes and panels on the M3 navigation, for all window sizes
- Boot with active profile and theme only; damaged settings fall back to defaults
- Shared handling of loading, empty, partly failed, failed and offline
- Messages with undo; the "…" menu pattern
- End-to-end tests on the desktop target with the real wiring, screenshots of the frame (replaces the planned Maestro harness)

**Not in this feature**

- Screen contents, profile switching, Settings pages

**Slices**, each one commit with its own proof

1. Routes and panel layer with Back order
2. Focus: first target, return, neighbour when the item is gone
3. Boot sequence and fallback
4. State and message patterns
5. Native flows for phone, tablet and TV

**Proof:** Headless focus tests for return and late content; live on TV and phone: Back order, rotation, process death.

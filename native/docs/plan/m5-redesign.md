# M5: redesign — RN audit, architecture/UX blueprint, feature implementation plan

**Status:** complete; released by the maintainer. Results: [RN audit](../redesign/rn-audit.md), [API limits](../redesign/api-limits.md), [blueprint](../redesign/blueprint.md), [data architecture](../redesign/data-architecture.md). M4 legacy migration is deferred. No feature code lands in M5.

The base ends with the design foundation/UI kit/gallery (M3). DodoStream Next is a separate new app for now; there is no legacy user-data migration or RN parity gate in the initial scope. The port is incremental: each feature starts from the RN app and the maintainer's learnings, is rethought with the maintainer, planned, and then implemented with improvements and new features rather than cloned 1:1. M5 produces the shared audit/blueprint once for the whole app.

Inputs: the RN app (`src/`) and the maintainer's daily-use learnings, [rn-feature-inventory.md](../rn-feature-inventory.md), [greenfield-audit.md](../greenfield-audit.md), [product-direction.md](../product-direction.md) and the M3 design foundation/UI kit.

## Steps

1. **Audit the current RN UI and architecture.** Write `native/docs/redesign/rn-audit.md`:
   - Every route, screen, overlay, modal and state per form factor (TV, tablet, phone), navigation structure, component usage, focus/key handling, loading/empty/error/offline states, copy/i18n, and visual/UX pain points.
   - Architecture: route/state ownership, Zustand stores, hooks, React Query/API/caching, SQLite schema/queries, DataStores, sync, downloads, local server, and the workarounds or bugs the rewrite should remove.
   - The maintainer's experience per feature: what works, what annoys them in daily use, what they want changed or added. Record their opinions as product input, not as implementation requests.
   - Test and flow coverage: which RN tests are behaviour specs to port, which assert replaced UI, which flows exist.
2. **Rethink the full architecture and UI.** Write `native/docs/redesign/blueprint.md`:
   - Information architecture and navigation: primary destinations, adaptive rail/tab chrome by window size class, account overlay, Settings entry, back/focus behavior, deep links.
   - Screen flows and states for each feature on adaptive window size classes (compact/medium/expanded), including TV focus behavior.
   - **Overarching product choices** (settle before feature plans; they are binding until deliberately revised; maintainer direction in [product-direction.md](../product-direction.md)):
     - Library model: separate History from Continue Watching; define My List, History and Continue Watching, what belongs in each, how items enter/leave, completion/resume rules, episode/show grouping. History gets a dedicated, intuitive UI with search, filters, sorting, cleanup actions; My List and History become richer to browse/manage; overflow "…" menus; per-profile scoping; Trakt/Simkl interplay; Downloads placement is decided here.
     - Home: customization model (rail selection/order/visibility, hero sources/count per profile), navigable hero interaction, native rail scrolling (focus moves card-by-card and scrolls just enough; no jump-to-end), card captions/placeholders and overflow menus.
     - Search and catalog browsing: search entry/interaction, source fan-out, metadata aggregation and dedup, result grouping, filters/sort, catalog grid and paging.
     - Details, stream selection and playback: keep/refine details contents; source abstraction; stream grouping/filtering/ordering, external handoff, autoplay; player UI kept with new chapter markers (segmented seek bar, clear chapter labels/skip affordances, focus previews); overflow menus; session ownership, resume/progress, audio/subtitles, skip intro, up-next, error/fallback, stats.
     - Profiles: onboarding/setup, profile gate/PIN, editor/avatars, profile switcher, per-profile scoping of state.
     - Content sources and add-ons: install/remove/configure, per-profile catalog visibility/order, Home/Search toggles. Stremio SDK/add-on support is one slice; design the source boundary so other kinds of sources can be added later without rebuilding features. First-class metadata providers (TMDB/TVDB) are provider hooks in the architecture, not implemented now.
     - Integrations and sync: Trakt/Simkl auth, sync scope, pending queue, scheduling, logs/badges.
     - Downloads (in scope since the M5 kickoff), remote control, What's New/About, settings IA.
     - Non-functional: performance budget on low-end TV, focus/test strategy, overflow "…" menus as the standard management pattern, error/toast conventions, accessibility, i18n.
   - Storage rethink: native data model/schema (SQLite schema/migrations, DataStores, file layout, image/database/meta caches, downloads), starting greenfield rather than from the RN schema; meta caching/aggregation across sources and providers; legacy migration (M4) is deferred and only an optional later import bridge.
   - Adaptive layout and input architecture: window size classes instead of `isTv`; focus/IME behavior from Compose/Android; responsive chrome and screen shells.
   - Architecture: feature/module boundaries, navigation graph, ViewModel/state/repository ownership, caching/paging, content-source and metadata-provider abstractions, sync/local-server structure (including the downloader), test strategy.
   - Greenfield cleanup from [greenfield-audit.md](../greenfield-audit.md): test-tag/Maestro strategy, data/client behavior and constants to keep/change/drop, native asset ownership, E2E fixture/flow assumptions (moving the harness from `.dev` to the Next app id), and optional later legacy-setting mappings.
   - An explicit keep / change / drop list against RN, with reasons.
3. **Write the new feature implementation plan.** Using the blueprint, finalize the feature list, grouping and dependency order in [migration-plan.md](../migration-plan.md#milestone-index) and fill in the first-pass plan (scope, non-goals, UX/architecture, slices, verification) in each `native/docs/plan/feature-*.md`. Add or merge feature files if the redesign calls for it. Keep explicitly deferred items (first-class metadata providers, RN legacy migration) out of the implementation slices while recording their architecture hooks and revisit points. Each feature milestone still refreshes its own audit/rethink before coding, but M5 sets the roadmap.
4. **Steering review M5.** Stop and present the audit summary, blueprint and feature roadmap. Decide: approve architecture/UX blueprint and feature order, or revise. Feature milestones start only after approval.

Verify: markdown links/formatting and consistency between blueprint, milestone index and feature files.

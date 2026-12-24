# Feature: Search and catalog browsing

**Status:** active. All slices are built and wait for a check on devices. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Add-ons, Profiles, App shell.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/app/(app)/(tabs)/search.tsx`, `src/app/(app)/catalog.tsx`, `src/api/stremio/hooks.ts` and `src/api/stremio/__tests__/hooks.test.ts`, search fan-out with `Semaphore(3)`, grouped results, catalog grid/paging, flow `search.yaml`. See [RN inventory](../rn-feature-inventory.md#search-and-catalog-browsing).

## Implementation plan

**Goal:** Suggestions without a single request, results as they arrive.

Binding spec: blueprint [search and catalog](../redesign/blueprint.md#search-and-catalog); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Local suggestions and recent searches
- Search on submit, three at a time, cancelling the old one
- One entry per ID, grouped into movies, series and channels
- Catalog grid with paging and genres

**Not in this feature**

- Live search against add-ons, person search

**Slices**, each one commit with its own proof

1. Local suggestions
2. Search and grouping
3. Partial failures
4. Catalog grid and genres

**Proof:** Request counter: zero while typing, one per catalog on submit. Focus stays while results arrive, on TV.

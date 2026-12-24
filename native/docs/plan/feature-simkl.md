# Feature: Simkl

**Status:** built; the [real run](../test-setup.md#the-real-run) passes, alone and together with Trakt. Open: the check on devices, and an account with PRO or VIP. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Trakt and the sync engine.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/api/simkl/*` (client, id-resolver, sync-service incl. e2e and tests), shared pending-watch-sync and sync-guard behavior, `integrations.store.ts`, integration settings. See [RN inventory](../rn-feature-inventory.md#simkl).

## Implementation plan

**Goal:** The second service on the same engine.

Binding spec: blueprint [trakt and simkl](../redesign/blueprint.md#trakt-and-simkl); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Sign-in, first fetch in sequence, changes since the last run
- Deletions through the ID list
- Bulk times recognised, so the timeline stays clean
- Rules for repeats on free accounts
- Both services at once

**Not in this feature**

- Calendar, ratings, changing a status by hiding a title

**Client ID:** `-Pdodo.simklClientId=…` or the same line in `~/.gradle/gradle.properties`, from an app registered for AUTH V2. Without it the app does not offer Simkl.

**Slices**, each one commit with its own proof

1. Accounts and `FakeSimkl` from the [test setup](../test-setup.md#trakt-and-simkl-accounts), sign-in and first fetch
2. Changes and deletions
3. Sending with the 20-second lock
4. Trakt and Simkl together

**Proof:** Recorded answers including completed series with filled-in times. Within 500 requests a day in normal use, counted. The [real run](../test-setup.md#the-real-run) passes for Simkl alone and for both services together.

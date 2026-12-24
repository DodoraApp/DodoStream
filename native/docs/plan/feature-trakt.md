# Feature: Trakt

**Status:** built; the [real run](../test-setup.md#the-real-run) passes, alone and together with Simkl. Open: the check on devices, and an account with VIP. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Profiles, Add-ons/metadata resolution, Media details, Library, Player, Settings IA.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/api/trakt/*` (client, rate-limiter, id-resolver and tests), trakt sync-service and tests, `use-pin-auth`, `use-integration-sync` and test, `sync-guard`, `pending-watch-sync`, `PendingWatchSync`, `useSyncProviderBadges` and test, `integrations.store.ts`, integrations settings and sync log, `scripts/sync-e2e` (81 real-API cases, `DODO_SYNC_E2E=1`, `.e2e-tokens.json`). See [RN inventory](../rn-feature-inventory.md#trakt).

## Implementation plan

**Goal:** Connect once, then forget about it.

Binding spec: blueprint [trakt and simkl](../redesign/blueprint.md#trakt-and-simkl); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Sync engine for both services: comparison, outbox, matching, brake
- Sign-in by code, encrypted tokens, refresh
- History, My List, playback events
- Status, waiting and rejected changes in the settings
- Attribution

**Not in this feature**

- Ratings, recommendations, resume positions between devices

**Client ID:** `-Pdodo.traktClientId=…` or the same line in `~/.gradle/gradle.properties`. Without it the app does not offer Trakt.

**Slices**, each one commit with its own proof

1. Accounts, protection against the wrong account and `FakeTrakt` from the [test setup](../test-setup.md#trakt-and-simkl-accounts); settle the open Trakt questions (done, see [API limits](../redesign/api-limits.md#trakt))
2. Comparison as pure logic with random sequences
3. Sign-in
4. First connection
5. Changes and deletions
6. Outbox and playback events
7. Status and brake

**Proof:** Random sequences: both sides agree, nothing twice, a second run changes nothing. The [real run](../test-setup.md#the-real-run) passes on the `robot` account; TV and phone share the `living room` account live.

# Feature: Remote control

**Status:** planned, part of 1.0.0 (maintainer, 2026-12-24); implementation plan written in M5, released by the M5 steering review. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** App shell, Add-ons, Settings, Player (capabilities decided in the rethink).

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/api/local-server/{router,handlers}.ts` and tests, `packages/remote-ui` (`/api/v1` contract), `local-server.store.ts` and test, QR/PIN pairing, Ktor CIO on `0.0.0.0:7676`, embedded remote UI asset. See [RN inventory](../rn-feature-inventory.md#remote-control).

## Implementation plan

**Goal:** Type and manage add-ons on the phone instead of with the remote.

Binding spec: blueprint [phone remote whats new about](../redesign/blueprint.md#phone-remote-whats-new-about); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Local page, only while switched on
- Pairing with a new secret, expiry, block after wrong attempts
- Add-ons and text input
- Personal keys in URLs never shown in full

**Not in this feature**

- Playback control, access from outside the home network

**Slices**, each one commit with its own proof

1. Server and lifetime
2. Pairing
3. Add-ons
4. Text input

**Proof:** Wrong, expired and reused secrets are refused. Live with a phone browser.

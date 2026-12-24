# Feature: Remote control

**Status:** planned, part of 1.0.0.

**Goal:** Type and manage add-ons on the phone instead of with the remote.

Binding: [blueprint](../architecture/blueprint.md#phone-remote-about-update) and [data architecture](../architecture/data-architecture.md). The page in the browser is `packages/remote-ui`; its server runs inside the app with Ktor.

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

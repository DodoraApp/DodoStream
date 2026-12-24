---
name: android-interactive-verification
description: Session-scoped check of DodoStream on Android and Android TV through the agent-device MCP server - test add-ons, APK, interaction and evidence.
---

# Android interactive verification

Use this only when the expectation crosses a boundary the desktop tests cannot observe: the real remote, the on-screen keyboard, players, lifecycle, system UI, notifications, speed or geometry on a device. Everything else stays lower on the ladder in `AGENTS.md`.

## Permission and ownership

Confirm that the task requires device evidence or that the user authorized it. If no agent-device session is active or another agent uses the target, ask before acquiring, booting or reusing one. All interaction goes through the `agent-device` MCP server, never its CLI or raw `adb`. Keep exactly one session per worktree and release it with `close`, also after a failure.

## Before starting, record

- The expectation: initial state, action, final state.
- Phone, tablet or TV.
- The APK: `./gradlew :androidApp:assembleDebug` → `androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk`. For speed and R8 use `assembleE2e` → `…/apk/e2e/androidApp-universal-e2e.apk`. Both have the app ID `app.dodora.dodostream.next`.
- The [line-up of test add-ons](../../../docs/test-setup.md#fixed-line-ups).

## Sequence

1. Start the add-ons: `pnpm test-addons <normal|rough|many>`. The `/manifest.json` of each one is its only readiness probe. An emulator reaches them at `10.0.2.2`, a real device needs `--network`.
2. Boot or bind the device, install the APK, open the app. Clear its data only when the check needs a clean start.
3. Install add-ons with their `stremio://` link.
4. Run the recorded steps with `tv_remote`, `press`, `fill` or `swipe`. At each meaningful state take a screenshot and a snapshot.
5. On failure repeat the exact sequence, state one cause, change one thing, retest.
6. Close the session and stop the add-ons.

## Evidence

Record `initial state → action → observed state` and the files that support it. A screenshot alone does not prove focus: name the ring and the focused element of the snapshot. Files go under `build/evidence/`, which is ignored. No real add-on names, addresses, keys or user names in any of them.

A behavior the desktop can observe after all becomes an `AppTest`, so that nobody has to check it by hand again.

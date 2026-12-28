---
name: slice-development
description: Behavior-first planning, verification, debugging, review, and checkpointing for non-trivial DodoStream changes.
---

# Slice development

Use this skill for a non-trivial behavior change. It is mandatory when autonomous work contains two or more behavioral slices. A slice is one user-visible or system-observable outcome plus the smallest coherent state, UI, data, and test work required to deliver it. Do not split a behavior into technical layers such as types, service, component, and tests.

## Inputs

Before editing, identify:

- The requested outcome and affected platforms.
- The existing tests, test add-ons, utilities, and components that own the behavior.
- Every known caller of an exported symbol that will change; use LSP references when available.
- Whether device verification is authorized and whether an agent-device MCP session is available.
- Already-created checkpoints and any contracts they establish.

Write no more than one concise record per slice:

```md
Goal: <single user or system outcome>

Slice <n> — <observable behavior, not implementation layer>
Expectation: <user/system can ...>
RED: <focused failing test command, or reproducible device interaction + expected evidence>
GREEN scope: <smallest named files/symbols; existing utility/component to reuse>
Verify: <L0–L5 command(s) and expected observation>
Device: no | conditional <specific trigger> | yes <native boundary>
Checkpoint: <Conventional Commit subject, or “single-slice final commit”>
```

## State loop

1. **INTAKE** — confirm the outcome, affected platforms, number of behavioral slices, checkout and branch, and permission boundary.
2. **SLICE_PLAN** — record the selected slice and its existing callers, owner, RED expectation, proof path, and checkpoint subject.
3. **DEFINE_EXPECTATION** — state the exact observable behavior before changing code.
4. **ESTABLISH_RED** — use a focused failing `desktopTest` for logic, data, focus and flows. For behavior only a device shows, use a repeatable interaction and expected hierarchy, screenshot, or log evidence; never invent a low-value unit test.
5. **IMPLEMENT_MINIMUM** — change only the causal code and the tests/flow needed for this slice. Reuse existing repository primitives and leave the app coherent.
6. **TARGETED_VERIFY** — run the lowest ladder level that can observe the expectation. Escalate only when a changed boundary is not observable at that level.
7. **DEVICE_REQUIRED?** — if the expectation needs a real Android device, use `android-interactive-verification` only with explicit authorization and an agent-device MCP session.
8. **SLICE_REVIEW** — inspect the slice for unrelated files, unnecessary abstractions, duplicate or stale paths, weak assertions, debug noise, accidental snapshots, and behavior outside the stated expectation.
9. **CHECKPOINT_COMMIT** — commit the reviewed slice before selecting the next one. A conversation checkpoint is not a Git checkpoint.
10. **INTEGRATION_VERIFY** — after the last slice, run the union of affected checks and the final gate, then compare the complete change against the original request.

If a check fails, enter **DEBUG**: rerun the same reproduction, narrow the failure using the relevant diff/log/hierarchy, state one causal hypothesis, change one causal area, and rerun the targeted check. After three consecutive attempts without new evidence, return to `SLICE_PLAN` and split or replace the remaining slice, add diagnostic evidence, or escalate only if the current level cannot observe it. Completed checkpoints remain valid unless their contract is disproven. Revise only unstarted slice records when understanding changes.

## Delegation

Where the agents `implementer` and `device-check` exist (`.claude/agents/`), the main session plans, decides and reviews, and they do the work that fills the context. Without them, do the same steps yourself.

- **Small change** (one clear place): do it directly. A handover costs more than it saves.
- **Planned slice**: give it to `implementer`, one at a time, because all share the checkout. Read its diff yourself, then commit. Send corrections to the same agent; if it is blocked or the second correction fails, take over.
- **Migration, focus architecture or a bug with an unknown cause**: keep it in the main session.
- **Device check**: get the user's approval first, then give device, expectations and APK to `device-check`. Do not call `agent-device` in the main session when this agent is available. Pass screenshots on to the user as files without opening them, unless a finding is unclear.

A task for an agent contains the slice record, the files and symbols already found, what must stay untouched, and the checks to run. The agent does not see the conversation. Its report is no proof: compare it with the diff and with the checks it names.

Keep the plan of a larger feature in `docs/plan/` up to date after each checkpoint, so that a fresh session can continue from it.

## Verification ladder

The levels L0 to L5 are in [AGENTS.md](../../../AGENTS.md#verification-ladder). Select the first level that observes the stated behavior; higher levels are for newly exposed boundaries, not ceremony. Skip L4 for logic and for flows the desktop tests can observe. Enter it before claiming behavior of the real remote, the on-screen keyboard, players, system UI, lifecycle or speed.

## Checkpoint policy

For autonomous multi-slice work, each checkpoint contains exactly one observable behavior and everything required for it: production code, focused tests, reviewed screenshots, strings in every language we maintain, and documents. It passes L0 and its selected targeted proof and uses `<type>(<scope>): <imperative summary>`.

Amend the preceding checkpoint only when all of these hold: the next slice has not started, the correction is solely required by that same slice's expectation or test, and the commit has not been reported, handed off, or used as a later baseline. Otherwise create a new `fix(...)` checkpoint, including for integration defects found after valid checkpoints. Do not create commits for discovery, failed experiments, formatting-only churn, or ignored generated artifacts.

## Final evidence

Report only observed evidence using this literal structure:

```md
Implemented:

- <observable behavior>

Checkpoints:

- <hash> <subject>

Verified:

- <level>: <command or interaction> — <observed result>

Not run:

- <check> — <concrete reason>

Remaining concerns:

- <actual concern, or none>
```

Do not claim a skipped device, CI, credentialed API, or screenshot result. Do not duplicate the repository's durable styling, focus, API, or command rules; those remain in `AGENTS.md`.

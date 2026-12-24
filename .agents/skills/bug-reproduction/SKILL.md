---
name: bug-reproduction
description: Reproduce a reported DodoStream bug and capture evidence. Use when a bug report, GitHub issue, or regression must be confirmed before fixing.
---

# Bug reproduction

## Intake

Take from the report: steps, version (Settings → About), device and Android version, phone, tablet or TV, expected and actual behavior. Versions up to 0.12 are a different app; a report about them counts only if the current one behaves the same.

## Choose the level

1. **A test first.** Most bugs in logic, data, focus and flows reproduce as a `desktopTest`; flows through the app extend `AppTest`. An add-on that behaves badly is played by the cast in the [test setup](../../../docs/test-setup.md#the-cast); a new kind of misbehavior becomes a scripted case.
2. **A device** only for what the desktop cannot show, with `android-interactive-verification` and its permission rules.

Keep going until the bug reproduces, or until three attempts bring no progress; then report what was found.

## Regression windows

Do not start a `git bisect` unprompted. Reason from the reported version and `git log` first; if that is not enough, show the candidate commits and the expected duration, and ask.

## Fix

Continue with `slice-development`, with the reproduction as the RED expectation.

## Close the loop

Prepare the comment for the issue, human and short, and hand the fix off with `pr-handoff`. Post only after the user approved the exact text.

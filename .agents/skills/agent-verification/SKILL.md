---
name: agent-verification
description: Select and run concise deterministic DodoStream verification checks. Use for implementation validation, CI-equivalent checks, static quality checks, or rerunning one failing verification phase.
---

# Agent verification

Select the narrowest check that observes the changed contract. This complements `slice-development`; it replaces neither focused tests nor evidence from a device.

## Commands

```bash
pnpm verify --list                          # phase keys
pnpm verify --only format,lint              # some phases, concise output
pnpm verify --only test-addons --json       # newline-delimited JSON for a caller
pnpm verify --only app --verbose            # stream the output while diagnosing
pnpm verify                                 # the complete gate, after the last slice
```

A failing phase prints its output and stops the run. Successful phases print only name and time.

## Phase selection

| Changed area                              | First check                                                                                               |
| ----------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| Kotlin                                    | `./gradlew spotlessCheck <module>:compileKotlinDesktop`, then the focused `desktopTest --tests '<Class>'` |
| Android-only code or manifest             | `./gradlew :androidApp:testDebugUnitTest :androidApp:lintDebug`                                           |
| Database schema or migration              | `./gradlew :core:data:verifySqlDelightMigration` and the database tests                                   |
| Colors, sizes, strings, module boundaries | `conventions`                                                                                             |
| Documentation or configuration            | `format`                                                                                                  |
| TypeScript                                | `lint`, then `test-addons-types,test-addons` or `remote-ui`                                               |
| Repository scripts                        | `tools`                                                                                                   |
| Workflows                                 | `pnpm verify:workflows`                                                                                   |
| Everything of the app                     | `app` (`./gradlew dodoVerify`)                                                                            |

Run the complete gate only after the focused check passes.

## Boundaries

- No phase acquires a device. For real focus, player or lifecycle use `android-interactive-verification`.
- Never weaken a phase, a tolerance or a rule to hide a failure.

## Exit criteria

Report the exact phases or Gradle tasks and the observed result.

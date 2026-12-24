# M1: component-base bake-off — completed (Material 3 Expressive, variant D)

**Status:** complete.

The bake-off compared B Compose Unstyled, C Composables UI and D Material 3 Expressive on four prototype screens (playback settings, addons list, navigation chrome, stream picker). Decision (2026-12-20): **D, Material 3 Expressive**, `org.jetbrains.compose.material3:material3` 1.13.0 with `MaterialExpressiveTheme`. Compose Unstyled (B) and Composables UI (C) were dropped.

**Kept from the prototypes (into production):**

- The Material 3 Expressive theme adapter: `DodoTheme` wraps `MaterialExpressiveTheme` with color roles derived from the active `DodoColors` preset, M3 typography slots mapped from `DodoTypography` (Outfit/Poppins), the M3 shape scale (8/12/16/24/32 dp) and `MotionScheme.expressive()`. Theme configuration only; stock Material 3 components keep their native state layers, ripple, motion and semantics.
- The navigation chrome design (translucent floating glass container, animated emerald selected capsule, emerald outline focus ring), ported to `:core:designsystem` as `TabBar`/`NavRail` in M2 step 1.
- The hero recipe: emerald-tinted linear gradient with a soft circle accent (Stream picker/details), rebuilt with tokens and string resources in the owning screen milestone.
- TV purpose patterns, not component hacks: explicit initial focus per screen, tab, dialog and panel (`FocusRequester` + `LaunchedEffect` / `initialFocus()`); pointer-only scrims for custom panels; stock M3 `DropdownMenu`/`DropdownMenuItem` with M3 shape/container parameters.
- Known stock M3 TV gap to solve in the Dodo text field: `OutlinedTextField` consumes D-pad up/down and traps focus between controls.

**Reset (deleted after the bake-off):**

- `:prototype`, `:prototype:unstyled`, `:prototype:composablesui`, `:prototype:material3`, `:prototype:android`, their Gradle tasks and conventions exemptions.
- Compose Unstyled and Composables UI catalog entries; fake spec, shell, prototype themes and system-font placeholder typography; hardcoded English labels; prototype-only hand-rolled menu rows and per-component indication overrides.

**Not completed before the decision:** phone emulator and Chromecast HD runs, and the full comparison report (LOC, unstable parameters, transitive artifacts, release cadence). TV emulator evidence is recorded in the implementation log.

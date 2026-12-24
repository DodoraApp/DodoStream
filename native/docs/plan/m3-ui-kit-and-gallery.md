# M3: design foundation, UI kit and component gallery

**Status:** complete; accepted by the maintainer, including the flat look. **Depends on:** M0–M2.

The greenfield cleanup already replaced the RN-derived theme/tokens/presets/scaling/M3 bridge/placeholder and moved strings to native Compose resources (see [greenfield-audit.md](../greenfield-audit.md)). M3 finishes the design foundation with the maintainer, builds the shared high-level UI kit on it, and demos everything on one gallery screen. Feature-specific components (hero, stream rows, player chrome, library list headers, profile switcher, etc.) are out of scope: they are created in the owning feature milestone after its UX is decided.

1. **Extend and tune the native design foundation.**
   - Starting point: native Material 3 role-based `DodoColors` (Emerald), `DodoTypography` (`display`…`pin`), `DodoDimens`, `DodoThemePresets` (Emerald only), `dodoColorScheme` one-to-one mapping, `MotionScheme.expressive()`.
   - Decide with the maintainer: the native preset set (how many, what they change, IDs); whether to reintroduce a native UI accommodation scale (RN `scalingFactor` was intentionally dropped); tuning of colors, typography, spacing, radii, card sizes, focus ring/scale. Persisted RN ids only matter if M4 legacy migration is scheduled later.
   - Add the still-missing tokens: glass shell gradient/border/shadow, selection capsule gradient, elevation/floating shadow, scrim gradient stops, focus visuals; verify on the gallery and `desktopTest`.
   - Keep the visual direction brief (cinematic slate, art-first, emerald accent, floating chrome, Outfit/Poppins as the typography direction).
2. **Complete the high-level component set** from the component table in [migration-plan.md](../migration-plan.md#design-language): focused, selected, disabled and pressed states, token sizing, semantics, strings and TV/phone/tablet behavior. Include the shared overflow "…" menu component/pattern. Verify: `desktopTest` state/focus tests for switch row, slider row, segmented control and the other shared controls.
3. **Chrome and adaptive layout.** Define the native adaptive layout strategy with window size classes (Material 3 adaptive/Compose) — no app-wide `isTv`/device-class flag — and build the final navigation chrome (`TabBar` for compact widths, labeled `NavRail` for expanded widths, selection, focus, avatar/account slot) from the design-foundation tokens; do not carry over the M2 88 dp flat icon rail. The `ProfileSwitcher` overlay content belongs to the Profiles feature.
4. **Animations** from the design foundation, wired into the components, chrome and Nav3 `transitionSpec`.
5. **UI kit gallery screen** (`feature.devgallery`, reachable only in the `dev` flavor through a temporary nav entry). One screen renders every high-level component and both chrome variants over a sample backdrop, with a preset picker, at TV, tablet and phone breakpoints. This is the demo and review screen for the UI kit.
6. **Validate on the M2 example screens** (Home rails, Add-ons, streams list, player controls): re-skin them with the new kit, or replace them with gallery-backed samples. They remain validation artifacts; final UX comes from the M5 redesign and the owning feature milestones.
7. **Strings.** The native Compose resources (`values/strings.xml`, `values-de/strings.xml`, `values-pt/strings.xml`) are now the source of truth; `StringResourcesTest` checks locale key/placeholder parity. M3 may refine key naming/plural coverage while adding new component copy; never hardcode UI copy.
8. **E2E/dev package cleanup (alongside M3).** Move the dev/E2E harness from the temporary `app.dodora.dodostream.dev` package and `dev` flavor to the Next app id (`app.dodora.dodostream.next`), update the E2E build/run scripts, fixture flows, app ids and docs, and remove the reinstall/downgrade caveat. Do this with the UI kit/gallery so the gallery can be exercised by the new harness.

**Steering review M3.** Present gallery screenshots/recording on the TV emulator and a phone emulator, plus `desktopTest` results across all breakpoints. Decide:

- The native design foundation (presets, token values, focus visuals, motion) and the persisted-settings mapping.
- Approval of the UI kit, chrome and gallery.

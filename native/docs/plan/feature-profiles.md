# Feature: Profiles, onboarding and profile switcher

**Status:** built, not yet checked on a device; see the log. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** App shell, Data foundation.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: profile gate in `src/app/(app)/_layout.tsx`, `src/app/setup/*`, `src/components/profile/*`, `ProfileSwitcherCard.tsx`, `src/store/profile.store.ts`, `src/store/setup-wizard.store.ts`, `src/store/__tests__/profile.store.test.ts`. See [RN inventory](../rn-feature-inventory.md#profiles-onboarding-and-profile-switcher).
- 35 persisted Ionicons `avatarIcon` names need a Lucide mapping (outlined avatars).
- Collect the maintainer's daily-use notes on switching profiles, PIN unlock, onboarding and the profile editor.

## Implementation plan

**Goal:** Two steps to a working app, and a switch of profile in two clicks.

Binding spec: blueprint [start and setup](../redesign/blueprint.md#start-and-setup), [profiles](../redesign/blueprint.md#profiles); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Setup: name, then add-on URL, which can be skipped
- Picker only when needed, switcher behind the avatar
- Editor, avatars, theme per profile
- PIN as salted hash with growing delay
- Deleting a profile with all its data

**Not in this feature**

- Kids profile, profile sync, import from RN

**Slices**, each one commit with its own proof

1. Profile store and active profile
2. Setup
3. Picker and switcher
4. Editor and theme
5. PIN
6. Deletion

**Agreed with the maintainer for slices 1 to 3** (2026-12)

- A new profile gets an avatar nobody has yet. Pressing it opens a panel with 8 colors and 24 symbols; this part of the editor came forward to creation. An avatar is stored as one text, such as `rocket:blue`.
- The setup creates the profile at its end, so leaving it earlier keeps nothing. An address without an add-on is said under the field, and the text stays.
- The picker has large avatars, no logo and a glow in the color of whoever has the focus. It appears on every fresh start with several profiles or a PIN, not when Android brings the app back.
- The switcher is a panel behind the avatar. Its focus waits on the profile used before, so two presses change over. Everybody starts at Home with pages of their own.
- `user.db` holds the profiles; `start.json` holds a copy for the first frame, corrected from the database on every start.
- Until the Add-ons feature, `ScriptedAddonSetup` stands in for the installation: it sends no request and stores nothing.

**Decided while building slices 4 to 6** (2026-12; open for the maintainer)

- Everything about the active profile is the first page of the settings: name and avatar, theme, language, PIN, deletion.
- Theme and language belong to the profile. While the picker asks, the app has those of whoever watched last. Without a choice the app follows the device. The language setting of Android itself is not used: it needs Android 13 and would count for every profile.
- A PIN has four digits. Two slips are free; from the third wrong attempt on the next one waits 30 seconds, doubling up to 15 minutes. All start values.
- An entered PIN counts until someone else is watching or the app starts anew. Changing or removing the PIN and deleting the profile ask for it again.
- The PIN is stored as HMAC-SHA256 with a salt. A slow hash would protect nothing: there are ten thousand PINs, and the data beside it is not encrypted.
- Add-ons stay for the others and go with the last profile; the app then starts with the setup.
- A forgotten PIN (maintainer, 2026-12): whoever is watching a profile without a PIN may delete a locked one, but not open it. The panel that asks for the PIN then offers it, with the usual question. When every profile has a PIN, nobody can, except by clearing the data of the app.

**Proof:** Database test that nothing of a deleted profile remains; live on TV and phone with PIN and several profiles.

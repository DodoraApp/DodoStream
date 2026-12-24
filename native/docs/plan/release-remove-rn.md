# Release: remove RN

**Status:** planned, before the merge to `main` (maintainer, 2026-12-24). It is part of the [repository plan](release-repository.md), which also moves `native/` to the top level. Until then RN is frozen.

1. **Delete RN.**
   - Delete `src/`, `app.config.ts`, `plugins/`, `patches/`, `ios/`, `eas.json`, `babel.config.js`, `jest.config.js`, `jest.setup.js`, `drizzle.config.ts`, `expo-env.d.ts`, the RN ESLint, TypeScript and Jest setup, and the Expo/RN dependencies.
   - Root `package.json` stays for the workspace, version, remote-ui, e2e tooling and generators.
   - Delete the RN reference docs that no longer apply (`native/docs/rn-feature-inventory.md`, the RN audit once decisions are captured in code/plan history).
2. **Move the remaining sources of truth.**
   - UI strings are already native Compose resources under `composeResources/values*`; delete `src/i18n/*` with the RN app.
   - Move `src/constants/whats-new/` to `native/whats-new/` (unless already moved in M5).
   - Repoint `new-whats-new.mjs`, `generateWhatsNewResources` and `verify-i18n-parity.mjs` (or its replacement).
   - Delete `scripts/generate-whats-new-registry.mjs` and `scripts/verify-whats-new-registry.mjs`.
3. **Decouple remaining RN-owned tooling.**
   - Debug signing, native version (`native/version.properties`) and launcher artwork are already native-owned; remove any leftover RN upgrade/fixture comments.
   - Remove the `--app rn` E2E path, RN fixture assumptions that no native flow uses, and `usesCleartextTraffic` for fixture hosts (scope it to the dev/E2E manifest or a network security config).
4. **Tooling cleanup.**
   - Delete `verify-test-parity.mjs`, `test-parity.json` and the `native-test-parity` check.
   - Remove the `expo-deps`, `expo-doctor`, `android-prebuild`, `typecheck`, `lint`, `test`, `whats-new-registry` checks.
   - Update `AGENTS.md`, `E2E.md`, `CONTRIBUTING.md` and `.agents/skills/*` to the native rules: `DodoTheme`/`DodoFocusIndication` replace Restyle/`Focusable`, and the migration plan/log are replaced by living native docs.

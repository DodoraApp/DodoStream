# Release: DodoStream 1.0

**Status:** planned; starts after the release-proof and beta milestones.

The new app is released as an update of the React Native (RN) app: same ID `app.dodora.dodostream`, same name, same signing key (maintainer, 2026-12-24). [M4](m4-legacy-migration.md) describes what it takes over.

1. **Release pipeline**, see [repository, CI and automation](release-repository.md). For the asset names see [below](#names-of-the-packages).
2. **Versioning.** `versionName`/`versionCode` come from `native/version.properties` (`versionCode = major*1_000_000 + minor*1_000 + patch`), independent from the RN `package.json` version.
3. **Release notes.** Confirm What's New (when implemented) and the release asset naming with the maintainer.
4. **Material for the release** (maintainer, 2026-12-23). All of it is done before the first public release:
   - **README:** rewritten for Next: features, platforms, tech stack, setup and screenshots. The vision, legal notice, thanks, license and community links stay.
   - **App icons:** launcher icon, TV banner and splash for Next, from the sources in `assets/app/`.
   - **Marketing material:** new screenshots for TV and phone, short description and release announcement. Screenshots show fixture content only. It advertises the [languages](feature-languages.md). The description carries the attribution Trakt requires, see [API limits](../redesign/api-limits.md).
   - **Version:** set the release version in `native/version.properties` with the maintainer; app, About, release notes and asset names agree.
   - **Other documents:** `CONTRIBUTING.md`, `SUPPORT.md`, `SECURITY.md` and the issue templates name the right app and setup.

## Names of the packages

Decided by the maintainer on 2026-12-24: from 1.0 on there is **one universal file** for every device.

- Tag `v<version>`, file `DodoStream-<version>-universal.apk`. The update check of the new app takes nothing else, so the RN releases in the same repository never match. Whoever has a version below 1.0 is offered prereleases too.
- The RN app reads `releases/latest` and offers `DodoStream-<version>-production-<abi>.apk`, on a TV `…-production_tv-<abi>.apk`. It has no other way to find a file.

For the change from the RN app:

- The RN app offers whatever `releases/latest` is, as soon as its version differs from the installed one.
- [ ] **0.99.0 and 1.0.0** also carry the universal file under the eight old names. Whoever has not updated by then gets the page of the release instead of the file and installs it by hand once.
- [ ] Betas are prereleases. Otherwise the RN app announces them to everybody.
- [ ] After 0.99.0 there are no more prereleases below 1.0: every installation of 0.99 would be offered them.

## Farewell to the old app

There is **no last RN release** (maintainer, 2026-12-24). In this order:

1. **DodoStream 0.99.0**, the new app, as a normal release. RN installations get it as their update, and their dialog shows its [notes](release-switch-notes.md), which begin with what moves along and what does not. The number is a proposal: above 0.12.3 and close to 1.0. It reaches everybody, so it has everything planned for 1.0.0 and the proof of the [beta](release-parity-beta.md) behind it.
2. **DodoStream 1.0.0** some weeks later, with what 0.99 taught and with release notes of its own, without the warning.
3. **Renew the access to Trakt** after 1.0.0, on a date set with the maintainer. From then on the RN app cannot connect Trakt any more; the new app signs in with the client ID alone and is not affected. Check that with a test account first.
4. README, Discord and pinned issues describe the new app. The open issues are sorted before the release, see [GitHub cleanup](../roadmap.md#prioritized-before-the-first-public-release).
5. The RN code is [gone from `main`](release-remove-rn.md) since the merge. The repository stays.

**Steering review.** Present the release artifacts, install/launch on TV and phone targets, and the release notes. Decide: publish.

# Feature: What's New, About and release check

**Status:** started: About, release check and update are built. What's New comes after 1.0 (maintainer, 2026-12-24). **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** App shell, Settings.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `WhatsNewModal.tsx`, `GithubReleaseModal.tsx`, `useWhatsNew.ts` and test, `useGithubReleaseNotification.ts`, `useGithubReleaseStatus.ts`, `useAppInfo.ts`, `github-release-asset.ts`, `src/constants/whats-new/*.md`, `scripts/generate-whats-new-registry.mjs`, `settings/about.tsx`, flows `settings.yaml`, `full-journey.yaml`. See [RN inventory](../rn-feature-inventory.md#whats-new-about-and-release-check).

## Implementation plan

**Goal:** News that does not interrupt.

Binding spec: blueprint [phone remote whats new about](../redesign/blueprint.md#phone-remote-whats-new-about); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Question at the start and a dot on Settings for updates; a mark for news
- About, similar to the RN app: version and commit, links (repository, report a bug, request a feature, Discord), legal disclaimer, licence of the app, licences of the libraries and fonts, attributions of Trakt and Simkl
- Check for a new release on GitHub
- Update inside the app: download the universal package, then start its installation; Android asks for confirmation

**To settle for the update**

- Android needs `REQUEST_INSTALL_PACKAGES` and the user's permission for this app to install others. Without it, the app leads to the package instead.
- Android accepts an update only with the same app ID, the same signing key and a higher version code.
- Check the size and checksum of the download, and delete the file afterwards.
- Which repository and which releases count depends on the [release plan](release-cutover.md).

**Not in this feature**

- Installing without a confirmation

**Slices**, each one commit with its own proof

1. About, links, legal text and licences — done; the attributions come with Trakt and Simkl
2. Update check — done, with a question at the start that can wait a day
3. Download and installation inside the app — done; not yet installed on a device
4. What's New

**Proof:** A new installation shows no old entries. No update and no connection stay silent. An interrupted download, a refused permission and a cancelled installation leave the app usable. A real update from one signed release to the next on TV and phone.

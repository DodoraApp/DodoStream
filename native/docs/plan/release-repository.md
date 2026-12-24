# Release: repository, CI and automation

**Status:** planned, before the merge to `main` (maintainer, 2026-12-24). Points marked _proposal_ are not decided.

**Done when:** `main` holds only the new app at the top level, a green CI proves every change, and a release needs one click.

## Order

1. **Publish the branch** `release/1.0.0` (needs approval).
2. **CI for the new app** on that branch, so that everything after it is checked.
3. **Finish the features and texts** of 0.99.0. The big move waits for them, because it touches every path.
4. **Clean up and move** in one go, with no other branch open.
5. **Merge to `main`** with a merge commit, so that the history stays readable. The last RN state gets the branch or tag `legacy-rn` first (_proposal_).
6. **Release automation**, tried with a beta, then 0.99.0.

Between 5 and 6 a push to `main` must not publish anything: today's workflow builds the RN app with EAS and creates a release from `package.json`.

## What is public

Everything in the repository is written for strangers (maintainer, 2026-12-24):

- Sample data, titles and artwork are our own. Real titles appear only where an ID mapping needs them.
- Names of others appear only where the app works with them, and in licenses and credits that are owed.
- Before a push of a new branch: search files, images and commit messages.

## Clean up and move

- [ ] Delete the RN app and its tooling, as listed in [remove RN](release-remove-rn.md). This now happens before the merge, not after 1.0.0.
- [ ] Move `native/*` to the top level. Paths to fix: Gradle and convention scripts, `lefthook.yml`, `scripts/`, workflows, ignore files, skills, links in the docs, the license reports.
- [ ] Decide what stays of the TypeScript part: `packages/test-addons` and `packages/remote-ui` stay; `packages/e2e-addon`, `.maestro/`, `scripts/e2e/` and `scripts/sync-e2e/` go once nothing uses them.
- [ ] `AGENTS.md`: one file at the top that describes the app as it is: modules, rules, checks. No milestones, no RN, no comparison with an old app. `.omp/`, `.agents/skills/` and the Superset and VS Code settings follow.
- [ ] Docs: keep architecture, product principles, roadmap, test setup and open plans. Finished milestones, audits, the RN inventory and the log leave the tree; Git keeps them. Decisions that still bind move into the living docs first.
- [ ] `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `SUPPORT.md`, issue and PR templates. `IDEAS.md` and `E2E.md` go.
- [ ] Proof after the move: full gate, a fresh clone that builds by the README alone, and an update over 0.12.3 once more.

## CI

- [ ] Pull requests: format, conventions, lint, tests, APK. Independent parts run at the same time, with the Gradle cache.
- [ ] No macOS runners: they wait too long (maintainer). The screenshot images come from macOS, so measure first how far Linux is off. If it is off, the images are recorded once in a Linux container that the CI and the local gate both use. Never raise the tolerance for Linux.
- [ ] Protect `main`: changes only with a green CI. There is no protection today.
- [ ] Workflows for EAS, Expo Update and Maestro go, with the secrets `EXPO_*` once nothing needs them.
- [ ] `security.yaml` (actionlint, zizmor) stays.

## Releases (_proposal_)

**release-please**: it reads the commit messages, which follow Conventional Commits already, and keeps one pull request open with the next version and the changelog. Merging it is the release.

- [ ] It writes `version.properties`. A comment behind the value would become part of the value, so the marker needs lines of its own.
- [ ] Merge → tag and **draft** release → build with the release key, tests, checksum, fingerprint of the signature → upload → publish. Never publish first: the RN app would announce a release without a file.
- [ ] The file carries the eight old names too in 0.99.0 and 1.0.0, see [names](release-cutover.md#names-of-the-packages).
- [ ] The release key and the Trakt and Simkl client IDs are secrets of a protected GitHub environment that only the release job can read.
- [ ] Publishing by a workflow starts other workflows only with a token of its own; the Discord message depends on it. The message goes out for minor and major versions, not for patches (maintainer).
- [ ] The notes are written for users. The generated list goes below. 0.99.0 and 1.0.0 are written [by hand](release-switch-notes.md).
- [ ] A bad release is answered with a higher version, because Android does not install a lower one.

## Dependencies

- [ ] **Renovate** replaces Dependabot, never both: Gradle catalog, wrapper, GitHub Actions with pinned hashes, pnpm. The maintainer installs its GitHub app.
- [ ] Groups as in `dependabot.yml` today: Kotlin, AGP and Compose together; format tools together; Media3 on its own. Weekly, a few days after publication.
- [ ] Merge by itself only patch versions of test and format tools with a green CI (_proposal_). Player, Compose and Kotlin always need a look on a device.

## Also before the release

- [ ] **Android developer verification.** Google asks developers outside the Play Store to register with their identity; it started in four countries in September 2026 and is to follow worldwide in 2027. Check the state, whether it covers TVs, and what it costs in privacy. The maintainer decides and registers.
- [ ] **Backup of the release key** in two places. Without it no installation can ever be updated.
- [ ] **Bug reports:** the app sends nothing by itself. Check that a user can hand over version, device and a log without addresses or tokens.
- [ ] **Privacy page:** short; what stays on the device and what goes to add-ons, Trakt, Simkl, IntroDB and GitHub.
- [ ] **Schema freeze** from 0.99.0: every change of stored data needs a migration and a test from the released version.
- [ ] **Weak devices:** start, scrolling, memory and long playback on the Chromecast HD and an armeabi-v7a box, with the release build.
- [ ] **Discord:** bring the information in the channels up to date (maintainer): descriptions, pinned messages, rules and links, how to install and update, supported devices, where to report bugs. Texts are drafted here, the maintainer posts them. Ready for 0.99.0, checked again for 1.0.0.
- [ ] **Old branches** on GitHub are looked through and deleted with the maintainer's approval.
- [ ] **Other places to install from**, such as Obtainium or IzzyOnDroid: check their rules after 1.0 (_proposal_).

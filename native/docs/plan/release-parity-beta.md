# Release: release proof and beta

**Status:** planned; starts after all initial feature milestones.

1. **Small fixes before the release.** Collected from the features; none of them blocks other work.
   - [ ] The page of a channel that is a recording (`isLive: false`) says "Watch live". It should say what a film says.
   - [ ] The state layer of a focused item in a "…" menu sticks out a little beyond the corners of its ring.
2. **Release proof (no RN parity gate).**
   - Native test suite passes: Compose UI/focus, Media3 Robolectric, data/logic tests, `StringResourcesTest` locale parity.
   - Signature-check every key in the native Compose string resources (`values`, `values-de`, `values-pt`) against Kotlin references; every unreferenced key is removed or recorded with a reason.
   - Deferred-scope items (first-class metadata providers, the RN data that is not taken over) and any known gaps are listed with maintainer approval.
   - The app flows and screenshots of every feature pass on the desktop target at TV, tablet and phone size.
   - A complete live pass through agent-device on TV, tablet and phone, with screenshots.
   - One full real run against Trakt and Simkl, and one evening of normal use on TV and phone, as in the [test setup](../test-setup.md#when-it-is-built).
3. **Beta.**
   - Build `release` with the signing key of the RN app (`app.dodora.dodostream`, DodoStream). It replaces an installed RN app; the [takeover](m4-legacy-migration.md) is part of what the beta tests, optionally as a GitHub prerelease `v<version>` with [the universal file](release-cutover.md#names-of-the-packages).
   - The first `next` release starts the schema freeze: after it, every schema/model change needs a `schemaVersion` bump with a `DataMigration`, or a `.sqm` migration with committed snapshot.

**Steering review.** Present the proof outputs, known gaps and beta feedback. Decide: the release version and date.

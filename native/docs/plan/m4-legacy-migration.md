# M4: taking over data of the old app

**Status:** built, 2026-12-24. The update from React Native 0.12.3 is seen live on Android TV. Open: the same on a phone and on a real device with the release key.

## Decisions (maintainer, 2026-12-24)

- The new app keeps the ID `app.dodora.dodostream` and the name DodoStream. A release installs as an update of the React Native (RN) app. The rebranding to DodoTV is off.
- **Profiles and add-ons** come along, nothing else. The first start shows what was moved and what was not.
- The [release notes of 0.99.0](release-switch-notes.md), the first release of the new app for everybody, say so prominently. The RN app shows them before the update.

## What is taken over

| Data                                          | Taken over | How                                                                                                                                                                                                                                                                                                                                          |
| --------------------------------------------- | ---------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Profiles                                      | Yes        | Name and last use as they are. 35 icons and 30 colors become the nearest of 24 symbols and 8 colors. The PIN is hashed. The new app has PINs of four digits: a longer one keeps its first four, and the page says for whom.                                                                                                                  |
| Add-ons                                       | Yes        | Address, manifest and which profile uses them. RN has an order for each profile, the new app one for all: that of the profile used last counts, the rest follows in the order of installation. Without a choice for each profile everybody uses all. The manifests count as old, so the start renews them. The switches of RN have no place. |
| History, Continue Watching, My List, settings | No         | Trakt or Simkl bring back what was synced there.                                                                                                                                                                                                                                                                                             |
| Trakt and Simkl sign-ins                      | No         | Signing in again takes a minute.                                                                                                                                                                                                                                                                                                             |
| Downloads                                     | No         | RN never released them.                                                                                                                                                                                                                                                                                                                      |

## How it works

- `LegacyTakeover` runs once at the start, before the setup. `AndroidLegacyStorage` reads `profiles-registry` and `addon-storage` from `databases/RKStorage`, the database of AsyncStorage.
- Everything is written in one transaction, together with the report for the page. The page returns at every start until somebody presses Continue; the data is taken only once.
- Damaged profiles or add-ons do not hold up the others. If nothing can be read, the page says so and the setup follows. The next start tries again until a profile exists.
- The files of the old app stay where they are. Nothing deletes them yet; `RKStorage` is small.

## Signing key

Android accepts the update only with the key of the RN releases, which EAS manages. The RN version code is 231, the new app has 99,000 for 0.99.0 and 1,000,000 for 1.0.0, so the order is right.

- [x] The maintainer has the key file. Its SHA-256 fingerprint is that of the published APKs: `e2783e3ee7292aa37bfb8cc5d670e5cbd036b68641480a213ed5ec71e7166faf` (0.4.0). The file and its passwords belong in a password manager, never in Git.
- [x] The TV build of the RN app has the same fingerprint, read from the published APK of 0.12.3.
- [ ] The same key goes into the secrets of the [release pipeline](release-cutover.md).

## What follows from the shared app ID

- The two apps cannot be installed side by side, and there is no way back without losing data. `debug` and `e2e` builds have an ID of their own, `app.dodora.dodostream.next`.
- Testers of a release build under `.next` get a new app and start again.
- The RN app announces the new one as its own update; see [the names of the packages](release-cutover.md#names-of-the-packages).

## Proof

- [x] Stored data as several RN versions wrote it, damaged and missing data, a crash before Continue, a second start.
- [x] `RKStorage` on Android 8 and 15 (Robolectric), with entries larger than Android reads at once.
- [x] Android TV 4K emulator, 2026-12-24: the published TV APK of 0.12.3, signed again with the debug key, updated to a `release` build.
- [ ] The same on a phone.
- [ ] On a real device, over an untouched RN release and with the release key.

# Takeover from version 0.12 and older

The versions up to 0.12 were a different app under the same ID, `app.dodora.dodostream`. A release installs as their update and takes over **profiles and add-ons**, nothing else. The first start shows what was moved and what was not.

## What is taken over

| Data                                          | Taken over | How                                                                                                                                                                                                                                                                                                                                                                     |
| --------------------------------------------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Profiles                                      | Yes        | Name and last use as they are. 35 icons and 30 colors become the nearest of 24 symbols and 8 colors. The PIN is hashed. The new app has PINs of four digits: a longer one keeps its first four, and the page says for whom.                                                                                                                                             |
| Add-ons                                       | Yes        | Address, manifest and which profile uses them. The old app had an order for each profile, the new one has one for all: that of the profile used last counts, the rest follows in the order of installation. Without a choice for each profile everybody uses all. The manifests count as old, so the start renews them. The old switches for each add-on have no place. |
| History, Continue Watching, My List, settings | No         | Trakt or Simkl bring back what was synced there.                                                                                                                                                                                                                                                                                                                        |
| Trakt and Simkl sign-ins                      | No         | Signing in again takes a minute.                                                                                                                                                                                                                                                                                                                                        |
| Downloads                                     | No         | The old app never released them.                                                                                                                                                                                                                                                                                                                                        |

## How it works

- `LegacyTakeover` runs once at the start, before the setup. `AndroidLegacyStorage` reads `profiles-registry` and `addon-storage` from `databases/RKStorage`, the database of AsyncStorage.
- Everything is written in one transaction, together with the report for the page. The page returns at every start until somebody presses Continue; the data is taken only once.
- Damaged profiles or add-ons do not hold up the others. If nothing can be read, the page says so and the setup follows. The next start tries again until a profile exists.
- The files of the old app stay where they are. Nothing deletes them yet; `RKStorage` is small.

## App ID and signing key

- Android accepts the update only with the key of the old releases. Its SHA-256 fingerprint is `e2783e3ee7292aa37bfb8cc5d670e5cbd036b68641480a213ed5ec71e7166faf`; the release workflow compares it.
- The old version code is 231. Ours are higher, starting with 99,000 for 0.99.0.
- The old and the new app cannot be installed side by side, and there is no way back without losing data. `debug` and `e2e` builds have an ID of their own, `app.dodora.dodostream.next`.

## Proof

Tests cover stored data as several old versions wrote it, damaged and missing data, a crash before Continue, a second start, and `RKStorage` on Android 8 and 15 (Robolectric) with entries larger than Android reads at once. The update over 0.12.3 was seen live on an Android TV emulator on 2026-12-24. Open before 0.99.0: a phone, and a real device over an untouched 0.12.3 with the release key.

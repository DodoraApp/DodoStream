# The way to 1.0

**0.99.0** is the first release of the new app for everybody. It installs as an update over the versions up to 0.12, and its [notes](release-switch-notes.md) begin with what moves along and what does not. **1.0.0** follows some weeks later with what 0.99 taught.

## Before 0.99.0

**In time:** published well before February 1, 2027. From then on Trakt may refuse the sign-in of the versions up to 0.12, and the notes ask people to connect there before they update.

The order of the last stretch: the languages, the complete pass on real devices, then the remaining small fix and everything the pass turns up.

**In the app**

- [x] [Languages](feature-languages.md), once all texts are final.
- [x] The state layer of a focused item in a "…" menu sticks out a little beyond the corners of its ring.

**Proof**

- [ ] A complete pass on a real TV, a phone and a tablet, with the [explanation of add-ons](feature-addon-introduction.md). It includes the [real run](../test-setup.md#the-real-run) with the test accounts of Trakt and Simkl, and an evening with the `living room` accounts. New since the last live check: the links under About. On a TV with and without a browser, the link, the QR button beside it and the way back; on a phone, that the report about a problem opens filled in.
- [ ] Weak devices: start, scrolling, memory and long playback on a Chromecast HD and an armeabi-v7a box, with the signed file. The [volume measurement](../volume-measurement.md) on the Chromecast HD.
- [ ] The update over an untouched 0.12.3 with the release key, on TV and phone, see [takeover](../architecture/takeover.md).
- [ ] An update from one signed file to the next inside the app.

**Repository**

- [ ] **Docs:** sweep and clean all documents, such as `docs/`, the README and the other Markdown files at the top: remove what is outdated, finished or said twice, fix links, and describe the app as it is. Everything is written for strangers.
- [ ] The release pull request says 0.99.0. If not, a commit with the footer `Release-As: 0.99.0` corrects it.
- [ ] The CI is green on the last commit before the merge, including the screenshots.
- [ ] A signed file for testers, built on the maintainer's computer, passes `scripts/release-files.mjs`, installs and runs.

**Around it**

- [ ] **README:** the pictures are in, from the [media kit](../../media/README.md), only with our own sample titles. Still open: videos, short description and announcement, which advertise the languages.
- [ ] **Discord:** descriptions, pinned messages, rules and links, how to install and update, supported devices, where to report bugs.

## With 0.99.0

- [ ] From now on every change of stored data needs a migration and a test from the released version.

## Clearing up after 0.99.0

Only once 0.99.0 is out, and installs over 0.12.3.

- [ ] **GitHub:** delete the secrets that begin with `EXPO_`. `RELEASE_PAT` and `DISCORD_WEBHOOK_URL` stay.
- [ ] **Expo, project:** delete the environment variables, the stored Android credentials, builds and update channels, then the project itself.
- [ ] **Expo, account:** revoke the access tokens and remove the GitHub app of Expo from the organization. Delete the account only if no other project uses it.
- [ ] **Checkout:** switch the main checkout from `release/1.0.0` back to `main` and delete the release branch.
- [ ] **On the computer:** remove `credentials.json`, the unpacked key and old `.env` files from the checkout, and the leftovers of the old app.

## Before 1.0.0

- [ ] **Android developer verification:** decide whether to register. Nothing changes for 0.99.0: files installed by hand are not checked yet. The check comes to all certified devices in 2027, no date given. Registering costs 25 dollars and needs an ID, a proof of address and a signed file; without it, people have to allow such apps once in a setup that takes a day. So far only phones and tablets are named, not TVs. See [Google's guide](https://developer.android.com/developer-verification/guides).
- [ ] **Licence:** reconsider it, with an iPad app after 1.0.0 in mind. GPL 3 and the terms of Apple's App Store and TestFlight do not fit together without an exception. Choose: keep GPL 3, add an exception for app stores, or change the licence. Check what the parts of others allow (FFmpeg through `nextlib` is GPL 3 and keeps the Android app there) and who else has code in the app.
- [ ] What 0.99 taught, and the corrections of native speakers.
- [ ] Release notes of its own, without the warning. The version comes with the footer `Release-As: 1.0.0`.
- [ ] Check other places to install from, such as Obtainium or IzzyOnDroid.

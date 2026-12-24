# The way to 1.0

**0.99.0** is the first release of the new app for everybody. It installs as an update over the versions up to 0.12, and its [notes](release-switch-notes.md) begin with what moves along and what does not. **1.0.0** follows some weeks later with what 0.99 taught.

## Before 0.99.0

**In the app**

- [ ] [Remote control](feature-remote-control.md)
- [ ] [Languages](feature-languages.md), once all texts are final
- [ ] The page of a channel that is a recording (`isLive: false`) says "Watch live". It should say what a film says.
- [ ] The state layer of a focused item in a "…" menu sticks out a little beyond the corners of its ring.
- [ ] Every key in the string resources is used, or removed.

**Proof**

- [ ] A complete pass on a TV, a tablet and a phone.
- [ ] Weak devices: start, scrolling, memory and long playback on a Chromecast HD and an armeabi-v7a box, with the signed file. The [volume measurement](../volume-measurement.md) on the Chromecast HD.
- [ ] The update over an untouched 0.12.3 with the release key, on TV and phone, see [takeover](../architecture/takeover.md).
- [ ] An update from one signed file to the next inside the app.
- [ ] Downloads for hours, with the screen off.
- [ ] The [real run](../test-setup.md#the-real-run) and an evening with the `living room` accounts.

**Repository**

- [ ] The settings in [releases](../releases.md#what-the-repository-needs).
- [ ] The release pull request says 0.99.0. If not, a commit with the footer `Release-As: 0.99.0` corrects it.
- [ ] The first CI run on GitHub is green, including the screenshots.
- [ ] A file for testers, built by the workflow, installs and runs.

**Around it**

- [ ] **README:** pictures and videos in place of the placeholders, only with our own sample titles. Short description and announcement, which advertise the languages.
- [ ] **Android developer verification:** Google asks developers outside the Play Store to register with their identity. Check the state, whether it covers TVs, and what it costs in privacy.
- [ ] **Backup of the release key** in two places. Without it no installation can ever be updated.
- [ ] **Bug reports:** a user can hand over version, device and a log without addresses or tokens.
- [ ] **Privacy page:** short; what stays on the device and what goes to add-ons, Trakt, Simkl, IntroDB and GitHub.
- [ ] **Discord:** descriptions, pinned messages, rules and links, how to install and update, supported devices, where to report bugs.

## With 0.99.0

- [ ] From now on every change of stored data needs a migration and a test from the released version.

## Before 1.0.0

- [ ] What 0.99 taught, and the corrections of native speakers.
- [ ] Release notes of its own, without the warning. The version comes with the footer `Release-As: 1.0.0`.
- [ ] Check other places to install from, such as Obtainium or IzzyOnDroid.

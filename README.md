[![Discord][discord-shield]][discord-url]
[![Contributors][contributors-shield]][contributors-url]
[![Forks][forks-shield]][forks-url]
[![Stargazers][stars-shield]][stars-url]
[![Issues][issues-shield]][issues-url]
[![License][license-shield]][license-url]

[discord-shield]: https://img.shields.io/discord/1454918816596496496?style=for-the-badge
[discord-url]: https://discord.gg/fMSNVmxKfN
[contributors-shield]: https://img.shields.io/github/contributors/DodoraApp/DodoStream.svg?style=for-the-badge
[contributors-url]: https://github.com/DodoraApp/DodoStream/graphs/contributors
[forks-shield]: https://img.shields.io/github/forks/DodoraApp/DodoStream.svg?style=for-the-badge
[forks-url]: https://github.com/DodoraApp/DodoStream/network/members
[stars-shield]: https://img.shields.io/github/stars/DodoraApp/DodoStream.svg?style=for-the-badge
[stars-url]: https://github.com/DodoraApp/DodoStream/stargazers
[issues-shield]: https://img.shields.io/github/issues/DodoraApp/DodoStream.svg?style=for-the-badge
[issues-url]: https://github.com/DodoraApp/DodoStream/issues
[license-shield]: https://img.shields.io/github/license/DodoraApp/DodoStream.svg?style=for-the-badge
[license-url]: http://www.gnu.org/licenses/gpl-3.0.en.html

<p align="center">
  <img src="assets/app/logo.svg" width="160" alt="DodoStream" />
</p>

<h1 align="center">DodoStream</h1>

<p align="center"><strong>Streaming evolved.</strong><br />An open-source, privacy-focused media hub for Android TV, phones and tablets.</p>

<p align="center">
  <a href="https://github.com/DodoraApp/DodoStream/releases/latest">Download</a> ·
  <a href="https://github.com/DodoraApp/DodoStream/issues/new?template=bug_report.yml">Report a bug</a> ·
  <a href="https://github.com/DodoraApp/DodoStream/issues/new?template=feature_request.md">Request a feature</a> ·
  <a href="https://discord.gg/fMSNVmxKfN">Discord</a>
</p>

<!-- MEDIA 1, hero: a wide picture or a short silent video of Home on a TV, about 1600 px wide.
     Only our own sample titles. Replace the line below. -->
<p align="center"><em>📺 Picture or video of the app on a TV: to follow</em></p>

## Vision

- A modern, fast media hub that feels right with a remote and with a finger.
- It just works: good defaults instead of endless settings.
- Privacy first: no account, no tracking, no ads. Your profiles, lists and history stay on your device. [What the app keeps and what it asks others for](PRIVACY.md).

## Features

- **Add-ons** that speak the open Stremio protocol: install by link, put them in order, choose per profile which ones to use
- **Home** with a stage for the title in focus, Continue Watching, My List and your catalogs; move, rename and hide rows
- **Search** across all your catalogs, with suggestions that never leave the device
- **Player** with chapters, skipping of intros, the next episode, audio and subtitle choice that is remembered per series, and subtitles in your style
- **Another stream is tried by itself** when one does not play
- **Live TV** channels
- **My List and History** with search, filters and sorting
- **Downloads** for films, episodes and seasons on phones and tablets
- **Profiles** with avatar, theme, language and an optional PIN
- **Trakt and Simkl**, both ways, for history and list
- **Updates** inside the app

<!-- MEDIA 2, gallery: four to six screenshots: Home, details, player and My List on a TV; Home and Downloads on a phone.
     Only our own sample titles. Replace the line below. -->
<p align="center"><em>🖼️ Screenshots of TV and phone: to follow</em></p>

What comes next is on the [roadmap](docs/roadmap.md) and in the [milestones](https://github.com/DodoraApp/DodoStream/milestones).

## Install

DodoStream runs on Android 8 and newer: Android TV and Google TV, phones and tablets.

1. Download `DodoStream-<version>-universal.apk` from the [latest release](https://github.com/DodoraApp/DodoStream/releases/latest). One file fits every device.
2. Open it, and allow your browser or file manager to install apps when Android asks.
3. Choose a name, add your add-ons, done.

Later versions are offered inside the app.

**Coming from version 0.12 or older?** The app was rebuilt from the ground up. Profiles and add-ons move along; history, lists, settings and the sign-ins to Trakt and Simkl do not. Connect Trakt or Simkl in the old version and sync once **before** you update, then connect again.

<!-- MEDIA 3, optional: a short video of the installation on a TV. -->

## Languages

English, German, Portuguese, Spanish, French, Italian, Dutch, Polish, Turkish, Romanian, Czech, Hungarian, Swedish, Danish, Norwegian, Finnish and Indonesian. Corrections and more languages are welcome: see [translating the app](CONTRIBUTING.md#translating-the-app).

## Build it yourself

You need a JDK 21, the Android SDK, and for the tools Node.js 22 with pnpm.

```bash
./gradlew :androidApp:assembleDebug
```

The app is written in Kotlin with Compose Multiplatform and Material 3, and plays with Media3. [CONTRIBUTING.md](CONTRIBUTING.md) has the setup and the checks, the [blueprint](docs/architecture/blueprint.md) explains how the app works inside.

## Contributing

Issues and pull requests are welcome. See the [good first issues](https://github.com/DodoraApp/DodoStream/issues?q=is%3Aissue%20state%3Aopen%20label%3A%22good%20first%20issue%22) for a starting point.

- [CONTRIBUTING.md](CONTRIBUTING.md): setup, rules and how to submit changes
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md): how we treat each other
- [SECURITY.md](SECURITY.md): reporting a security problem
- [SUPPORT.md](SUPPORT.md): help and questions
- [PRIVACY.md](PRIVACY.md): what stays on the device and what does not
- [User survey](https://forms.gle/8errZef3y24t9rgd6): five minutes that help us decide what comes next

## Thanks

- [Stremio](https://www.stremio.com/) for the open add-on protocol
- [Trakt](https://trakt.tv) and [Simkl](https://simkl.com) for their APIs, and [IntroDB](https://introdb.app) for the times of intros
- Everybody who reports, translates and contributes

## Star History

[![Star History Chart](https://api.star-history.com/svg?repos=DodoraApp/DodoStream&type=date&legend=top-left)](https://www.star-history.com/#DodoraApp/DodoStream&type=date&legend=top-left)

## Legal / Disclaimer

DodoStream is an independent, community-driven project and is **not affiliated with Stremio**.

DodoStream does **not** host, provide, sell, or distribute any media content, and it comes without add-ons. It is an application that can talk to third-party add-ons and services which the user sets up.

You are responsible for complying with the laws in your jurisdiction and for only accessing content you have the rights to access.

## License

See `LICENSE` for a copy of the GPL-3.0 license.

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

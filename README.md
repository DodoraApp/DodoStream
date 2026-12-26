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

<h1 align="center">DodoStream</h1>

<p align="center">
  <img src="media/key-visual-1080p.jpg" alt="DodoStream on a TV, a tablet and a phone" />
</p>

<p align="center">An open-source media hub for Android TV, phones and tablets.<br />It works with the add-ons you install and comes without content of its own.</p>

<p align="center">
  <a href="https://github.com/DodoraApp/DodoStream/releases/latest">Download</a> ·
  <a href="https://github.com/DodoraApp/DodoStream/issues/new?template=bug_report.yml">Report a bug</a> ·
  <a href="https://github.com/DodoraApp/DodoStream/issues/new?template=feature_request.md">Request a feature</a> ·
  <a href="https://discord.gg/fMSNVmxKfN">Discord</a> ·
  <a href="media/README.md">Media kit</a>
</p>

## Principles

- One app for remote and touch. The layout follows the size of the window.
- Defaults before settings: with a profile and an add-on, the app is ready to use.
- No account, no tracking, no ads. Profiles, lists and history stay on your device unless you connect Trakt or Simkl. [What the app keeps and what it asks others for](PRIVACY.md).

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="media/features/setup.jpg" alt="The two steps of the setup on phones and Home on a TV" />
      <h3>Setup</h3>
      Create a profile and install an add-on. A TV shows a code, so you can type on your phone instead of with the remote.
    </td>
    <td width="50%" valign="top">
      <img src="media/features/add-ons.jpg" alt="The list of streams on a TV and a phone" />
      <h3>Add-ons</h3>
      Install add-ons that speak the open Stremio protocol, put them in order and choose per profile which ones to use. If a stream does not play, the app tries another one.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="media/features/home.jpg" alt="Home on a TV and a phone" />
      <h3>Home</h3>
      The title in focus is shown large, with Continue Watching, My List and your catalogs below.
    </td>
    <td width="50%" valign="top">
      <img src="media/features/edit-home.jpg" alt="A renamed row on a TV and the page to edit Home on a phone" />
      <h3>Edit Home</h3>
      The order is automatic until you change it. Rows can be moved, renamed and hidden.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="media/features/details.jpg" alt="The page of a film on a TV and of a series on a phone" />
      <h3>Details</h3>
      Films and series with cast, seasons, episodes and trailers, if the add-on has them.
    </td>
    <td width="50%" valign="top">
      <img src="media/features/player.jpg" alt="The player on a TV and a phone" />
      <h3>Player</h3>
      Chapters, skipping of intros and the next episode. Audio and subtitle choices are remembered per series. Subtitles can be changed in size, position, font and color.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="media/features/library.jpg" alt="My List on a tablet and History on a phone" />
      <h3>Library</h3>
      My List holds what you want to watch, History every viewing with its date. Both have search and filters.
    </td>
    <td width="50%" valign="top">
      <img src="media/features/downloads.jpg" alt="A film on a tablet and the list of downloads on a phone" />
      <h3>Downloads</h3>
      Save films, episodes and seasons and watch them offline. Available on phones and tablets, not on TV.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="media/features/profiles.jpg" alt="The choice of a profile on a TV and a phone" />
      <h3>Profiles</h3>
      Each with its own list, history, add-ons, theme, language and connections. A PIN is optional.
    </td>
    <td width="50%" valign="top">
      <img src="media/features/integrations.jpg" alt="History on a tablet and the page Connections on a phone" />
      <h3>Integrations</h3>
      Trakt and Simkl keep History and My List in step, both ways. Connecting deletes nothing.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="media/features/live-tv.jpg" alt="A row of channels on a TV" />
      <h3>Live TV</h3>
      Channels play in the same player as films and series.
    </td>
    <td width="50%" valign="top">
      <img src="media/features/themes.jpg" alt="The same page in four colors" />
      <h3>Themes</h3>
      Emerald, Sapphire, Amethyst and Ember, chosen for each profile.
    </td>
  </tr>
  <tr>
    <td colspan="2" valign="top">
      <img src="media/features/privacy.jpg" alt="The PIN of a profile on a TV and My List on a phone" />
      <h3>Privacy</h3>
      No account, no ads, no tracking. The project runs no server that the app talks to. <a href="PRIVACY.md">PRIVACY.md</a> lists every service it asks and what that service receives.
    </td>
  </tr>
</table>

There is also **search** across all your catalogs, with suggestions made on the device, and **updates** inside the app.

### On a phone

<p align="center">
  <img src="media/screenshots/phone/framed/home.webp" width="19%" alt="Home" />
  <img src="media/screenshots/phone/framed/details.webp" width="19%" alt="A film" />
  <img src="media/screenshots/phone/framed/search.webp" width="19%" alt="Search" />
  <img src="media/screenshots/phone/framed/library.webp" width="19%" alt="My List" />
  <img src="media/screenshots/phone/framed/downloads.webp" width="19%" alt="Downloads" />
</p>

All films, series and channels in the pictures are invented for this project. More pictures are in the [media kit](media/README.md).

What comes next is on the [roadmap](docs/roadmap.md) and in the [milestones](https://github.com/DodoraApp/DodoStream/milestones).

## Install

DodoStream runs on Android 8 and newer: Android TV and Google TV, phones and tablets.

1. Download `DodoStream-<version>-universal.apk` from the [latest release](https://github.com/DodoraApp/DodoStream/releases/latest). One file fits every device.
2. Open it, and allow your browser or file manager to install apps when Android asks.
3. Enter a name for your profile and the address of an add-on.

Later versions are offered inside the app.

**Coming from version 0.12 or older?** Version 1.0 is a new app. Profiles and add-ons move along; history, lists, settings and the sign-ins to Trakt and Simkl do not. Connect Trakt or Simkl in the old version and sync once **before** you update, then connect again.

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

DodoStream uses Trakt but is not endorsed or certified by Trakt. It is not affiliated with [Simkl](https://simkl.com) either.

DodoStream does **not** host, provide, sell, or distribute any media content, and it comes without add-ons. It is an application that can talk to third-party add-ons and services which the user sets up.

You are responsible for complying with the laws in your jurisdiction and for only accessing content you have the rights to access.

## License

See `LICENSE` for a copy of the GPL-3.0 license.

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

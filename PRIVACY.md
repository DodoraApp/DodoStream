# Privacy

DodoStream has no account, no tracking, no analytics and no ads. The project runs no server that the app talks to, so we receive nothing about you or what you watch. This page says what the app keeps on your device, and which services of others it asks for what.

It covers version 1.0.0 and newer.

## What stays on your device

- Your profiles: name, avatar, settings and, if you set one, the PIN as a salted hash
- Your add-ons with their addresses, which can contain personal keys
- History, My List, where you stopped, recent searches, and the audio and subtitles you chose
- Downloads
- Answers and pictures from add-ons, kept for a while so that pages open faster
- The sign-ins to Trakt and Simkl, encrypted with a key that Android keeps for the app

Android does not back any of this up and does not copy it to a new device.

## What the app asks others for

Every server that the app talks to sees your IP address, as with any website. DodoStream itself never uses peer-to-peer: nothing is uploaded to other viewers and your IP address never reaches them. Apart from that:

| Who                                | When                                                   | What it receives                                                                                                                                 |
| ---------------------------------- | ------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Your add-ons**                   | While you browse, search and play                      | Which catalog, title or episode you open and what you search for. For subtitles also the name, size and fingerprint of the video file, if known. |
| **Servers of videos and pictures** | When a video plays or downloads, or a picture is shown | The request for that file. Add-ons decide which servers these are.                                                                               |
| **Trakt and Simkl**                | Only if you connect them, for each profile             | What you watch, when, and how far you got; your list and your history. The app reads the same from there. Also the version of the app.           |
| **Trakt, without an account**      | Only if you switch it on for the device                | IMDb ID of each movie and series whose page you open, to find ratings, film series and similar titles. Also the name and version of the app.     |
| **IntroDB**                        | Only if you switch it on for the device                | IMDb ID, season and episode number of what you watch, to find the intro.                                                                         |
| **AniSkip**                        | Only if you switch it on for the device                | MyAnimeList ID, episode number and video length of the anime you watch, to find recap, opening and ending.                                       |
| **ARM**                            | Only if you switch on AniSkip                          | The ID of the anime you watch (from IMDb, Kitsu, AniList or AniDB), to find its MyAnimeList ID.                                                  |
| **YouTube**                        | When the page of a title shows trailers                | The request for the preview picture. The trailer itself opens outside the app, after you press it.                                               |
| **GitHub**                         | When the app looks for a new version or downloads it   | The request for the list of versions or the file.                                                                                                |

These services handle what they receive under their own rules: [Trakt](https://trakt.tv/privacy), [Simkl](https://simkl.com/about/policies/privacy/), [IntroDB](https://introdb.app), [AniSkip](https://github.com/aniskip/aniskip-extension/wiki/Privacy-Policy), [Google](https://policies.google.com/privacy), [GitHub](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement). For an add-on, ask whoever runs it. AniSkip says that children under 13 may not use it. For [ARM](https://arm.haglund.dev/docs) we know of no privacy policy.

The first time you play an anime, the app pauses and asks whether you want AniSkip. Before you agree, neither AniSkip nor ARM receives anything. You can change your answer in the settings, under Playback of the device.

The page of a title offers ratings, film series and similar titles from Trakt. Until you agree, Trakt receives nothing for this. Afterwards it applies to all profiles of the device:

- Trakt learns that somebody at your IP address opened the page of a title. It does not learn your profile, your add-ons or what you play.
- No account is needed. If you have connected one, the app does not use it here, so your Trakt account does not show what you browse.
- The pictures of the films and series it suggests come from Trakt's servers.
- Answers stay on the device for a while, so opening the same page again soon asks for nothing.

You can switch it off at any time in the settings, under Connections. From then on the app asks Trakt for none of this. What Trakt has recorded by then is up to its own [privacy policy](https://trakt.tv/privacy).

## Setting up a TV with your phone

The TV serves a page in your home network while the code is on screen or a phone is connected. Nothing goes over the internet. The connection is not encrypted, so somebody in the same network could read along. The page therefore never shows the full address of an installed add-on.

## Reporting a problem

"Report a problem" opens a form on GitHub that already contains the version of the app, the model of your device and its Android version. You see it before you send it, and you can change it. What you send there is public.

## How long it is kept, and how to delete it

- **An entry of the history:** remove it in the app. It disappears at once and is deleted for good after 90 days, once the connected services know about it.
- **A profile:** delete it in the settings. Its history, lists, settings, downloads and sign-ins go with it.
- **Trakt or Simkl:** disconnect it in the settings. The app deletes the sign-in and tells the service to end it. Your history stays on the device. What the service has stored stays there until you delete it in your account there; you can also withdraw the access of DodoStream there.
- **Everything:** uninstall the app, or clear its data in the settings of Android.

If you updated from version 0.12 or older, the files of the old version, including its sign-ins, stay on the device until you do the latter.

## Permissions

- **Network and home network:** add-ons, videos and the page for your phone
- **Notifications:** progress of downloads
- **Work in the background:** downloads continue while the app is closed
- **Install apps:** updates of DodoStream, after you ask for one

## Questions and changes

Ask on [Discord](https://discord.gg/fMSNVmxKfN) or open an [issue](https://github.com/DodoraApp/DodoStream/issues); both are public. Changes to this page are in its [history](https://github.com/DodoraApp/DodoStream/commits/main/PRIVACY.md).

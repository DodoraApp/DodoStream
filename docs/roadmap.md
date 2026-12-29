# Roadmap

What comes next for DodoStream, and ideas for later. An idea has to meet the [product principles](product-principles.md) and becomes a plan by a decision of the maintainers. Wishes are welcome as [feature requests](https://github.com/DodoraApp/DodoStream/issues/new?template=feature_request.yml).

## Next

**1.0.0** is the first release of the new app. Right after it:

- **Corrections** from the first weeks, also of the translations by native speakers.
- **What's New:** a mark for news after an update, not a dialog.

## Later

No order and no promise.

**Watching**

- **Sleep timer:** stop after this episode.
- **Playback speed:** slower or faster. Sound passed on to a receiver usually cannot change its speed.
- **Audio delay:** move the sound against the picture, for soundbars and receivers.
- **Start from the beginning:** an entry in the menu of a Continue Watching card.
- **Picture in picture:** the video goes on in a small window.
- **Watch privately:** a playback that reaches neither History nor Trakt and Simkl.
- **Watch together:** progress counts for two profiles.
- **Where was I?** After a long break, a short reminder of the last episode, without spoilers.
- **Trailers inside the app** instead of YouTube or the browser. Open: the terms, and the speed on weak TVs.
- **Styled subtitles (ASS/SSA) from add-ons** with their own look too. Until now only those inside a file have it.
- **Subtitles that align themselves:** the times of an add-on's subtitles are fitted to a track in the file.
- **More sources for skipping intros** ([#140](https://github.com/DodoraApp/DodoStream/issues/140)). AniSkip covers anime. Still without a button: anime films, and long anime whose IMDb seasons do not match MyAnimeList.
- **External player:** open a stream in another app ([#22](https://github.com/DodoraApp/DodoStream/issues/22)). Open: how progress comes back.
- **A second engine as fallback** for files that neither Media3 nor FFmpeg inside it can play. libmpv is the first candidate; [libVLC](architecture/libvlc.md) made the app too large.
- **Dolby Vision profile 7** as Dolby Vision instead of HDR10.
- **Truly black bars** around HDR video.

**Finding something**

- **Discover:** films and series by genre, year, rating, language or person. It needs a source such as TMDB, because add-ons filter only their own catalogs.
- **Pick something for me:** one suggestion from My List that fits the time you have.
- **Choose together:** random titles from My List. Everybody scans a QR code on the TV and swipes yes or no on their phone; the first title that all like wins.
- **New episodes:** a row on Home and a notification for the series you watch. Open: how to ask the add-ons rarely enough.
- **Calendar:** what airs this week.
- **Your own collections:** tiles on Home that open a group of catalogs you choose. Those that add-ons supply are [supported](architecture/extended-addon-sdk.md).

**Sources**

- **Your own media server** as a source: Jellyfin, Plex and others. Open: sign-in, and how their titles and watch state fit beside those of add-ons.

**Devices and services**

- **iPad app** from the same code, after 1.0. It needs its own player, without parts under the GPL.
- **Phone as remote:** search on the phone, play and pause on the TV.
- **Casting** from the phone to a Chromecast.
- **Continue on another device:** the resume position travels through Trakt or Simkl, within their [limits](architecture/api-limits.md).
- **Widgets** for the home screen of phones and tablets. Open: what they show.
- **MDBList** beside Trakt and Simkl.
- **Backup and restore** of profiles, add-ons and settings ([#29](https://github.com/DodoraApp/DodoStream/issues/29)).
- **Other places to install from,** such as Obtainium or IzzyOnDroid.
- **Android developer verification:** decide whether to register. Google plans to check apps installed by hand on all certified devices in 2027. So far it names only phones and tablets, not TVs. See [Google's guide](https://developer.android.com/developer-verification/guides).
- **Volume of the sound:** [measure it](volume-measurement.md) on a weak TV device.

**Look**

- **Black theme** for OLED screens.
- **Screensaver:** artwork from My List, full screen.
- **Your year:** a recap of what you watched, at the end of the year.

## No date

- **Ranking streams.** They stay in the order of the add-ons unless somebody chooses one by size or date. Add-ons give no reliable facts about quality to rank by.
- **Search while typing.** Each letter would ask every catalog of every add-on. It needs a source of our own.
- **Person pages.** Hardly any add-on offers them.
- **Kids profile.** Age ratings from add-ons are too incomplete to promise protection.
- **Custom lists** beside My List.
- **Smaller ideas:** voice search, accessibility, shuffle play, watch statistics, own skip length, less animation, suggestions from your history, news about updated add-ons.

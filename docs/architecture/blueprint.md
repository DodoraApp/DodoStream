# Blueprint

How the app works and how it is built. Binding until it is changed here. The reasons are the [product principles](../product-principles.md) and the [API limits](api-limits.md). Numbers marked _start value_ may be tuned after measuring.

## Navigation

- **Primary destinations:** Home, Search, Library, Settings. Rail on wide windows, tab bar on compact ones. The avatar opens the profiles and nothing else. Without a rail it scrolls away with Home and sits in the heading of Settings.
- **Routes:** Tabs → Details → Player. A channel starts from its card. Catalog grid, the pages of the settings and profile editing are pushed. Stream selection is a panel over its origin (sheet on compact windows), not a page.
- **Continue Watching starts playback directly.** Details opens from the "…" menu.
- **Leaving the player** returns to where playback started, with the same card focused.
- **Links:** A `stremio://` link whose path ends in `/manifest.json` is the install button of a website; it asks "Install …?" once a profile is active and installs the add-on. `stremio:///detail/{type}/{id}` opens the page of a title, at its episode with `/{videoId}`, and `stremio:///search?search={text}` the search. Such a link only opens a page: it waits for the profile and its PIN and, while something plays, for the player to close. It is read strictly (the parts percent-encoded, with limits of length), and the newest link wins. Other links only open the app.

### Back

1. Close the topmost layer: menu, dialog, panel, player controls.
2. Go back one page.
3. On a tab: focus the navigation. On touch, return to Home first.
4. On the navigation, or on Home by touch: leave the app.

### Focus

- Every screen names its first target and restores the last one. If that item is gone, focus goes to its neighbour, never to the start of the page.
- Content that arrives late never moves the focused item. New entries go below it, or wait behind a "Show new" action.
- Left at the start of a row reaches the navigation; Right returns to the same card.
- Features use the helpers and components of the design system and handle no keys. The player is the one exception; its key map lives in one place.

### Window sizes

| Window                 | Navigation      | Panels              | Details                    |
| ---------------------- | --------------- | ------------------- | -------------------------- |
| Compact                | Tab bar         | Sheet               | One column                 |
| Medium                 | Tab bar or rail | Sheet or side panel | One column, wide artwork   |
| Expanded, including TV | Rail            | Side panel          | Information beside artwork |

There is no TV flag. Sizes come from the window, focus behaviour from the input.

### States

| State         | Rule                                                                                                 |
| ------------- | ---------------------------------------------------------------------------------------------------- |
| Loading       | Stored content at once. A skeleton only where nothing is stored, after a short delay, at final size. |
| Empty         | One sentence and one action.                                                                         |
| Partly failed | Show what is there; name the failing add-on in a quiet line with "Try again".                        |
| Failed        | Say what happened and what to do. No raw error text.                                                 |
| Offline       | Stored content stays usable, one hint, no repeated toasts.                                           |

## Features

### Start and setup

- The first frame needs only the active profile, its theme and stored rows. Everything else loads behind it. Damaged settings fall back to defaults and say so.
- Setup is two steps: the first profile, then an add-on by URL. The add-on can be skipped; Home then offers it. The add-on step shows three places (titles, streams, subtitles) that fill from the manifests, and a quiet link opens "What are add-ons?".
- Where a remote would have to type, both steps show the code for the [phone](#phone-remote-about-update) beside the question. The phone creates the profile, which ends the setup on the TV, and goes on with the add-ons. A phone that connects at the second step takes the typed name along. The code is left out where a finger can type and without a home network.
- Language follows the device. Sync, playback and Home need no setup.

### Profiles

- The picker appears only with several profiles or a PIN; the last one is preselected.
- Theme and language belong to the profile. Without a choice the app follows the device. A new profile gets an avatar nobody has yet.
- A PIN has four digits and is stored as a salted hash, with a growing delay from the third wrong attempt on. It counts until someone else is watching or the app starts anew. The PIN keeps family members apart, it is not encryption, and the text says so.
- A forgotten PIN: whoever is watching a profile without a PIN may delete a locked one, but not open it.
- Deleting a profile deletes all its data, after a confirmation that names what is lost.

### Add-ons

- Installing is enough. Catalogs, streams, metadata and subtitles follow from the manifest.
- **Installed once for everybody, used per profile.** A new add-on is used by whoever adds it; the avatars of the others are one press away. A new profile chooses from the installed ones and starts with those of its creator. With a single profile there is only a switch.
- Visible: who uses it, order, configure, remove for everybody (with undo), and a health line ("Offline for 2 h").
- **No peer-to-peer.** An add-on that offers peer-to-peer streams (`behaviorHints.p2p`) is marked in the list, in its panel and before installing it from a website. Torrents and magnet links are refused wherever they appear.
- **One order counts everywhere and for every profile:** Home, streams, metadata and search.
- **At a glance:** three places for titles, streams and subtitles fill with the logos of the add-ons from their manifests and disappear once titles and streams exist. They stand in the setup, on the empty Home, on the add-ons page for whoever is watching, and on the profiles page of the phone for every profile. "What are add-ons?" sits behind a quiet link beside the address field: it names the needed kinds (one add-on for titles, one for streams, subtitles optional), shows three short steps with pictures and the search term "Stremio add-ons", and says that DodoStream has no content of its own. The app names no add-on, links to none and does not say which streams to look for.
- `stremio://`, `https://` and URLs with a query are accepted. An add-on is identified by its URL, so two configurations of the same add-on can coexist.
- Manifest URLs can contain personal keys. They never appear in logs, errors or the remote page.

### Home

- **Automatic order:** Continue Watching, My List, then catalogs in add-on order. A catalog with the same type and title set as an earlier one is left out until the user shows it.
- Catalogs of type `collection` join Home rows like any other row and follow the same order and visibility rules.
- **Adjusting**, per profile: the "…" on a row title offers move up, move down, rename, hide. With a remote the same is in the menu of every card, under "Adjust row", because a "…" beside each title would cost a step on the way through the rows. The page "Home" of the settings lists all rows, including hidden ones, and the hero; "Edit Home" at the end of Home opens it too. "Reset" restores the automatic order, with undo.
  - Only what somebody changed is stored. A moved row keeps its place counted from the top; all others stay automatic around it, so a new catalog appears where its add-on puts it.
  - The changes to the rows of an add-on wait while it is switched off or not used by the profile, and end with its final removal. Another order of the add-ons moves only rows nobody has moved.
  - A hidden row is not loaded. Its repetitions stay hidden with it, or one of them would take its place.
  - Focus stays on its card while the row moves, and goes to the row that takes its place when it is hidden.
- **Hero:** a new mix each time the app starts, picked by chance from the front of the first five visible catalogs, which take turns. Left and Right change them. It turns by itself every nine seconds (_start value_); every key and touch starts the nine seconds anew, and it waits while the focus is in the rows, the hero is scrolled away or a menu is open. The main action resumes the right episode.
- Every card has the name of its title in one line below the artwork; a long one is cut. Focus ring and growth are those of the artwork.
- The focused card stays in the second place while its row has more cards. Up and Down bring every row to rest at the same height.
- Staying on a card shows more about the title, see [below](#staying-on-a-card).
- **Animated posters:** where an add-on sends one, the poster of the card under key focus moves after a short rest (600 ms, _start value_), on every page with cards from add-ons, never after a touch and never for library cards. Weak devices, power saving and switched-off system animations leave it still, without a setting; after a warning of low memory until the next start.
- Rows below the visible area load when they come close.
- Below the hero the stage gets lower and posters smaller, so that the next row shows with its title and part of its cards. Touch scrolls freely, without a pinned stage and without snapping.

#### Staying on a card

- After about 450 ms on one card, year, runtime, rating, genres and a short description appear on the stage. Neither focus nor rows move.
- Moving on ends it at once. Holding Right never starts it.
- Shown first from stored data. A missing description costs one request per metadata add-on, only after the wait, and is then cached.
- On touch there is no focus, so the menu of the card shows the same details.

#### Rows on the home screen of Android TV

- Every row of Home can also be a row on the home screen of Android TV, for each profile. "Edit Home" has "Show on TV home screen" in the menu of a row, and says at the row that it is there. Hiding a row on Home does not change this, and neither does "Reset".
- **Without a choice** it is Continue Watching of the first profile without a PIN. A profile with a PIN shows nothing until somebody chooses a row, because everybody in the room sees the home screen.
- **Name:** the profile and the row, "Mia · Continue Watching". With one profile only the row.
- Android shows the first row of an app by itself and asks once for each further one. After a no the row counts as not chosen. A row somebody removes on the home screen itself is offered again in "Edit Home".
- **A press** switches to the profile of the row, which asks for its PIN. A card of Continue Watching goes on playing; if it has moved on by then, the current episode counts. Every other card opens its page.
- **Up to date:** written when the app closes, from what is on the device. Chosen catalogs are asked for once a day.
- Google TV decides itself whether it shows such rows. The programme "Play next" of Android is not used.

### Search and catalog

- Typing sends **no requests**. Suggestions come from recent searches, My List, History and stored catalogs.
- Submit asks each searchable catalog once, at most three at a time. A new search cancels the old one.
- Results appear as they arrive, grouped into movies and series, one entry per ID.
- Collections have their own search group and never appear among films or series. Catalogs of people are not searched.
- Recent searches can be deleted one by one or all at once.
- The catalog grid pages by the add-on's page size and offers the genres the manifest lists.

### Collections

- A title that marks a collection is never a film: no Play, My List, Download, watched mark or place in the hero. It opens its own page instead.
- The page of a collection looks like a catalog page: top bar with the name, then the description if one was sent. With a background it shows the picture as the pinned stage does (on narrow windows over the full width), with the logo or name and the description. Head, nested collections and tabs scroll with the cards, and the picture leaves with them.
- One source becomes a grid, several become tabs over one grid or rows, as the add-on asks; the chosen tab survives Back and process death. Nested collections are a row above either.
- A grid has one card shape, a row one card height. A row always shows its name, also while it loads, fails or is empty; it shows the first page, at most 20 cards, and "Show all" if there is more.
- The parts of a collection are resolved by source: the add-on that answered is the source when no add-on is named, an add-on that is switched off leaves its part out, and a catalog hidden from Home is still allowed.

### Details

- **One main action that is always right:** "Play", "Continue S2 E4 · 18 min left", "Play S2 E5", or "Out on 3 January" without playback.
- Seasons are chips. The page opens with the season somebody is in, also while its next episode is still to come, and with the first one if nothing or everything is watched. The next episode is in view.
- Where an add-on sends them, seasons have their own names and a short overview above the episodes, an episode says whether it is filler or a recap and how it is rated, and everybody in the cast and crew has a role. While the episodes are in use, a wide window has the poster of the chosen season as its background, much darker below the pictures of the episodes; with touch, once the episodes have scrolled into the upper half. It takes no room, and a narrower or low window has none.
- The description shows three lines. If there is more, pressing it opens the whole text.
- Order below: episodes, cast, trailers, film series, similar titles.
- **Similar titles** of a film or series come from the add-ons that list them for it, else from Trakt, and only after its yes. They are asked for when their row comes near; until then it shows its name and the room of its cards, and without any it goes. The title itself and the films of the series above are not repeated. A channel and a collection have none.
- A trailer that is no video of YouTube opens in the browser and has no picture; without a browser it is left out.
- The streams of an episode, opened from its page, name at most three guest stars below the episode.
- "Mark as watched" exists for an episode, a season and a series, covers released episodes only and leaves specials out. "Mark as unwatched" exists for the same three. Both can be undone.
- The facts also name, where an add-on sends them, the age rating, the network of a series or the studio of a film, the airing days and time of a running series and the original title, which is the first to go. Several ratings of an add-on get the line of ratings in its order, at most three on a narrow window; Trakt adds only sources that are missing.
- **From Trakt, without an account:** a line of ratings (IMDb, Rotten Tomatoes, Trakt) below the facts, network and status of a series, the other films of a film series by date of release, and similar titles where the add-ons have none. The facts and the IMDb rating of the add-ons come first. The line of ratings has its room from the start, so that no button moves when it fills. A card appears only if an add-on of the profile can answer for the title.
- **Asked once:** a card below the trailers offers it in one sentence. Every way to turn it on opens a dialog first, which says what comes and what Trakt learns. Where an add-on lists similar titles for the title, neither the card, the dialog nor the line promises them. A yes holds for all titles and profiles of the device, and only then is Trakt asked. After a no, a quiet line stays in the same place. The switch is under Online services of the device. A title without an IMDb ID, a channel and a build without a client ID show none of it, and what Trakt cannot answer is left out without a word.

### Stream selection

- Streams keep the add-ons' order and text. Add-ons are sections in the user's order; each section shows its own loading state, so a late add-on fills its own place.
- Filters: ready to play, resolution, maximum size, add-on, service, source, age and data rate, and an order. A filter appears only if it separates the streams that are there. They stay for the series. Streams without a readable value stay visible in their own group "Not specified".
- The remembered stream has the badge "Last used".
- Torrents, magnet links and torrent files are peer-to-peer. They never appear in the list: one red notice per add-on counts them ("2 peer-to-peer streams unsupported"). Nothing of such a stream is ever opened. Streams an add-on serves over http(s) play like any other, whatever their origin.

#### Starting a stream

It applies to continuing, the next episode, "Start first stream automatically" **and a stream picked by hand**.

**Order of attempts**

1. The remembered link for this episode, if its cache time still allows it. It starts without waiting for any add-on.
2. The same stream, freshly requested from its add-on.
3. Streams with the same `bingeGroup`, in list order.
4. The remaining playable streams, in list order, starting after the failed one and within the active filters.

Continuing with a remembered stream may use all four steps. The next episode uses steps 3 and 4. After a manual choice, step 3 and 4 follow only if that choice fails. If nothing was ever chosen and "Start first stream automatically" is off, the list opens instead.

**When to move on**

| Event                                                       | Reaction                                                                            |
| ----------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| Refused, not found, unreachable host, unreadable file       | Next stream                                                                         |
| Decoder cannot play it                                      | Same stream with the other engine, then next stream                                 |
| No first picture and no data for 12 seconds (_start value_) | Next stream                                                                         |
| Slow, but data arrives                                      | Keep waiting, offer "Try another"                                                   |
| Device is offline                                           | Stop, keep the position, offer "Try again"                                          |
| Failure in the middle                                       | Request the same stream again, then continue at the same position with the next one |

**Limits and display**

- At most five streams per start (_start value_), one at a time, never in parallel.
- The loading screen says which attempt it is. It has the shape of the player controls: a loading line across the whole width, and below it "Choose stream" as a round button with its name at the right edge. It has the focus; Back stops.
- After the last attempt the list opens. Failed streams carry a mark for this session, and focus is on the first untried one.
- Only a stream that really played becomes the remembered one. An attempt alone writes neither History nor progress.
- Links that open another app or website are never opened automatically, and a peer-to-peer stream opens nothing at all.

### Player

- The control bar has play in the middle with ten seconds back and forward beside it. Subtitles and audio, each with a panel of its own, are at the left edge; episodes, next episode, streams and "…" (picture fit, picture-in-picture, statistics, open in external player) at the right one. The focused button shows its name below it: "Play" or "Pause", and "-10s" and "+10s" with the seconds the next press jumps; with touch the names at the edges always show. Audio is there only if there is a choice. The two buttons carry the language in use, the heading says resolution, range and channels (with a single sound also its language), and after the first picture of a stream the same is said once in the upper corner for a few seconds. An arrow at the top left leaves the player. It never takes the focus by itself, so that a second OK does not end the film.
- With hidden controls, OK only shows them, with the focus on play; the next press pauses. The media keys of a remote act at once.
- The controls show the time of day and when the film ends at the top right.
- **Chapters** divide the bar into segments; while seeking, the title of the segment is shown.
- "Skip intro" appears as a button when data exists and has focus on TV if the controls are hidden. It sits at the bottom edge and moves up with the controls. The data comes from the chapters of the file, or from IntroDB and, for anime, AniSkip if somebody switched them on for the device: off by default, because they learn the episode and the IP address. At the first anime the picture waits once, and the app asks whether AniSkip may be used and says what it learns. Credits get the button too when a scene follows them. Nothing is skipped without a press.
- **Next episode:** at the credits the picture shrinks and the next episode starts after a countdown that can be cancelled. Without a credits mark the offer appears 30 seconds before the end (_start value_). The session stays in the player.
- **Picture-in-picture** on phones and tablets: leaving the app while a video plays puts it into Android's small window, and "…" does the same by hand, also while paused. A paused or opening video, a player under a panel and the AniSkip question do not go small by themselves. The small window shows picture and subtitles, or the progress indicator, has one button for play or pause, and closes when the video is over or no stream is left. Not on TVs. The switch is the one Android has for each app; DodoStream has no setting of its own.
- **Remembered per series:** audio language, subtitle language or "off", subtitle delay, picture fit.
- **Automatic engine change** only for decoder errors, never for network errors.
- **Styled subtitles (ASS/SSA) in a file** keep the font, colors, size and position the file gives them. The subtitle settings do not apply to them, the delay does. They are drawn once for each frame of the video, for the time of that frame, and shown together with it, so signs that move with the picture stay in place. Of several tracks in the wanted language they come first. Those from add-ons are shown as plain text.
- **A badge names the format** of each subtitle (SRT, ASS, PGS and others). Tracks of a file always have it, subtitles from add-ons if the address ends in the name of a file. Where an add-on says itself what a subtitle is called, whether it is forced or for people who are hard of hearing, that counts before the guess from its language.
- Subtitle add-ons receive `videoHash`, `videoSize` and `filename`. Results appear as they arrive.
- **External player:** offered in "…" for HTTP(S) streams without custom request headers, not for downloaded files. Live streams are handed over without a position. A position or completion returned by the player is saved by the playback recorder; otherwise the handoff position stays. Returning shows the stream list.
- Position and History are written by the [playback recorder](data-architecture.md#how-it-is-written).

#### Playing large files

1. **The controls answer at once, whatever is playing.** Pause goes straight to the engine and does not wait for the interface. The control bar is prepared once after playback starts and afterwards only shown and hidden while drawing. A slow image, subtitle list or episode list never delays it.
2. **The buffer is limited by bytes**, derived from the memory the device grants, and playback starts as soon as either the time or the byte goal is reached. Media3's defaults behave like this; deviations need a measurement.
3. Video goes to a `SurfaceView`. The position updates only the bar and the time, never the screen around it.
4. During playback the app frees its image memory cache and pauses metadata filling, sync downloads and artwork loading.
5. Loading, unpacking and saving never run on the interface thread. Hardware decoding first. Software decoding of 4K is not attempted on devices that cannot keep up; the next stream is tried instead.
6. The statistics view shows slow frames of the interface, bitrate, buffer in seconds and bytes, dropped frames, decoder and stalls, so a complaint can be turned into numbers.
7. **Two ways to decode:** Media3 with the decoders of the device, and FFmpeg inside Media3 after a decoder error, up to 1920×1200. The way changes only after a decoder error, never after a network error.
8. **Two ways to read a file:** if Media3 does not know the kind of file or gives up on a damaged place, FFmpeg reads the same stream once, from the same position. Playlists stay with Media3. If FFmpeg fails too, the next stream is tried.
9. Dolby Vision profile 7 plays as HDR10 if the device has no decoder for the profile.
10. "Match frame rate" takes the exact rate or a multiple, never "the closest". Playback waits for the screen, which returns to its mode at the end.

**Check:** a fixed set of files (1080p at about 10 and 40 Mbit/s, 4K HEVC at about 60 and 80 Mbit/s) on a weak TV box and the Chromecast HD where it supports the format. **Reaction is measured during the largest file:** from key press to paused picture and to visible controls at most 100 ms each, the same as with a small file. Playback targets: first picture within three seconds after the server answers, no stall while the connection delivers 1.5 times the bitrate, less than 1 % dropped frames.

### Live TV

Live is its own kind of playback, not a film with odd times. What is playing is decided once the first picture is there, and nothing is saved before that:

| Kind           | Recognised by                                                                   | Bar and times                                    | Saved                                             |
| -------------- | ------------------------------------------------------------------------------- | ------------------------------------------------ | ------------------------------------------------- |
| On demand      | The file has a fixed length                                                     | Position, length, chapters                       | Position, History, stream choice                  |
| Live           | The add-on says so (type `tv` or `isLive`), or the engine reports a live stream | "Live" badge and clock, no length, no "min left" | Channel and time of the last visit, stream choice |
| Unknown length | Neither of the two                                                              | Elapsed time only                                | Stream choice                                     |

- **No progress anywhere:** a channel has no position, no progress bar, is never "watched" and never appears in Continue Watching or History. Nothing about it goes to Trakt or Simkl.
- **Pausing and going back** are possible only as far as the stream allows. Then the bar shows this window with "Live" at its right end, and "Back to live" appears as soon as the picture is behind. Without a window, Play after a pause returns to the live edge.
- No next episode, skip button, chapters or "watched" mark. The main action reads "Watch live".
- If the picture stops, the app reconnects to the same stream first and then follows [the attempts](#starting-a-stream). It joins at the live edge, not at an old position.
- **Channels on Home:** a row "Recent channels" takes the place of Continue Watching for them. It exists only after a channel was watched and can be hidden like any row.
- Channel cards are square with the logo. "Now" and "Next" come later, together with the programme guide, see the [roadmap](../roadmap.md#later): then card and player show the progress **of the programme**, computed from its start and end times.
- Channels can be in My List.
- An add-on that lists films under type `tv` gets the bar for the fixed length, but nothing is saved for it.

### Library

Three tabs: **My List**, **History**, **Downloads** (not on TV). Continue Watching lives on Home.

**My List**

- Sorting: automatic (new episodes first, then recently added), recently added, title, year. Filters: movies, series, unwatched, started. Search inside the list.
- Cards show state: "New episode", "S2 E4 next", "Watched".
- Watched titles stay. A quiet line offers to clear them up in one go, with undo.
- Membership is answered from the full table, never from loaded pages.

**History**

- A timeline by day: "Today", "Yesterday", then dates. Each entry shows artwork, title, season and episode with its name, and the time.
- Only finished viewings are entries. What was started and not finished is in Continue Watching.
- Several episodes of a series on one day form one entry that opens in place.
- Search by title, filters for movies, series and period.
- "…" on an entry: remove, watch again, open details. "Clear" offers the last day, the last week or everything; "everything" needs a confirmation, the rest can be undone.
- Removing an entry changes the watched state only if no other entry for that episode remains.

#### Complete cards

A card is **complete** when it has a title, artwork and, for an episode, season and number. The library stores this itself and fills gaps by field, see [library data is complete](data-architecture.md#library-data-is-complete).

Until artwork arrives, the card shows the title on the tonal tile from the kit, in final size. It is replaced once and never moves.

**Check:** import 100 titles into an empty app and open Home and Library without opening Details. Every episode label is visible at once; all visible covers arrive without interaction.

### Continue Watching

Computed from the journal, the positions and the stored episodes. It is not a stored list.

- **Enters:** a position of 30 seconds or 3 % or more, or a watched episode with a released successor.
- **Leaves:** a finished movie, a series without a released successor, a hidden title.
- **Order:** by last activity. A newly released episode of a series that was caught up counts as activity on its release day. Titles untouched for 60 days move to the end (_start value_).
- **Hide** removes the title from this row only, with undo. It returns when the title is played again or a new episode is released. History and watched state do not change.
- **Bring back:** "Removed titles" lists what is hidden, in the menu of the row and at that row in the settings, which also helps when the row is gone. A press brings a title back to the place its last activity gives it, a second press removes it again. Bringing back changes neither history nor watched state.
- Season 0 is never offered as the next episode unless the last one watched was a special.

### Settings

One page with two sections: what belongs to the active profile, under its name, and "This device" with Downloads, Remote setup, Playback, Online services and About.

| Page             | Content                                                                                                                                            |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| Profile          | Name, avatar, PIN, theme, language                                                                                                                 |
| Playback         | Start first stream automatically (on by default), audio and subtitle languages in order of preference                                              |
| Subtitles        | Preset and size with preview; font, colours and position under "Advanced"                                                                          |
| Home             | Hero, order, names and visibility of the rows, removed titles, reset                                                                               |
| Add-ons          | Order, state, configure (only if the manifest says `configurable`; opens `/configure` in the browser; the add-on is asked anew on return), remove  |
| Connections      | Trakt and Simkl                                                                                                                                    |
| Remote setup     | The QR code of the [phone remote](#phone-remote-about-update) (TV and tablet in landscape only)                                                    |
| Downloads        | Storage used, what happens after watching (not on TV)                                                                                              |
| Playback, device | Match frame rate (on by default on a TV), tunneling                                                                                                |
| Online services  | What the device asks without an account: ratings, film series and similar titles from Trakt (only in a build with its client ID), IntroDB, AniSkip |
| Advanced         | Audio passthrough, clear caches                                                                                                                    |
| About            | Version, update, What's New, licences, attributions                                                                                                |

Theme and language each are a row with the current choice; a press opens a panel with all of them, at the chosen one. A press there applies it and closes the panel.

The panel for audio and subtitle languages lists the chosen languages with their numbers; a press moves or removes one, "Add language" adds one at the end. A switch whose effect nobody can guess has a short explanation below it. Everything applies at once.

### Trakt and Simkl

- Connect once with a code. The first connection explains in two sentences that history and My List are united in both directions. There are no modes, and nothing is deleted at that point.
- Both may be connected at the same time.
- Afterwards sync is invisible. The settings show the last run, waiting changes and rejected entries. A failure appears once as a message, not on every return.
- If a run would remove unusually much, the app stops and asks.
- How it works: [sync](data-architecture.md#sync).

### Downloads

- On every device with a touchscreen that is no TV, whatever its size. TV has no download entry; this is the one feature that depends on the device's form.
- Pick a stream, done. A season follows the `bingeGroup` of the first choice; episodes without a match are collected and asked about once.
- At most two at a time (_start value_), Wi-Fi only by default, resumable. When storage runs out the queue stops and says how much is missing.
- Without a connection the Library opens on Downloads. A downloaded title always plays the local file.
- After watching: ask (default), delete or keep.

### Phone remote, About, update

- **Phone remote** ([how it works](remote-control.md)): the TV shows a QR code, and the browser of any phone opens a page to set it up: add-ons, profiles and Home. The app delivers the page and its API itself, only while a page with the code is open or a phone is connected, and the app is in front. A code lets one phone in, expires after five minutes, and five wrong ones end the invitation. Both devices show the connection. The phone opens on the profiles page. That page adds profiles, changes name and avatar, and shows for each profile which of titles, streams and subtitles are still missing. The add-ons page installs add-ons and switches them on for each profile, with the same short guide to add-ons, folded away; a new add-on starts for nobody until somebody is switched on. A profile with a PIN asks for it before its name and avatar change. A new profile starts without add-ons and does not change who is watching; the phone never changes who is watching. On the TV the add-ons page shows the places for whoever is watching. Theme, language, PIN settings and deleting stay on the TV.
- An update asks once when the app opens: "Open settings" leads to it, "Later" asks again a day later. A dot on Settings stays until it is installed. It never appears over a film.
- **What's New** is a page under About: what each minor or major version brought, back to 1.0, without what this device or build does not offer. The newest version stands large at the top, the others follow as tiles. After the first installation and after an update that brought something, the dot on Settings leads there until somebody opens the page. A waiting update and a connection that needs the user come first. A patch brings no dot. There is no dialog. The texts are part of the app, so the page needs no request and is in every language.
- About carries the attribution Trakt requires, and links to help, source code and [privacy](../../PRIVACY.md). With a remote, each link has a button beside it that shows its QR code; without a browser the link itself does that, too. A report about a problem starts with the version, the device and the Android version, never with the name of the device or an add-on.

## Automatic rules

A wrong automatic decision is worse than a setting. Each rule therefore has a signal, a way back and an override.

| Decision          | Signal                                                                            | Fallback                                    | Override                  |
| ----------------- | --------------------------------------------------------------------------------- | ------------------------------------------- | ------------------------- |
| Watched           | Credits reached, if a chapter marks them and they start after 80 %                | 90 % of the runtime                         | Mark watched or unwatched |
| Live or on demand | Add-on, then engine                                                               | Unknown length: elapsed time, nothing saved | None needed               |
| Next stream       | [Starting a stream](#starting-a-stream)                                           | Stream list                                 | "Choose stream"           |
| Audio             | Choice in this series, then profile languages                                     | Default track of the file                   | Panel                     |
| Subtitles         | Choice in this series, then profile languages; forced subtitles for foreign parts | Off                                         | Panel                     |
| Engine            | Decoder error                                                                     | Next stream                                 | Advanced                  |
| Frame rate        | Rate of the file, only if switched on                                             | No change                                   | Setting                   |
| Home order        | Add-on order                                                                      | None needed                                 | Row menu                  |
| Library artwork   | Missing fields                                                                    | Title tile                                  | None needed               |

## Data, loading and sync

Described in [data-architecture.md](data-architecture.md), which is part of this blueprint and equally binding. In short:

- Screens read only from the database; requests write to it.
- `user.db` holds everything personal, `cache.db` can be deleted at any time. The library owns its names, artwork and episode data.
- The journal only gains entries. Watched state, next episode and Continue Watching are computed from it.
- One playback recorder writes positions and entries.
- Sync compares local, remote and last known remote state; changes wait in an outbox.
- The [request budget](data-architecture.md#request-budget) is a limit that tests check.

## Architecture

### Modules

There are five modules, see [AGENTS.md](../../AGENTS.md#modules). `:core:data` is divided into packages: `request`, `cache`, `source`, `library`, `playback`, `sync`, `download`, `profile`. Splitting further is justified only by measured build times.

- Screen → ViewModel → repository → database. Repositories expose `Flow`.
- A ViewModel holds one immutable state. Navigation events are callbacks.
- The playback session belongs to one object above the screen. It owns attempts, engine, position and reports, so the next episode and an engine change need no navigation.

### Source interface

```kotlin
interface ContentSource {
    val id: SourceId
    val capabilities: Set<Capability> // Catalog, Search, Meta, Streams, Subtitles

    suspend fun catalog(request: CatalogRequest): Page<TitlePreview>
    suspend fun meta(id: TitleRef): TitleMeta
    suspend fun streams(id: VideoRef): List<StreamOption>
    suspend fun subtitles(request: SubtitleRequest): List<SubtitleOption>
}
```

- `StremioSource` is the only implementation. Other kinds of sources and TMDB/TVDB would be further ones; nothing is prepared for them beyond this boundary.
- Features know titles, streams and capabilities, never manifests or add-on types.
- `SourceRegistry` provides the active sources of the profile in the user's order. All sources share one [request layer](data-architecture.md#request-layer).

### Tests

| Level             | Covers                                                                                               |
| ----------------- | ---------------------------------------------------------------------------------------------------- |
| Unit              | All automatic rules as tables of cases: watched, next episode, attempts, filters, merging, deletions |
| Data              | See [data architecture](data-architecture.md#tests)                                                  |
| Compose, headless | A focus test per screen: first target, return, late content                                          |
| App flows         | The real app at TV, tablet and phone size: main paths, request counts, screenshots of key pages      |
| Several add-ons   | Fixed line-ups of good, slow, failing and broken add-ons, see [test setup](../test-setup.md)         |
| Real services     | Dedicated Trakt and Simkl accounts, by hand, see [test setup](../test-setup.md)                      |
| Live              | TV and phone emulator per feature, playback on real devices                                          |

- Test tags are named by feature and purpose (`home-row-<id>`).
- Flows and screenshots run on the desktop target with the real wiring, Android-only code in Robolectric, and a short live check ends each feature.

### Performance on weak TVs

Reference is the Chromecast HD. First stored content within two seconds of a cold start, no visible stutter when holding Right in a row, no image larger than its card, no animation outside the drawing phase. These are targets for observation, not measured values.

### Language, access and messages

- All copy in 18 [languages](languages.md), in everyday words. Nothing is conveyed by colour alone; the font scale of the device is respected.
- A toast reports something that happened, with undo where possible. With a remote, "Undo" takes focus for as long as it is offered; any direction returns to the exact item on the page. Errors that need a decision stay on the screen.
- Logs never contain tokens, manifest URLs or stream URLs.
- The lines about streams also name no title, ID, file or add-on, because bug reports get posted in public. They say the kind of ID, the add-ons by their place on the Add-ons page, how many streams came and why one failed.
- The app ships no content and does not name or advertise sources. This also applies to screenshots and the store text.

## Open points

| Question                                                                                                             | Settled in                      |
| -------------------------------------------------------------------------------------------------------------------- | ------------------------------- |
| On which device do the controls react slowly with large files?                                                       | To be measured on weak TV boxes |
| Some services answer with a short notice clip instead of an error. Can the runtime reveal that without false alarms? | Open                            |

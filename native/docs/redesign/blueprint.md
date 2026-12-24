# Blueprint: DodoStream Next (M5)

How the app works and how it is built. Binding for the feature milestones until it is changed here. Reasons come from the [RN audit](rn-audit.md), the [API limits](api-limits.md) and the [product principles](../product-direction.md#product-principles). Numbers marked _start value_ are tuned in the owning feature.

## What has to get better first

The maintainer's daily annoyances are requirements. Each has an owner and an acceptance check.

| Annoyance                                                                                               | Cause in RN                                                                                                                                                                                                               | Rule in Next                                                   | Owner                    |
| ------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------- | ------------------------ |
| My List, History and the data behind them are weak                                                      | Poster grids without dates, search, filters or sorting; one history row does four jobs                                                                                                                                    | [Library](#library), [data architecture](data-architecture.md) | Data foundation, Library |
| Covers load late, the episode is missing until the title was opened once                                | Imports store a title and perhaps a poster, but no episodes. Cards fetch metadata only when the **name** is missing (`ContinueWatchingItem.tsx:27`, `HistoryCard.tsx:30`), so the gap stays until Details loads the title | [Complete cards](#complete-cards)                              | Data foundation, Library |
| The next stream is not tried                                                                            | Several attempts exist only for links that open another app. A playback error returns to the list with autoplay off (`play.tsx:61,88-99`)                                                                                 | [Starting a stream](#starting-a-stream)                        | Stream selection, Player |
| With large files the app feels slow, for example a delay between pressing pause and seeing the controls | Not measured. RN removes the controls when they hide and builds them anew on the next press; the buffer adds memory pressure. See [the code findings](#playing-large-files)                                               | Reaction time and playback have measured limits                | Player                   |
| Live TV shows odd times and ends up in Continue Watching with a meaningless bar                         | The player never asks whether a stream is live. Any reported length above zero is saved as progress (`VideoPlayerSession.tsx:558-562`)                                                                                    | [Live TV](#live-tv)                                            | Player, Home             |

## Navigation

- **Primary destinations:** Home, Search, Library, Settings. Rail on wide windows, tab bar on compact ones. The avatar opens the profiles and nothing else. Without a rail it scrolls away with Home and sits in the heading of Settings.
- **Routes:** Tabs → Details → Player. A channel starts from its card. Catalog grid, the pages of the settings and profile editing are pushed. Stream selection is a panel over its origin (sheet on compact windows), not a page.
- **Continue Watching starts playback directly.** Details opens from the "…" menu.
- **Leaving the player** returns to where playback started, with the same card focused.
- **Links:** `stremio://` installs an add-on after a confirmation. Other deep links are not part of the first version.

### Back

1. Close the topmost layer: menu, dialog, panel, player controls.
2. Go back one page.
3. On a tab: focus the navigation. On touch, return to Home first.
4. On the navigation, or on Home by touch: leave the app.

### Focus

- Every screen names its first target and restores the last one. If that item is gone, focus goes to its neighbour, never to the start of the page.
- Content that arrives late never moves the focused item. New entries go below it, or wait behind a "Show new" action.
- Left at the start of a row reaches the navigation; Right returns to the same card.
- Features use the helpers and components of the M3 kit and handle no keys. The player is the one exception; its key map lives in one place.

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
- Setup is two steps: name, then an add-on by URL. The add-on can be skipped; Home then offers it.
- Language follows the device. Sync, playback and Home need no setup.

### Profiles

- The picker appears only with several profiles or a PIN; the last one is preselected.
- PINs are stored as salted hashes with a growing delay after wrong attempts. The PIN keeps family members apart, it is not encryption, and the text says so.
- Deleting a profile deletes all its data, after a confirmation that names what is lost.

### Add-ons

- Installing is enough. Catalogs, streams, metadata and subtitles follow from the manifest.
- **Installed once for everybody, used per profile.** A new add-on is used by whoever adds it; the avatars of the others are one press away. A new profile chooses from the installed ones and starts with those of its creator. With a single profile there is only a switch.
- Visible: who uses it, order, configure, remove for everybody (with undo), and a health line ("Offline for 2 h").
- **One order counts everywhere and for every profile:** Home, streams, metadata and search.
- `stremio://`, `https://` and URLs with a query are accepted. An add-on is identified by its URL, so two configurations of the same add-on can coexist.
- Manifest URLs can contain personal keys. They never appear in logs, errors or the remote page.

### Home

- **Automatic order:** Continue Watching, My List, then catalogs in add-on order. A catalog with the same type and title set as an earlier one is left out until the user shows it.
- **Adjusting**, per profile: the "…" on a row title offers move up, move down, rename, hide. With a remote the same is in the menu of every card, under "Adjust row", because a "…" beside each title would cost a step on the way through the rows. The page "Home" of the settings lists all rows, including hidden ones, and the hero; "Edit Home" at the end of Home opens it too. "Reset" restores the automatic order, with undo.
  - Only what somebody changed is stored. A moved row keeps its place counted from the top; all others stay automatic around it, so a new catalog appears where its add-on puts it.
  - The changes to the rows of an add-on wait while it is switched off or not used by the profile, and end with its final removal. Another order of the add-ons moves only rows nobody has moved.
  - A hidden row is not loaded. Its repetitions stay hidden with it, or one of them would take its place.
  - Focus stays on its card while the row moves, and goes to the row that takes its place when it is hidden.
- **Hero:** items from the first two visible catalogs, Left and Right change them. It turns by itself every nine seconds (_start value_); every key and touch starts the nine seconds anew, and it waits while the focus is in the rows, the hero is scrolled away or a menu is open. The main action resumes the right episode.
- The focused card stays in the second place while its row has more cards. Up and Down bring every row to rest at the same height.
- Staying on a card shows more about the title and may start a trailer, see [the plan](../plan/feature-home.md#staying-on-a-card).
- Rows below the visible area load when they come close.

### Search and catalog

- Typing sends **no requests**. Suggestions come from recent searches, My List, History and stored catalogs.
- Submit asks each searchable catalog once, at most three at a time. A new search cancels the old one.
- Results appear as they arrive, grouped into movies and series, one entry per ID.
- Recent searches can be deleted one by one or all at once.
- The catalog grid pages by the add-on's page size and offers the genres the manifest lists.

### Details

- **One main action that is always right:** "Play", "Continue S2 E4 · 18 min left", "Play S2 E5", or "Out on 3 January" without playback.
- Seasons are chips. The page opens with the season somebody is in, also while its next episode is still to come, and with the first one if nothing or everything is watched. The next episode is in view.
- The description shows three lines. If there is more, pressing it opens the whole text.
- Order below: episodes, cast, trailers, "More like this".
- "Mark as watched" exists for an episode, a season and a series, covers released episodes only and leaves specials out. "Mark as unwatched" exists for the same three. Both can be undone.
- "More like this" loads when it is reached: Trakt first, then the add-on category `similar`. Without a result the row is absent.

### Stream selection

- Streams keep the add-ons' order and text. Add-ons are sections in the user's order; each section shows its own loading state, so a late add-on fills its own place.
- Filters: add-on, resolution, maximum size. They stay for the series. Streams without a readable value stay visible in their own group "Not specified".
- The remembered stream has the badge "Last used".

#### Starting a stream

This replaces RN's autoplay. It applies to continuing, the next episode, "Start first stream automatically" **and a stream picked by hand**.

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
- Links that open another app or website are never opened automatically.

### Player

- The control bar has play in the middle with ten seconds back and forward beside it. Subtitles and audio, each with a panel of its own, are at the left edge; episodes, next episode, streams and "…" (picture fit, statistics) at the right one. The focused button shows its name below it: "Play" or "Pause", and "-10s" and "+10s" with the seconds the next press jumps; with touch the names at the edges always show. Audio is there only if there is a choice.
- With hidden controls, OK only shows them, with the focus on play; the next press pauses. The media keys of a remote act at once.
- The controls show the time of day and when the film ends at the top right.
- **Chapters** divide the bar into segments; while seeking, the title of the segment is shown.
- "Skip intro" appears as a button when data exists and has focus on TV if the controls are hidden. It sits at the bottom edge and moves up with the controls. The data comes from the chapters of the file, or from IntroDB if somebody switched that on: off by default, because it learns the episode and the IP address. Nothing is skipped without a press.
- **Next episode:** at the credits the picture shrinks and the next episode starts after a countdown that can be cancelled. Without a credits mark the offer appears 30 seconds before the end (_start value_). The session stays in the player.
- **Remembered per series:** audio language, subtitle language or "off", subtitle delay, picture fit.
- **Automatic engine change** only for decoder errors, never for network errors.
- Subtitle add-ons receive `videoHash`, `videoSize` and `filename`. Results appear as they arrive.
- Position and History are written by the [playback recorder](data-architecture.md#how-it-is-written).

#### Playing large files

The maintainer's complaint is mainly about **reaction**: with large files the controls appear late after pressing pause. RN's behaviour on real devices was **not measured**. The code shows candidates for both sides.

Slow reaction:

- Hidden controls do not exist: `PlayerControls.tsx:929` returns only an empty area, so the first press has to build the whole bar while the device is busy with the video.
- Every progress event, four a second, updates the state of the whole player screen (`VideoPlayerSession.tsx:549`).
- That large files make this worse because loading and memory clean-up compete with the interface is likely, but an assumption.

Buffer, in the player fork:

- Video data in memory is capped at 30 % of the app heap, but after a stall playback needs ten seconds of buffer (`RNVideoPlayer.tsx:266-273`). With a 192 MB heap the cap is about 60 MB, which holds ten seconds only up to roughly 48 Mbit/s. Above that the condition cannot be met.
- The memory reserve is always zero: `(long) minBufferMemoryReservePercent * maxMemory()` rounds 0.2 down before multiplying (`ReactExoplayerView.java:644`).

Rules for Next:

1. **The controls answer at once, whatever is playing.** Pause goes straight to the engine and does not wait for the interface. The control bar is prepared once after playback starts and afterwards only shown and hidden while drawing. A slow image, subtitle list or episode list never delays it.
2. **The buffer is limited by bytes**, derived from the memory the device grants, and playback starts as soon as either the time or the byte goal is reached. Media3's defaults behave like this; deviations need a measurement.
3. Video goes to a `SurfaceView`. The position updates only the bar and the time, never the screen around it.
4. During playback the app frees its image memory cache and pauses metadata filling, sync downloads and artwork loading.
5. Loading, unpacking and saving never run on the interface thread. Hardware decoding first. Software decoding of 4K is not attempted on devices that cannot keep up; the next stream is tried instead.
6. The statistics view shows slow frames of the interface, bitrate, buffer in seconds and bytes, dropped frames, decoder and stalls, so a complaint can be turned into numbers.

**Check:** a fixed set of files (1080p at about 10 and 40 Mbit/s, 4K HEVC at about 60 and 80 Mbit/s) on the maintainer's device and the Chromecast HD where it supports the format. **Reaction is measured during the largest file:** from key press to paused picture and to visible controls at most 100 ms each, the same as with a small file. Playback targets: first picture within three seconds after the server answers, no stall while the connection delivers 1.5 times the bitrate, less than 1 % dropped frames.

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
- **Channels on Home:** a row "Recent channels" replaces the wrong entries in Continue Watching. It exists only after a channel was watched and can be hidden like any row.
- Channel cards are square with the logo. "Now" and "Next" come later, together with the programme guide, see the [roadmap](../roadmap.md#later): then card and player show the progress **of the programme**, computed from its start and end times.
- Channels can be in My List.
- An add-on that lists films under type `tv` gets the bar for the fixed length, but nothing is saved for it.

### Library

Three tabs: **My List**, **History**, **Downloads** (compact and medium windows only). Continue Watching lives on Home.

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

- **Enters:** a position of more than two minutes or 3 %, or a watched episode with a released successor.
- **Leaves:** a finished movie, a series without a released successor, a hidden title.
- **Order:** by last activity. A newly released episode of a series that was caught up counts as activity on its release day. Titles untouched for 60 days move to the end (_start value_).
- **Hide** removes the title from this row only, with undo. It returns when the title is played again or a new episode is released. History and watched state do not change.
- **Bring back:** "Removed titles" lists what is hidden, in the menu of the row and at that row in the settings, which also helps when the row is gone. A press brings a title back to the place its last activity gives it, a second press removes it again. Bringing back changes neither history nor watched state.
- Season 0 is never offered as the next episode unless the last one watched was a special.

### Settings

| Page        | Content                                                                                                                                           |
| ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Profile     | Name, avatar, PIN, theme, language                                                                                                                |
| Playback    | Start first stream automatically, audio and subtitle languages in order of preference, match frame rate, tunneling, IntroDB                       |
| Subtitles   | Preset and size with preview; font, colours and position under "Advanced"                                                                         |
| Home        | Hero, order, names and visibility of the rows, removed titles, reset                                                                              |
| Add-ons     | Order, state, configure (only if the manifest says `configurable`; opens `/configure` in the browser; the add-on is asked anew on return), remove |
| Connections | Trakt, Simkl, phone remote                                                                                                                        |
| Downloads   | Storage used, what happens after watching (compact and medium windows only)                                                                       |
| Advanced    | Audio passthrough, clear caches                                                                                                                   |
| About       | Version, update, What's New, licences, attributions                                                                                               |

The language panel lists the chosen languages with their numbers; a press moves or removes one, "Add language" adds one at the end. A switch whose effect nobody can guess has a short explanation below it. Everything applies at once. The verdict for each RN setting is in the [settings inventory](rn-audit.md#settings-inventory).

### Trakt and Simkl

- Connect once with a code. The first connection explains in two sentences that history and My List are united in both directions. There are no modes, and nothing is deleted at that point.
- Both may be connected at the same time.
- Afterwards sync is invisible. The settings show the last run, waiting changes and rejected entries. A failure appears once as a message, not on every return.
- If a run would remove unusually much, the app stops and asks.
- How it works: [sync](data-architecture.md#sync).

### Downloads

- On compact and medium touch windows. TV has no download entry; this is the one feature that depends on the device's form.
- Pick a stream, done. A season follows the `bingeGroup` of the first choice; episodes without a match are collected and asked about once.
- At most two at a time (_start value_), Wi-Fi only by default, resumable. When storage runs out the queue stops and says how much is missing.
- Without a connection the Library opens on Downloads. A downloaded title always plays the local file.
- After watching: ask (default), delete or keep.

### Phone remote, What's New, About

- The remote runs only while it is switched on. Each pairing creates a new secret, expires, and blocks after five wrong attempts. First version: manage add-ons and type text.
- What's New is a mark, not a dialog. A new installation shows no old entries.
- An update asks once when the app opens (maintainer, 2026-12-24): "Open settings" leads to it, "Later" asks again a day later. A dot on Settings stays until it is installed. It never appears over a film.
- About carries the attributions Trakt and Simkl require.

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

Designed from scratch in [data-architecture.md](data-architecture.md), which is part of this blueprint and equally binding. In short:

- Screens read only from the database; requests write to it.
- `user.db` holds everything personal, `cache.db` can be deleted at any time. The library owns its names, artwork and episode data.
- The journal only gains entries. Watched state, next episode and Continue Watching are computed from it.
- One playback recorder writes positions and entries.
- Sync compares local, remote and last known remote state; changes wait in an outbox.
- The [request budget](data-architecture.md#request-budget) is a limit that tests check.

## Architecture

### Modules

The five modules stay. `:core:data` is divided into packages: `request`, `cache`, `source`, `library`, `playback`, `sync`, `download`, `profile`. Splitting further is justified only by measured build times.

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

### What happens to the validation code

| Code                | Decision                                                                                                                               |
| ------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| `StremioClient`     | Keep. Accept more URLs, add cancellation and limits for the whole answer.                                                              |
| `StremioRepository` | Replace by `StremioSource` and repositories per topic. `streams()` returns only when all add-ons are done; it must deliver per add-on. |
| `KeyedCache`        | Replace by the request layer and `cache.db`. Cancelling its first caller also cancels everyone waiting.                                |
| `AddonsRepository`  | Replace; it is global and identifies add-ons by manifest ID.                                                                           |
| `PlayerEngine`      | Extend with tracks, chapters, errors by kind, statistics. `Media3PlayerEngine` must send `headers`, which it ignores today.            |
| M2 screens          | Remove one by one with their feature.                                                                                                  |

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

- RN tests are a source of cases, not a goal. Test tags are named by feature and purpose (`home-row-<id>`), without RN names.
- No Maestro. Flows and screenshots run on the desktop target with the real wiring, Android-only code in Robolectric, and a short live check ends each feature.

### Performance on weak TVs

Reference is the Chromecast HD. First stored content within two seconds of a cold start, no visible stutter when holding Right in a row, no image larger than its card, no animation outside the drawing phase. These are targets for observation, not measured values.

### Language, access and messages

- All copy in English, German and Portuguese, in everyday words. Nothing is conveyed by colour alone; the font scale of the device is respected.
- A toast reports something that happened, with undo where possible. With a remote, "Undo" takes focus for as long as it is offered; any direction returns to the exact item on the page. Errors that need a decision stay on the screen.
- Logs never contain tokens, manifest URLs or stream URLs.
- The app ships no content and does not name or advertise sources. This also applies to screenshots and the store text.

## Keep, change, drop

| Area            | Keep                            | Change                                                         | Drop                                                              |
| --------------- | ------------------------------- | -------------------------------------------------------------- | ----------------------------------------------------------------- |
| Shell           | Rail and tab bar, Back order    | Stored content first                                           | Global focus handles, start animation as a gate                   |
| Setup, profiles | Profiles, PIN, avatars          | Two steps, PIN as hash                                         | Seven of nine setup screens                                       |
| Add-ons         | Order, on or off                | Identity by URL, health                                        | Three of four switches                                            |
| Home            | Hero, rows                      | Own rows, navigable hero                                       | Page spinner, hero settings                                       |
| Search          | On submit                       | Results as they arrive, local suggestions                      | Groups by catalog                                                 |
| Details         | Contents                        | One right action, unwatched                                    | Marking unreleased episodes                                       |
| Streams         | Add-on order, last stream       | Attempts, `bingeGroup`, headers, filters                       | Separate page, waiting for all                                    |
| Player          | Layout, two engines, statistics | Chapters, next episode, buffer                                 | Decoder switches                                                  |
| Library         | My List                         | Journal, timeline, own Continue Watching logic                 | One row for four jobs                                             |
| Data and sync   | Code login, activity check      | Everything else, see [data architecture](data-architecture.md) | Query cache as truth, modes, wiping local data, invented progress |
| Remote          | Local page                      | New secret per pairing                                         | Fixed PIN                                                         |

## Open points

| Question                                                                                                             | Settled in                                              |
| -------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------- |
| On which device do the controls react slowly with large files?                                                       | waipu box and Chromecast with Google TV; to be measured |
| Some services answer with a short notice clip instead of an error. Can the runtime reveal that without false alarms? | Player                                                  |
| How long does Trakt keep saved positions, and what are the limits of free accounts?                                  | Trakt                                                   |
| Full terms of Simkl and Trakt                                                                                        | Before the first public release                         |

# Data architecture: loading, storing, caching, history and sync (M5)

A new design, not a cleaned-up RN data layer. Nothing in RN's schema, query cache, stores or sync code is a starting point; RN only supplies the list of failures this design has to rule out. Screens and rules are in the [blueprint](blueprint.md), external facts in [api-limits.md](api-limits.md). Values marked _start value_ are tuned in the owning feature.

## Why start over

RN keeps the same information in several places that do not know each other: a query cache in memory, a metadata cache in SQLite, stores in AsyncStorage and one history table for everything. The daily annoyances come from the seams.

| Failure in RN                                              | Cause                                                                                    | What rules it out here                             |
| ---------------------------------------------------------- | ---------------------------------------------------------------------------------------- | -------------------------------------------------- |
| Covers and episode labels missing until Details was opened | Personal lists borrow their display data from a disposable cache that only Details fills | The library owns its display data                  |
| Library wrong after hiding, importing or opening a stream  | One row is viewing record, position, stream memory and list state                        | One table per fact                                 |
| Repeat viewings lost                                       | The row is overwritten                                                                   | The journal only gains entries                     |
| Live channels with a progress bar                          | Every playback is treated as a file with a length                                        | Live has no position, and the database refuses one |
| Invented progress of 100 of 100 seconds after an import    | A service's "watched" is squeezed into a progress row                                    | "Watched" is a journal entry, not a position       |
| Service deletes too much or too little                     | Local state is compared directly with the remote list                                    | Comparison with the last known remote state        |
| Page waits for the slowest answer                          | Screens wait for requests                                                                | Screens read the database only                     |
| Status stuck on "syncing"                                  | Sync state lives in the UI                                                               | Sync is a job with stored state                    |

## Five rules

1. **Screens read from the database, never from the network.** A request writes, the screen follows.
2. **Personal data and cache are two separate databases.** The cache can be deleted at any moment without anything personal changing, including covers and episode names in the library.
3. **Every fact has one place.** Anything that can be computed is not stored.
4. **What the user did and what has to be reported are written in one transaction.** There is no state in which one exists without the other.
5. **The app works completely without services.** Trakt and Simkl are mirrors, never the source.

```text
Add-ons ──► request layer ──► cache.db ──────┐
                                             ├──► repositories ──► screens
Player, user actions ──► user.db ────────────┘
                            │  ▲
                            ▼  │
                         sync engine ◄──► Trakt, Simkl
```

## Storage

| Place                   | Content                                                                         | On loss                | Schema change          |
| ----------------------- | ------------------------------------------------------------------------------- | ---------------------- | ---------------------- |
| `user.db`               | Profiles, settings, add-ons, library, journal, positions, sync state, downloads | Serious                | Tested migration       |
| `cache.db`              | Answers from add-ons, skip data                                                 | Harmless, loads again  | Delete and create anew |
| Small settings file     | Active profile and theme, for the first frame only                              | Falls back to defaults | Defaults               |
| Artwork cache, catalogs | Up to 250 MB (_start value_)                                                    | Harmless               | –                      |
| Artwork cache, library  | Up to 100 MB (_start value_), never displaced by browsing                       | Harmless               | –                      |
| Memory                  | Stream lists, decoded pages, open requests                                      | Harmless               | –                      |

- **SQLDelight** for both databases. Settings sit in `user.db` too, so deleting a profile is one transaction and there is no second kind of storage to keep consistent.
- Both use write-ahead logging. `user.db` flushes every transaction to disk, because TVs are switched off at the plug. `cache.db` does not.
- Stream lists are not written to disk: links expire and can contain personal keys. Only the stream that played is remembered.
- Service tokens are encrypted with an Android keystore key and excluded from backups.

### `user.db`

| Table                                 | Content                                                           | Key                        |
| ------------------------------------- | ----------------------------------------------------------------- | -------------------------- |
| `profile`, `profile_setting`          | Name, avatar, PIN hash; typed settings                            | `id`; profile + name       |
| `addon`, `profile_addon`              | URL, manifest, health; one shared order, use per profile          | `id`; profile + add-on     |
| `title`                               | Type, name, year, artwork, the ID the add-ons use                 | `id`                       |
| `title_alias`                         | Other IDs of the same title: IMDb, TMDB, TVDB, Trakt, Simkl       | source + value             |
| `episode`                             | Video ID, season, number, name, release date, image, runtime      | title + video ID           |
| `play`                                | The journal                                                       | `id`                       |
| `position`                            | Where playback stopped, runtime, time of change                   | profile + title + video ID |
| `stream_choice`                       | The stream that played, its `bingeGroup`, add-on, end of validity | profile + title + video ID |
| `series_choice`                       | Languages, subtitle delay, picture fit, filters                   | profile + title            |
| `list`, `list_item`                   | My List; several lists possible later                             | `id`; list + title         |
| `cw_hidden`                           | When a title was hidden from Continue Watching                    | profile + title            |
| `channel_visit`                       | Live channel and time of the last visit; no position              | profile + title            |
| `home_row`                            | Only rows the user changed                                        | profile + row              |
| `recent_search`                       | Text, time                                                        | profile + text             |
| `outbox`, `remote_item`, `sync_state` | See [Sync](#sync)                                                 |                            |
| `download`                            | Source, file, state, bytes                                        | `id`                       |

`title` and `episode` hold **only titles the library knows**: those with an entry in a list, the journal, the positions or the downloads. They are written when a title enters the library and refreshed later. Catalog titles stay in the cache.

### `cache.db`

One table: source, kind, request, body, received, fresh until, usable until, size. Answers are stored as they came and not split into columns, because nothing queries inside them. Limit 100 MB (_start value_); the longest unused entries go first.

### Titles and their IDs

- A title has an internal number. The ID an add-on uses is kept unchanged, since requests need it.
- Two IDs belong to one title **only if one answer names both**. Never because names match. Exception: anime IDs and show IDs never merge, see [anime.md](anime.md#rules).
- When a link turns up later, both titles are merged in one transaction: entries move, duplicates collapse by the [matching rule](#matching).

## Loading

### From request to screen

A screen asks a repository and receives a stream of values: stored data first, updates when they arrive.

| State of the entry | Shown                          | Request                      |
| ------------------ | ------------------------------ | ---------------------------- |
| Fresh              | At once                        | None                         |
| Stale but usable   | At once                        | Quietly in the background    |
| Too old or missing | Skeleton                       | Yes                          |
| Request fails      | Last usable entry, with a hint | Later, with growing distance |

Times come from the add-on (`cacheMaxAge`, `staleRevalidate`, `staleError`) within our bounds:

| Kind                                 | Fresh without a hint            | Bounds             | Usable on errors |
| ------------------------------------ | ------------------------------- | ------------------ | ---------------- |
| Catalog page                         | 1 hour                          | 5 minutes to 1 day | 7 days           |
| Metadata, running series             | 12 hours                        | 1 hour to 7 days   | 30 days          |
| Metadata, movies and finished series | 7 days                          | 1 hour to 30 days  | 90 days          |
| Search                               | 15 minutes                      | 1 minute to 1 hour | –                |
| Streams, memory only                 | 5 minutes                       | 0 to 1 hour        | –                |
| Skip data                            | 30 days, "nothing found" 3 days | –                  | –                |
| Channel programme                    | 5 minutes                       | 1 minute to 1 hour | 1 day            |

An update that arrives while the user is in a row changes entries in place and appends new ones; the order changes only when the screen is opened again.

### Request layer

One place for all sources.

- **Importance:** playback, then what the user just opened, then visible, then nearby, then background. Something more important overtakes in the queue.
- **During playback** nearby and background requests rest.
- **The same request runs once.** It is cancelled only when nobody waits for it any more. This replaces `KeyedCache`, where cancelling the first caller also cancels the others.
- At most four at a time per host and eight in total (_start values_); each has a limit for the complete answer.
- 429 and 503: `Retry-After`, else 1, 2, 4 seconds with jitter, three tries at most. Other 4xx are not repeated.
- After three failures in a row an add-on rests for five minutes and is shown as not reachable.

### Request budget

| Moment                    | Requests at most                                                      |
| ------------------------- | --------------------------------------------------------------------- |
| Start with stored content | None before the first picture, then one per visible row that is stale |
| Scrolling Home            | One per row that comes close                                          |
| Typing a search           | None                                                                  |
| Submitting a search       | One per searchable catalog, three at a time                           |
| Details                   | One per metadata add-on                                               |
| Stream list               | One per stream add-on                                                 |
| Continue Watching         | None if the remembered link is still valid                            |
| Next episode              | One per stream add-on, at the credits                                 |
| New episodes              | One per running series in the library and day                         |
| Sync without changes      | One per service                                                       |

### Library data is complete

- A title enters the library with everything known at that moment: from Details completely, from a catalog card with name and poster, from an import with name, year and alias.
- **Season and number are part of the journal entry**, so the label "S2 E4" never waits for metadata.
- `title` records which fields are missing. Missing **fields** put it on the filling list, not a missing name.
- Filling runs as a background request: visible cards first, then Continue Watching, My List and recent History. Two at a time, 200 titles a day (_start values_). Failures are repeated after an hour, then after a day.
- Running series are refreshed once a day, which also finds new episodes.
- **Merging:** the first add-on in the user's order wins per field, the next fills gaps. Episodes come from one source as a whole, since numbering differs. When the add-ons of a profile or their order change, its titles are merged anew, from stored answers where those are fresh.

## History

### What an entry is

`play`: ID created on the device, profile, title, video ID, season, number, **when**, **how sure the time is**, **origin**, session, removed at.

| Time    | Meaning                                                                         | In the timeline       |
| ------- | ------------------------------------------------------------------------------- | --------------------- |
| Exact   | Watched here, or reported with its own time by a service                        | Yes                   |
| Bulk    | Several episodes with the same time, from a bulk mark or filled in by a service | No, counts as watched |
| Unknown | Marked by hand, or the service's placeholder date                               | No, counts as watched |

Without this distinction an import would flood the timeline: Simkl fills in episode rows of completed series and stamps them with one time. Three or more episodes of a series with an identical time count as bulk (_start value_).

- Origin: played here, marked by hand, Trakt, Simkl.
- Entries are never changed. Removing sets "removed at"; undo clears it. After 90 days removed entries are deleted, once every connected service has confirmed the removal.

### How it is written

A single **playback recorder** receives the events of the player. Nothing else writes positions or entries for playback.

It starts only when the [kind of playback](blueprint.md#live-tv) is known. The table applies to on-demand playback. Live writes one `channel_visit`, unknown length only the stream choice. The database refuses a position without a fixed length, so a wrong bar cannot be stored even by mistake.

| Event                             | In one transaction                                         |
| --------------------------------- | ---------------------------------------------------------- |
| First picture                     | Remember the stream; report "start"                        |
| Every 10 seconds, pause, seek     | Save the position                                          |
| Pause                             | Also report "pause"                                        |
| Watched mark reached              | One `play`, delete the position, un-hide the title         |
| Leaving, background, next episode | Save the position if not watched; report "stop" or "pause" |

- **One entry per session and episode**, enforced by a unique key. Seeking across the mark twice does not count twice.
- If the app dies, the position is at most ten seconds old. At the next start an open session is closed with the last known position.
- Attempts that never showed a picture leave no trace.
- Less than two minutes and 3 % leaves no position.
- Opening another app writes nothing. When the user returns, the app offers "Mark as watched?".

### What is computed

| Question           | Answer                                                                                                                                                              |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Watched?           | A `play` that is not removed exists                                                                                                                                 |
| Watched how often? | Number of such entries                                                                                                                                              |
| Continue at?       | `position`                                                                                                                                                          |
| Next episode       | Normally the first released, unwatched episode after the last one played. If the last one was a repeat, simply the following one, so watching a series again works. |
| Continue Watching  | Titles with a position or a next episode, minus hidden ones                                                                                                         |
| History            | Exact entries by day                                                                                                                                                |

"Mark as unwatched" removes all entries of the episode and its position. "Remove from History" removes a single one.

**Check:** with 20,000 entries and 1,000 titles, Continue Watching and the first page of History answer within 50 ms on the Chromecast HD (target). Only if that fails is a computed result stored.

## Sync

### Idea

For each service the app remembers **what the service had last time** (`remote_item`). Three states can then be compared: local, remote now, remote before. Only this shows whether something is new on one side or was deleted on the other.

| Before  | Remote now | Local   | Meaning             | Action                                    |
| ------- | ---------- | ------- | ------------------- | ----------------------------------------- |
| –       | present    | missing | New remotely        | Add locally                               |
| –       | present    | present | Known on both sides | Link                                      |
| present | missing    | present | Deleted remotely    | Remove locally, unless changed here since |
| present | present    | removed | Deleted here        | Remove remotely                           |
| –       | missing    | present | New here            | Send                                      |

### One run

1. Read the activity times and keep them in memory. Nothing changed and the outbox is empty: done, one request.
2. Fetch the areas that changed.
3. Compare, apply locally, update `remote_item` and the saved activity times **in one transaction**. If a fetch failed, the times are not saved, and the next run repeats the area.
4. Send the outbox in batches.

For Trakt the mark of a title is its number of plays, its last viewing and its `last_updated_at`. Deleting a single play moves the activity time too; the full comparison once a week is a safety net.

Reading activity times **before** fetching matters: a change during the fetch is then found by the next run.

|                        | Trakt                                                                                                | Simkl                                                                                             |
| ---------------------- | ---------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------- |
| First run              | Complete history with entry IDs, My List                                                             | One complete fetch per type, in sequence                                                          |
| Changes                | Compare the watched overview per title, then fetch the history only of titles that differ            | `date_from` exactly as Simkl told it |
| Why not simply "since" | The history filter works on the viewing date, so entries added later for an old date would be missed | Works on the time of change                                                                       |
| Deletions              | Result of the same comparison                                                                        | Fetch the ID list when `removed_from_list` moves; there is no list of deletions                   |
| Repeat viewings        | Only VIP; otherwise they stay local, without an error                                                | Only PRO and VIP; otherwise they stay local, without an error                                     |

### Sending

- The outbox holds intentions ("play X exists", "X is not in My List"), not requests. Opposite intentions cancel out before sending.
- **Playback events** have their own short path. "Start" and "pause" are only a sign of life and dropped when they are outdated.
- **A viewing reaches a service only from the journal**, after playback. A `stop` above 80 % would create a second entry beside it, and its answer may be lost, so the app never sends one that counts. A pause above 79 % is not sent either.
- **Unclear result**, such as a lost connection after sending: before repeating, the app looks up whether the entry arrived. On a free account a repeated entry would overwrite the first one, with VIP it would double it. At Simkl the activity times answer that: the app fetches only if they moved, and if nothing moved the write did not arrive.
- **Removing comes before adding** at Trakt, or a title that was unmarked and watched again would lose the new viewing too.
- **One entry there, several viewings here** (repeats on a free account): if the linked viewing is removed, the entry passes on to one that remains. Only the last one takes it along.
- If an entry was sent but not seen before it is gone again, nobody can tell a deletion from a lost answer. The viewing stays here and the entry is not sent again.
- If the time of an entry is changed at the website, the app does not take that for a new viewing.
- One write queue per service with its limits: one write a second for both, and Simkl's 20-second lock per user.
- Entries a service permanently rejects are marked, shown in the connection's settings and not repeated.

- **Simkl keeps one entry per title.** Removing the whole title takes its status and all viewings along, so the app removes a film that way only if it is not planned there, and episodes only one by one. Before leaving or entering My List it looks at the entry: a change that would destroy a status or a viewing is dropped as needless. Therefore a run sends one kind of change to Simkl, looks, and sends the next.

### Matching

A remote entry and a local one are the same viewing if the episode is the same and

- the remote ID is already linked, or
- both have an exact time less than six hours apart (_start value_), or
- one of the times is bulk or unknown.

Without this rule a viewing sent to Trakt would come back as a second one, and two connected services would multiply each other's entries.

### Two services

Both mirror the journal. An entry from Trakt goes to Simkl and the other way round, but never back to its origin. If the services contradict each other, a deletion counts only if the entry was not created again elsewhere afterwards.

An entry that was removed here and is back at one service is shown again, but not passed on to the other. Otherwise two devices with two services can play ping-pong for ever: one device brings back at the first service what the other has just removed at the second. The random sequences found this. The price: such an entry can stay at one service only, until it is watched again.

### My List

- Trakt: watchlist. Simkl: "plan to watch" only. "Watching" and "on hold" are not My List; RN mixed them.
- Adding a title never overwrites another Simkl status, since a status change is visible in every connected app.
- If a title disappears from the remote list **after it was watched**, that counts as tidying by the service, not as a wish of the user. It stays in My List.
- "Hide" in Continue Watching stays local.

### Safety

- **First connection:** both sides are united, nothing is deleted anywhere.
- **Other account:** the saved remote state is discarded, then as for a first connection.
- **Brake:** if a run would remove more than 20 entries and more than 10 % of the library, it stops and asks (_start values_). An empty answer can never empty the library.
- **Disconnecting:** the journal stays. Only links, tokens and the outbox of that service go.
- Runs are jobs with stored state: waiting, running, done, failed with a reason. A run interrupted by the app closing starts again and arrives at the same result.
- Triggers: start, return and pull to refresh, at most every 20 minutes, plus own changes. No timers, nothing during playback except the playback events.

## Tests

| Subject           | Method                                                                                                                |
| ----------------- | --------------------------------------------------------------------------------------------------------------------- |
| Journal and rules | Tables of cases without a database                                                                                    |
| Recorder          | Simulated player; app death after every single step                                                                   |
| Live              | Fixed length, live with and without a window, unknown length: what is shown and what is saved                         |
| Sync comparison   | Random sequences of changes on three sides: both ends must agree, nothing appears twice, a second run changes nothing |
| Services          | Recorded answers, including incomplete, empty, 429 and lost connection                                                |
| Cache             | Virtual clock: fresh, stale, failed, limit reached                                                                    |
| Requests          | Slow and failing fixture add-ons; count requests against the budget                                                   |
| Volume            | 20,000 entries, 1,000 titles on real SQLite                                                                           |
| Migrations        | Every schema version from the first release on                                                                        |

## Decisions and their price

| Decision                     | Gain                                                          | Price                                             |
| ---------------------------- | ------------------------------------------------------------- | ------------------------------------------------- |
| Two databases                | The cache can be thrown away, the library never depends on it | A name can exist twice; no joins across both      |
| Journal without overwriting  | Repeats, dates, clean sync                                    | More rows; tested with 20,000                     |
| Computing instead of storing | No contradictions                                             | Queries must stay fast                            |
| Remembering the remote state | Reliable deletions                                            | One more table per service                        |
| Raw answers in the cache     | Little code, tolerant of unusual add-ons                      | No queries inside                                 |
| No RN data import            | Free design                                                   | New users of Next start empty or with Trakt/Simkl |

## Not settled

| Question                                                    | When            |
| ----------------------------------------------------------- | --------------- |
| Do start values for limits and sizes fit the Chromecast HD? | Data foundation |

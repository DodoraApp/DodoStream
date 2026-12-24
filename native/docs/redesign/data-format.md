# Data format

**Status:** approved by the maintainer on 2026-12-22, with the decisions in section 6.

## 0. Summary and evidence

**Main choices**

- Android's own SQLite is used, so all SQL stays within SQLite 3.18 (minSdk 26).
- A title belongs to **one profile**.
- An episode is identified by a computed `episode_key` (`s2e4`), not by the add-on's video ID.
- The journal has one time column plus a column for how sure that time is.
- "Missing" means NULL, plus one due date per title. No list of missing fields is stored.
- No new Gradle module.

**What I ran.** I executed the schema in section 1 in memory with Python's SQLite 3.53.4 on an M1 Pro.

- Added afterwards, with the anime research: `episode_ref`, its query and rules.
- After that run I only renamed `list` to `user_list`, `list_item` to `user_list_item`, and `recent_search.text` to `query`.
- Tested: every refusal listed in 1.4, a simplified title merge (no matching rule), disconnecting a service, and deleting a profile.
- The next-episode query matched an independent calculation for 300 of 300 random series, including repeats, specials, bulk times and unreleased episodes.

**Since slice 1** the schema is compiled by SQLDelight and used on desktop and Robolectric.

**What I did not run**

- The queries of section 2 in SQLDelight.
- Anything on SQLite 3.18 or on a Chromecast.

## 1. Schema

### 1.1 Conventions

| Topic            | Rule                                                                                                                                                                                                    |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Row IDs          | `INTEGER PRIMARY KEY AUTOINCREMENT`, wrapped as `ProfileId`, `TitleId`, `PlayId`, `AddonId`. Numbers are never reused, so an old route or an old profile in `start.json` cannot point to something new. |
| Time             | Epoch milliseconds, UTC, columns end in `_at` or `_until`. Lengths end in `_ms`. Days are computed in Kotlin with the current time zone, never stored.                                                  |
| Enums            | Text with CHECK where only our code defines the values. The text comes from an explicit `key`, not the Kotlin enum name. The add-on's `type` is free text; `kind` is ours.                              |
| Flags            | 0/1 with CHECK                                                                                                                                                                                          |
| `episode_key`    | `''` = the title itself (movie, channel). `s2e4` = season and number known. `v:<videoId>` = numbers missing, or a second video with the same numbers. Never NULL, so composite keys really are unique.  |
| Request ID       | Episode: `episode.video_id`. Movie or channel: `default_video_id`, else `content_id`.                                                                                                                   |
| `play.played_at` | Exact: time of viewing. Bulk: the service's time. Unknown: time of marking when marked by hand, `0` when imported. The interface never shows an unknown or bulk time.                                   |
| Removed          | Only `play` has `removed_at`. List entries, positions and hiding are deleted; undo keeps the old row in memory. "Removed here" for My List is visible because `remote_item` still exists.               |
| Per profile      | Everything except `addon` and `device_setting`                                                                                                                                                          |

**Why `episode_key`:** a Trakt or Simkl import knows season and number but no Stremio video ID. Video IDs also change when another add-on supplies the episodes. Keyed by video ID, watched states would be lost.

**Why titles per profile:** names and artwork follow "the first add-on in the user's order", and each profile uses its own add-ons. A shared title would switch language between two profiles. It also makes "nothing of a deleted profile remains" a plain cascade.

### 1.2 `user.db`

```sql
CREATE TABLE profile(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  avatar TEXT NOT NULL,
  sort_order INTEGER NOT NULL,
  pin_hash BLOB, pin_salt BLOB,
  pin_failures INTEGER NOT NULL DEFAULT 0,
  pin_locked_until INTEGER,
  created_at INTEGER NOT NULL,
  last_used_at INTEGER NOT NULL,
  CHECK((pin_hash IS NULL)=(pin_salt IS NULL))
);
CREATE TABLE profile_setting(
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  name TEXT NOT NULL, value TEXT NOT NULL,
  PRIMARY KEY(profile_id,name)
) WITHOUT ROWID;
-- Hardware facts (engine, tunneling, passthrough, frame rate): same for every profile.
CREATE TABLE device_setting(name TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID;

CREATE TABLE addon(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  url TEXT NOT NULL UNIQUE,              -- identity; may hold a personal key, never logged
  manifest TEXT NOT NULL,                -- raw JSON
  manifest_at INTEGER NOT NULL,
  last_ok_at INTEGER, failing_since INTEGER,
  installed_at INTEGER NOT NULL
);
CREATE TABLE profile_addon(
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  addon_id INTEGER NOT NULL REFERENCES addon(id) ON DELETE CASCADE,
  sort_order INTEGER NOT NULL,
  enabled INTEGER NOT NULL DEFAULT 1 CHECK(enabled IN(0,1)),
  PRIMARY KEY(profile_id,addon_id)
) WITHOUT ROWID;
CREATE INDEX profile_addon_addon ON profile_addon(addon_id);

CREATE TABLE title(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK(kind IN('movie','series','channel')),
  type TEXT NOT NULL,                    -- unchanged add-on type, for requests
  content_id TEXT NOT NULL,              -- unchanged add-on ID, for requests
  default_video_id TEXT,
  name TEXT NOT NULL,
  search_name TEXT NOT NULL,             -- lower case, without accents
  year INTEGER, released_at INTEGER,
  runtime_ms INTEGER CHECK(runtime_ms>0),
  ended INTEGER CHECK(ended IN(0,1)),    -- NULL = unknown
  poster TEXT, poster_shape TEXT, background TEXT, logo TEXT,
  episode_addon_id INTEGER REFERENCES addon(id) ON DELETE SET NULL,
  refresh_at INTEGER NOT NULL,           -- due; 0 = at once
  tried_at INTEGER,
  failures INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  UNIQUE(profile_id,id)                  -- target of the composite foreign keys
);
CREATE INDEX title_refresh ON title(profile_id,refresh_at);

CREATE TABLE title_alias(
  profile_id INTEGER NOT NULL,
  kind TEXT NOT NULL,                    -- TMDB movie 1 and TMDB series 1 are different titles
  source TEXT NOT NULL,                  -- addon, imdb, tmdb, tvdb, trakt, simkl, kitsu, mal, anilist, anidb
  value TEXT NOT NULL,
  title_id INTEGER NOT NULL,
  PRIMARY KEY(profile_id,kind,source,value),
  FOREIGN KEY(profile_id,title_id) REFERENCES title(profile_id,id) ON DELETE CASCADE
) WITHOUT ROWID;
CREATE INDEX title_alias_title ON title_alias(profile_id,title_id);

CREATE TABLE episode(
  title_id INTEGER NOT NULL REFERENCES title(id) ON DELETE CASCADE,
  episode_key TEXT NOT NULL CHECK(episode_key<>''),
  video_id TEXT NOT NULL,
  season INTEGER, number INTEGER,
  ordinal INTEGER,                       -- order in the source, specials last; NULL = no longer listed
  name TEXT, released_at INTEGER, image TEXT, runtime_ms INTEGER,
  PRIMARY KEY(title_id,episode_key)
);
CREATE UNIQUE INDEX episode_order ON episode(title_id,ordinal);

-- The same episode in the numbering of a show database. Differs from episode_key mainly for anime.
CREATE TABLE episode_ref(
  title_id INTEGER NOT NULL REFERENCES title(id) ON DELETE CASCADE,
  episode_key TEXT NOT NULL,
  source TEXT NOT NULL CHECK(source IN('imdb','tmdb','tvdb')),
  series TEXT, season INTEGER, number INTEGER,
  external_id TEXT,                      -- the database's own ID of the episode
  PRIMARY KEY(title_id,episode_key,source),
  CHECK((series IS NULL)=(season IS NULL) AND (series IS NULL)=(number IS NULL)),
  CHECK(series IS NOT NULL OR external_id IS NOT NULL)
) WITHOUT ROWID;
CREATE INDEX episode_ref_place ON episode_ref(source,series,season,number);
CREATE INDEX episode_ref_id ON episode_ref(source,external_id) WHERE external_id IS NOT NULL;

CREATE TABLE play(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  profile_id INTEGER NOT NULL,
  title_id INTEGER NOT NULL,
  episode_key TEXT NOT NULL,
  season INTEGER, number INTEGER,
  played_at INTEGER NOT NULL,
  time_kind TEXT NOT NULL CHECK(time_kind IN('exact','bulk','unknown')),
  origin TEXT NOT NULL CHECK(origin IN('played','manual','trakt','simkl')),
  session_id TEXT,
  created_at INTEGER NOT NULL,
  removed_at INTEGER,
  FOREIGN KEY(profile_id,title_id) REFERENCES title(profile_id,id) ON DELETE CASCADE,
  CHECK((origin='played')=(session_id IS NOT NULL)),
  CHECK(origin<>'played' OR time_kind='exact'),
  CHECK((episode_key='' AND season IS NULL AND number IS NULL)
     OR (season IS NOT NULL AND number IS NOT NULL AND episode_key='s'||season||'e'||number)
     OR substr(episode_key,1,2)='v:')
);
CREATE UNIQUE INDEX play_session ON play(session_id,title_id,episode_key) WHERE session_id IS NOT NULL;
CREATE INDEX play_history ON play(profile_id,played_at) WHERE removed_at IS NULL AND time_kind='exact';
CREATE INDEX play_latest  ON play(title_id,played_at,season,number) WHERE removed_at IS NULL;
CREATE INDEX play_watched ON play(title_id,episode_key) WHERE removed_at IS NULL;
CREATE INDEX play_title   ON play(profile_id,title_id);
CREATE INDEX play_removed ON play(removed_at) WHERE removed_at IS NOT NULL;

CREATE TABLE position(
  title_id INTEGER NOT NULL REFERENCES title(id) ON DELETE CASCADE,
  episode_key TEXT NOT NULL,
  position_ms INTEGER NOT NULL,
  duration_ms INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY(title_id,episode_key),
  CHECK(typeof(duration_ms)='integer' AND duration_ms>0),
  CHECK(position_ms>0 AND position_ms<=duration_ms)
) WITHOUT ROWID;
CREATE TRIGGER position_not_live BEFORE INSERT ON position
WHEN new.title_id IN (SELECT id FROM title WHERE kind='channel')
BEGIN SELECT RAISE(ABORT,'a channel has no position'); END;
CREATE TRIGGER play_not_live BEFORE INSERT ON play
WHEN new.title_id IN (SELECT id FROM title WHERE kind='channel')
BEGIN SELECT RAISE(ABORT,'a channel is never watched'); END;

CREATE TABLE stream_choice(
  title_id INTEGER NOT NULL REFERENCES title(id) ON DELETE CASCADE,
  episode_key TEXT NOT NULL,
  addon_id INTEGER NOT NULL REFERENCES addon(id) ON DELETE CASCADE,
  stream_key TEXT NOT NULL,              -- finds the same stream in a fresh list
  binge_group TEXT, label TEXT,
  url TEXT, headers TEXT,                -- cleared after valid_until
  filename TEXT, video_hash TEXT, video_size INTEGER,
  valid_until INTEGER NOT NULL,
  chosen_at INTEGER NOT NULL,
  PRIMARY KEY(title_id,episode_key)
);
CREATE INDEX stream_choice_latest ON stream_choice(title_id,chosen_at);
CREATE INDEX stream_choice_addon ON stream_choice(addon_id);

CREATE TABLE series_choice(
  title_id INTEGER NOT NULL PRIMARY KEY REFERENCES title(id) ON DELETE CASCADE,
  audio_language TEXT,
  subtitle_language TEXT,                -- NULL = never chosen, 'none' = off
  subtitle_delay_ms INTEGER, picture_fit TEXT,
  filter_addon_id INTEGER REFERENCES addon(id) ON DELETE SET NULL,
  filter_resolution INTEGER, filter_max_bytes INTEGER
);

CREATE TABLE user_list(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK(kind IN('my_list','custom')),
  name TEXT, sort_order INTEGER NOT NULL DEFAULT 0,
  UNIQUE(profile_id,id),
  CHECK((kind='custom')=(name IS NOT NULL))
);
CREATE UNIQUE INDEX user_list_mine ON user_list(profile_id) WHERE kind='my_list';
CREATE TABLE user_list_item(
  profile_id INTEGER NOT NULL, list_id INTEGER NOT NULL, title_id INTEGER NOT NULL,
  added_at INTEGER NOT NULL,
  PRIMARY KEY(list_id,title_id),
  FOREIGN KEY(profile_id,list_id) REFERENCES user_list(profile_id,id) ON DELETE CASCADE,
  FOREIGN KEY(profile_id,title_id) REFERENCES title(profile_id,id) ON DELETE CASCADE
) WITHOUT ROWID;
CREATE INDEX user_list_item_title ON user_list_item(profile_id,title_id);

CREATE TABLE cw_hidden(
  title_id INTEGER NOT NULL PRIMARY KEY REFERENCES title(id) ON DELETE CASCADE,
  hidden_at INTEGER NOT NULL);
CREATE TABLE channel_visit(
  title_id INTEGER NOT NULL PRIMARY KEY REFERENCES title(id) ON DELETE CASCADE,
  visited_at INTEGER NOT NULL);
CREATE TABLE home_row(
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  row_key TEXT NOT NULL,                 -- hero, continue, my-list, channels, <addonId>-<type>-<id>
  addon_id INTEGER REFERENCES addon(id) ON DELETE CASCADE,
  sort_order INTEGER, name TEXT,
  visibility TEXT CHECK(visibility IN('shown','hidden')),   -- NULL = automatic
  PRIMARY KEY(profile_id,row_key)
) WITHOUT ROWID;
CREATE TABLE recent_search(
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  search_key TEXT NOT NULL, query TEXT NOT NULL, searched_at INTEGER NOT NULL,
  PRIMARY KEY(profile_id,search_key)
) WITHOUT ROWID;

-- A row exists only while the service is connected.
CREATE TABLE sync_state(
  profile_id INTEGER NOT NULL REFERENCES profile(id) ON DELETE CASCADE,
  service TEXT NOT NULL CHECK(service IN('trakt','simkl')),
  account_id TEXT NOT NULL,
  activity TEXT,                         -- saved activity times, JSON
  state TEXT NOT NULL CHECK(state IN('waiting','running','done','failed','needs_decision','signed_out')),
  reason TEXT, started_at INTEGER, finished_at INTEGER,
  PRIMARY KEY(profile_id,service)
) WITHOUT ROWID;
CREATE TABLE outbox(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  profile_id INTEGER NOT NULL, service TEXT NOT NULL,
  area TEXT NOT NULL CHECK(area IN('play','my_list')),
  title_id INTEGER NOT NULL,
  play_id INTEGER REFERENCES play(id) ON DELETE CASCADE,
  wanted TEXT NOT NULL CHECK(wanted IN('present','absent')),
  state TEXT NOT NULL DEFAULT 'waiting' CHECK(state IN('waiting','unclear','rejected')),
  reason TEXT, attempts INTEGER NOT NULL DEFAULT 0,
  next_at INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL,
  CHECK((area='play')=(play_id IS NOT NULL)),
  FOREIGN KEY(profile_id,service) REFERENCES sync_state(profile_id,service) ON DELETE CASCADE,
  FOREIGN KEY(profile_id,title_id) REFERENCES title(profile_id,id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX outbox_play ON outbox(play_id,service) WHERE play_id IS NOT NULL;
CREATE UNIQUE INDEX outbox_list ON outbox(profile_id,title_id,service) WHERE play_id IS NULL;
CREATE INDEX outbox_due ON outbox(profile_id,service,state,next_at);
CREATE TABLE remote_item(
  profile_id INTEGER NOT NULL, service TEXT NOT NULL,
  area TEXT NOT NULL CHECK(area IN('play','my_list')),
  remote_key TEXT NOT NULL,              -- Trakt history ID; Simkl title ID + episode_key
  title_id INTEGER NOT NULL,
  play_id INTEGER REFERENCES play(id) ON DELETE SET NULL,
  remote_at INTEGER,
  PRIMARY KEY(profile_id,service,area,remote_key),
  FOREIGN KEY(profile_id,service) REFERENCES sync_state(profile_id,service) ON DELETE CASCADE,
  FOREIGN KEY(profile_id,title_id) REFERENCES title(profile_id,id) ON DELETE CASCADE
) WITHOUT ROWID;
CREATE INDEX remote_item_play ON remote_item(play_id) WHERE play_id IS NOT NULL;
CREATE INDEX remote_item_title ON remote_item(profile_id,title_id);

CREATE TABLE download(
  id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
  title_id INTEGER NOT NULL REFERENCES title(id) ON DELETE CASCADE,
  episode_key TEXT NOT NULL,
  addon_id INTEGER REFERENCES addon(id) ON DELETE SET NULL,
  stream_key TEXT, binge_group TEXT, url TEXT, headers TEXT,
  file_name TEXT UNIQUE,                 -- relative, never an absolute path
  state TEXT NOT NULL CHECK(state IN('needs_stream','queued','running','paused','failed','done')),
  failure TEXT, bytes_done INTEGER NOT NULL DEFAULT 0, bytes_total INTEGER,
  created_at INTEGER NOT NULL, finished_at INTEGER,
  UNIQUE(title_id,episode_key),
  CHECK(state<>'done' OR file_name IS NOT NULL)
);
CREATE INDEX download_queue ON download(state,created_at);
```

Where the document says "profile + title", the key here is `title_id` alone, because a title belongs to one profile. `play`, `user_list_item`, `outbox` and `remote_item` still carry `profile_id`; the composite foreign key refuses a mismatch.

### 1.3 `cache.db`

```sql
CREATE TABLE response(
  id INTEGER NOT NULL PRIMARY KEY,
  source TEXT NOT NULL,          -- SHA-256 of the manifest URL, or 'introdb'
  kind TEXT NOT NULL,
  request TEXT NOT NULL,         -- path after the base address
  received_at INTEGER NOT NULL, fresh_until INTEGER NOT NULL,
  usable_until INTEGER NOT NULL, used_at INTEGER NOT NULL,
  size INTEGER NOT NULL,         -- stored bytes
  body BLOB,                     -- gzip of the raw answer; NULL = "nothing found"
  UNIQUE(source,kind,request)
);
CREATE INDEX response_unused ON response(used_at,size);   -- eviction and total size without reading bodies
```

- **Gzip:** Android reads a row through a memory window, commonly 2 MB (from memory, not checked). A long series can exceed that raw. Answers above 1.5 MB after compression are used but not stored.
- **`source` is a hash, not the add-on's row ID.** After a reset of `user.db`, a reused ID would otherwise show another add-on's answers.
- **`used_at`** is missing in the document but needed for "longest unused first". It is written at most once an hour per entry.

### 1.4 Indexes and refusals

| Index                                                                          | Query                                               |
| ------------------------------------------------------------------------------ | --------------------------------------------------- |
| `play_history`                                                                 | Timeline, newest first                              |
| `play_latest`                                                                  | Last play of a title (Continue Watching)            |
| `play_watched`                                                                 | Watched? how often? repeat?                         |
| `play_session`                                                                 | One entry per session and episode                   |
| `play_title`, `title_alias_title`, `user_list_item_title`, `remote_item_title` | Cascades, merging, clean-up, "is it in My List"     |
| `play_removed`                                                                 | Deletion after 90 days                              |
| `episode_order`                                                                | Next episode, season list                           |
| `title_refresh`                                                                | Filling and daily refresh                           |
| `episode_ref_place`, `episode_ref_id`                                          | The same episode in another title; matching imports |
| `stream_choice_latest`                                                         | `bingeGroup` for the next episode                   |
| `stream_choice_addon`, `profile_addon_addon`                                   | Removing an add-on                                  |
| `outbox_play`, `outbox_list`                                                   | One intention per subject and service               |
| `outbox_due`, `download_queue`                                                 | Next job                                            |
| `remote_item_play`                                                             | Is this entry known to the service?                 |

Tested refusals: position or play for a channel; position with length 0 or NULL; label and key that disagree; the same session and episode twice; a play or list entry with another profile's title; a duplicate alias; a second My List; a second intention for the same play and service.

**Limit of the database guard:** it recognises channels and missing lengths. A live event inside a `series`, or a live stream whose window reports a length, looks valid to SQL. There the recorder's type (3.3) is the guard.

### 1.5 Rules around the tables

- **Finding a title:** look up all IDs the answer names in `title_alias`. The raw add-on ID is always stored as source `addon`; `tt…` and `tmdb:…` are also stored as `imdb` and `tmdb`, likewise the IDs of the other databases (`kitsu:…`).
- **Contradiction:** a title never gets two different IDs of one database. If an answer would cause that, one of the sources is wrong: nothing is merged and the ID is not stored.
- **Anime:** Kitsu, MAL, AniList and AniDB name one broadcast block, IMDb, TMDB and TVDB the whole show. An answer that names both never merges titles and does not create an alias for the other family. The show's ID goes into `episode_ref`, per episode. This applies to series only; the IDs of a movie all mean the same film. Reasons and evidence: [anime.md](anime.md).
- **Renumbered list:** if a new episode list gives known episodes other numbers, keys move in one transaction in `play` (with season and number), `position`, `stream_choice`, `download` and `episode_ref`. Matched by `external_id`, else by the same number with the same real name (a postponed date must not move an episode), else by a release date that occurs once. Not complete for every episode in use: the old list stays. The viewing itself (time, origin, session) is never changed.
- **Merge**, only for the same `kind`, in one transaction. The lower ID survives:
  1. Episodes: keep the survivor's list if it has one, else move. If both have one and the numbers differ, the keys of the loser move by the rule for a renumbered list; if that is not possible, both titles stay.
  2. Move plays, then collapse pairs with the matching rule: exact beats bulk beats unknown. Point links and outbox entries to the kept play first.
  3. Position, stream choice, series choice, channel visit: the newer one stays. `series_choice` has no time, so the title with the newer stream choice counts. My List keeps the earlier `added_at`. A position older than an exact play of the same episode goes. `cw_hidden` keeps the newer time and goes if the title was played after it.
  4. Downloads: a finished one wins; the other file is deleted afterwards (by the Downloads milestone: files without a row).
  5. Move aliases, links and outbox, fill NULL fields, delete the loser.
- **New episode list:** in one transaction set all `ordinal` to NULL, write the new rows, then delete rows without `ordinal` that no play, position or download uses. An incomplete answer thus never removes a name from History. While an add-on failed, only the add-on of the stored list may replace it.
- **Placeholders** get `released_at = 253402300799000` (year 9999), because NULL counts as released. The interface shows no date for it.
- **Field merge:** if every metadata add-on answered, non-empty merged values replace the stored ones. If one failed, only NULL fields are filled. No origin per field is needed.
- **`refresh_at`:** 0 for imports and catalog cards; +1 day for running series; +7 days for the rest; after failures +1 hour, then +1 day. A poster that does not exist therefore does not cause endless requests. The daily limit counts `tried_at` of the last 24 hours, for all profiles together.
- **Clean-up at start:**
  - titles older than a day without list, play, position, visit, download, outbox or remote link
  - plays removed more than 90 days ago without outbox or link
  - expired stream URLs
  - removed add-ons, which have no `profile_addon` row left; an add-on that everybody switched off keeps its rows
- **Tokens** are not in `user.db`. They go into a separate encrypted file outside backups (Trakt milestone).

## 2. Queries

**Continue Watching, series, including the next episode and the repeat rule**

```sql
SELECT t.id, t.name, t.poster,
  a.episode_key AS last_key, a.played_at AS last_at,
  pos.episode_key AS pos_key, pos.position_ms, pos.duration_ms, pos.updated_at,
  n.episode_key AS next_key, n.season, n.number, n.name AS next_name, n.image, n.released_at,
  h.hidden_at
FROM title t
LEFT JOIN play a ON a.id=(SELECT p.id FROM play p
  WHERE p.title_id=t.id AND p.removed_at IS NULL
  ORDER BY p.played_at DESC,p.season DESC,p.number DESC,p.id DESC LIMIT 1)
LEFT JOIN episode ae ON ae.title_id=a.title_id AND ae.episode_key=a.episode_key
LEFT JOIN episode n ON n.title_id=t.id AND n.ordinal=(SELECT e.ordinal FROM episode e
  WHERE e.title_id=t.id AND e.ordinal>ae.ordinal
    AND (e.released_at IS NULL OR e.released_at<=:now)
    AND (e.season IS NULL OR e.season<>0 OR a.season=0)
    AND (EXISTS(SELECT 1 FROM play r WHERE r.title_id=a.title_id AND r.episode_key=a.episode_key
                AND r.removed_at IS NULL AND r.id<>a.id)          -- repeat: simply the following one
      OR NOT EXISTS(SELECT 1 FROM play w WHERE w.title_id=e.title_id
                AND w.episode_key=e.episode_key AND w.removed_at IS NULL))
  ORDER BY e.ordinal LIMIT 1)
LEFT JOIN position pos ON pos.title_id=t.id AND pos.episode_key=(SELECT q.episode_key FROM position q
  WHERE q.title_id=t.id ORDER BY q.updated_at DESC LIMIT 1)
LEFT JOIN cw_hidden h ON h.title_id=t.id
WHERE t.profile_id=:profile AND t.kind='series'
  AND (pos.title_id IS NOT NULL OR n.title_id IS NOT NULL);
```

Movies need only `position JOIN title` with `kind='movie'`. The pure function `continueWatching(facts, now)` then decides:

- The newer of position and last play wins. If there is no next episode, a remaining position is shown. A position older than a play of the same episode is outdated and ignored, for example when a movie was finished on another device.
- Hidden titles stay out until an episode released after `hidden_at` exists.
- Activity is the latest of position, last play, and the next episode's release if that came later. That order alone puts titles untouched for 60 days last.
- If the last play was a special and no further special exists, the last regular play is the starting point (one small extra query). Otherwise one special would drop a series from the row.

Do not put the `play a` part into a subquery in FROM: that variant scanned the whole journal and took 27 ms instead of 1 ms.

**History**, 100 entries per page. Kotlin groups them by local day and joins a day split across pages.

```sql
SELECT p.id,p.played_at,p.season,p.number,t.id,t.name,t.poster,e.name,e.image
FROM play p JOIN title t ON t.id=p.title_id
LEFT JOIN episode e ON e.title_id=p.title_id AND e.episode_key=p.episode_key
WHERE p.profile_id=:profile AND p.removed_at IS NULL AND p.time_kind='exact'
  AND (p.played_at<:beforeAt OR (p.played_at=:beforeAt AND p.id<:beforeId))
ORDER BY p.played_at DESC,p.id DESC LIMIT 100;
-- filters: AND t.kind=:kind, AND t.search_name LIKE :pattern, AND p.played_at>=:from
```

**Season**

```sql
SELECT e.*, (SELECT count(*) FROM play p WHERE p.title_id=e.title_id
             AND p.episode_key=e.episode_key AND p.removed_at IS NULL) AS times_watched,
       q.position_ms, q.duration_ms
FROM episode e LEFT JOIN position q ON q.title_id=e.title_id AND q.episode_key=e.episode_key
WHERE e.title_id=:title AND e.season=:season AND e.ordinal IS NOT NULL ORDER BY e.ordinal;
```

**Watched through another title** (anime opened from Kitsu and from Cinemeta). Runs for the open season only, not for Continue Watching. A second part of the query compares `external_id` in the same way.

```sql
SELECT DISTINCT mine.episode_key
FROM episode_ref mine
JOIN episode_ref other ON other.source=mine.source AND other.series=mine.series
  AND other.season=mine.season AND other.number=mine.number AND other.title_id<>mine.title_id
JOIN title t ON t.id=other.title_id AND t.profile_id=:profile
JOIN play p ON p.title_id=other.title_id AND p.episode_key=other.episode_key AND p.removed_at IS NULL
WHERE mine.title_id=:title;
```

**My List.** Loaded completely; sorting, filters and search run in Kotlin. "New episode" and "S2 E4 next" come from the Continue Watching facts.

```sql
SELECT t.*, i.added_at,
  EXISTS(SELECT 1 FROM play p WHERE p.title_id=t.id AND p.removed_at IS NULL) AS started
FROM user_list l JOIN user_list_item i ON i.list_id=l.id JOIN title t ON t.id=i.title_id
WHERE l.profile_id=:profile AND l.kind='my_list' ORDER BY i.added_at DESC;
```

**Titles to fill:** `dueTitles` in `TitleQueries.sq`. Titles never loaded come before outdated ones; among them half watched ones, My List, then the latest in History.

**The 50 ms target.** Measured with about 21,000 plays, 1,000 titles and 30,000 episodes, in memory on an M1 Pro:

| Query                     | Time                                        |
| ------------------------- | ------------------------------------------- |
| Continue Watching, series | 1.0 ms (smaller tables: about 20,000 plays) |
| Continue Watching, movies | 0.25 ms                                     |
| History, first page       | 0.15 ms                                     |
| History with name filter  | 3.6 ms                                      |
| My List (333 titles)      | 0.3 ms                                      |
| Titles to fill            | 0.2 ms                                      |

- The whole file is about 5.5 MB.
- I assume the Chromecast HD is 20 to 30 times slower, so Continue Watching would take about 20 to 30 ms. **That is an estimate; slice 7 measures it.**
- If it fails: first limit the query to the titles with the newest activity, only then store a result.

## 3. Kotlin side

### 3.1 SQLDelight compatibility

| Point                      | State                                                                                          |
| -------------------------- | ---------------------------------------------------------------------------------------------- |
| Version                    | 2.4.1, released 2026-10-06 (Maven Central, changelog)                                          |
| AGP 9.4.1                  | SQLDelight 2.4.1 is itself built with 9.4.1 (its version catalog). Repo: 9.4.1                 |
| Gradle                     | Built with 9.8.0. Repo: 9.8.1; only a patch apart, not confirmed                               |
| Kotlin                     | Built with 2.3.10. Repo: **2.5.0. Open:** I found no official statement and no issue about 2.5 |
| KMP Android library plugin | The plugin's source generates into `commonMain` for multiplatform projects; not tried here     |
| Warnings as errors         | 2.4.0 suppresses warnings in generated code (changelog #6208); not tried here                  |

**First step of slice 1** is therefore a throwaway table through the whole build. If it fails, stop and ask; Room 3 would be the alternative to examine.

**Dialect:** `sqlite-3-18-dialect`. Android 8.0 has SQLite 3.18, Android 9 3.22, Android 14 3.39 or 3.42 ([Android reference](https://developer.android.com/reference/android/database/sqlite/package-summary)). So no `ON CONFLICT DO UPDATE`, window functions, `RETURNING`, `STRICT` or `DROP COLUMN`. The dialect should reject them at build time. A bundled SQLite would lift this, but the common driver for it is still an alpha version.

### 3.2 Place and modules

No new module; blueprint.md:304 allows further splitting only for measured build times.

| Where                                                             | What                                                                                                                                                                        |
| ----------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `:core:model`                                                     | `Ids.kt`, `EpisodeKey.kt`, `library/*` (Title, Episode, Play, Position, enums), `rules/*` (watched, continue watching, matching, bulk detection, field merge). No database. |
| `:core:data` `src/commonMain/sqldelight-user`, `sqldelight-cache` | `.sq` files, one directory per database via `srcDirs`                                                                                                                       |
| `:core:data` packages                                             | `db`, `request`, `cache`, `library`, `playback`                                                                                                                             |
| `:core:data` `desktopMain`                                        | JDBC drivers, used by tests of `:core:data` and `:shared`. Precedent: `SimulatedPlayerEngine` in `shared/src/desktopMain`                                                   |
| `:androidApp`                                                     | Android drivers. A KMP module may not import `Context` (rule `android-only-api` in `scripts/native/verify-conventions.mjs`).                                                |

`sync`, `download`, `profile` and `source` packages come with their features. Generated classes stay inside `:core:data`.

### 3.3 Interfaces

```kotlin
interface DatabaseDrivers { fun user(schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver
                            fun cache(schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver }

interface TitleRepository {
    fun title(id: TitleId): Flow<LibraryTitle?>
    suspend fun ensure(profile: ProfileId, source: TitleSource): TitleId   // details, catalog card, import; may merge
}
interface JournalRepository {
    fun continueWatching(profile: ProfileId): Flow<List<ContinueItem>>
    fun season(title: TitleId, season: Int): Flow<List<EpisodeState>>
    suspend fun history(profile: ProfileId, filter: HistoryFilter, before: HistoryCursor?): List<HistoryEntry>
    suspend fun markWatched(title: TitleId, scope: MarkScope): Undo
    suspend fun markUnwatched(title: TitleId, scope: MarkScope): Undo
    suspend fun removePlay(id: PlayId): Undo
    suspend fun hide(title: TitleId): Undo
}
interface ListRepository { fun myList(profile: ProfileId): Flow<List<ListEntry>>; suspend fun add(title: TitleId); suspend fun remove(title: TitleId): Undo }
fun interface Undo { suspend fun undo() }

sealed interface PlaybackKind {
    data class OnDemand(val durationMs: Long) : PlaybackKind   // the only kind that can save a position
    data object Live : PlaybackKind
    data object UnknownLength : PlaybackKind
}
class PlaybackRecorder { suspend fun onEvent(event: PlaybackEvent) }   // FirstPicture(kind), Progress, Paused, Seeked, CreditsFound(start), Left
interface PlaybackReporter { fun started(…); fun paused(…); fun stopped(…) }   // does nothing until Trakt

class RequestLayer { suspend fun fetch(request: AddonRequest, importance: Importance): RawAnswer }
// AddonQuery = request + how to read the answer + policy. The policy depends on the answer: movie or running series.
class ResponseCache { fun <T : Any> observe(query: AddonQuery<T>, importance: Importance): Flow<Cached<T>> }
```

### 3.4 Transactions and threads

- One function `UserWriter.write { }` runs on `Dispatchers.IO.limitedParallelism(1)`. All writes to `user.db` go through it. The block is not suspending, because SQLDelight ties a transaction to its thread.
- Reads run on a second IO view with parallelism 3. `cache.db` has its own writer. Tests inject the dispatchers, the clock and the session ID.
- One transaction each:
  - a recorder event
  - a mark or unmark with outbox rows
  - adding a title together with its first use
  - a merge
  - a new episode list
  - deleting a profile
- Outbox rows are written with `INSERT … SELECT … FROM sync_state`, so without a connected service nothing is written and no `if` can be forgotten.
- Marks and removals of one action share one strictly increasing `removed_at`/`created_at`, so undo hits exactly those rows.
- **SQLDelight notifies only one cascade level** (read in `MutatorQueryGenerator`). After merging a title or deleting a profile, the writer notifies the affected tables itself.
- **Wrong clock:** a TV can start with a date in the past. The clock never returns a time before the app's build time.

### 3.5 Drivers and pragmas

|                | `user.db`                | `cache.db` |
| -------------- | ------------------------ | ---------- |
| Journal        | WAL                      | WAL        |
| `synchronous`  | **FULL, set explicitly** | NORMAL     |
| `foreign_keys` | ON                       | not needed |

- **AOSP uses NORMAL for WAL by default** (`db_wal_sync_mode` in its `config.xml`). Switching WAL on without setting FULL would break the promise that every transaction is flushed.
- Set FULL in `onOpen`, after WAL is on. A Robolectric test reads `PRAGMA synchronous` inside a write transaction and after reopening. If the value does not hold, open the database with `OpenParams.setSynchronousMode` from API 28 on.
- Foreign keys are switched on in `onOpen`, **not** in `onConfigure`. Otherwise a migration that rebuilds a table would delete all rows that refer to it. After a migration run `PRAGMA foreign_key_check`.
- Desktop: `JdbcSqliteDriver` with a file in the test directory and the same pragmas as connection properties. For files it opens a new connection per statement outside a transaction, so the volume test measures inside one.

### 3.6 Migrations

- `verifyMigrations = true`; `1.db` is committed and every change is an `.sqm`. A new version needs `<n>.sqm`, `<n + 1>.db` (task `generateCommonMainUserDatabaseSchema`) and a filled `<n + 1>.sql` for the content test.
- Until the acceptance of this milestone the tables may still change without a migration; then `1.db` and `1.sql` are regenerated.
- `dodoVerify` does not run `check` of the modules (native/build.gradle.kts, task `dodoVerify`). It needs an added dependency on `:core:data:verifySqlDelightMigration`.
- A second test opens `1.db` with data, migrates and compares the content.
- `cache.db` has no migrations. A wrapper schema carries `CACHE_VERSION`; another version drops and recreates the tables. A test compares a checksum of the CREATE statements, so nobody forgets to raise it.

### 3.7 Damaged database

Android's default handler **deletes** the file (`SupportSQLiteOpenHelper.Callback.onCorruption`). For `user.db` that must be replaced.

- `cache.db`: delete and create anew, silently.
- `user.db`: close and rename to `user.damaged-<time>.db`, so a second damage does not replace the first. Damage found while running leaves a mark, and the next start examines the whole file once. Restore the last good copy, else start empty. Tell the user once through `AppMessages`. If it happens while running, show a message; the restore runs at the next start.
- **Daily copy:** once a day after start, never during playback: checkpoint the WAL, copy the file on the writer thread, run `PRAGMA quick_check` on the copy, then replace the old copy. `VACUUM INTO` does not exist in 3.18.
- Storage full: saving fails, playback continues, one message.

## 4. Real cases

`E(k)` is the episode key. Every line is one transaction.

| Case                                              | Rows                                                                                                                                                                                                                   |
| ------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **First episode started, stopped after 1 minute** | First picture: `title`, `title_alias`, `episode` rows, `stream_choice(s1e1)`. No `position`: under 2 minutes and under 3 %. The title goes at a start more than a day later, unless it is in My List.                  |
| **Stopped after 15 of 40 minutes**                | `position(s1e1, 900000, 2400000)`, updated every 10 s; `cw_hidden` deleted                                                                                                                                             |
| **Watched to the end**                            | At the mark: insert `play(s1e1, exact, played, session A)`, delete `position` and `cw_hidden`, one `outbox(play, present)` per service. Next: s1e2                                                                     |
| **Seeking back and across the mark again**        | Same session: `play_session` refuses a second row; no position is saved after the mark                                                                                                                                 |
| **Watched again**                                 | New session, second `play`. s1e1 counts 2; as a repeat, the next one is s1e2 even if already watched                                                                                                                   |
| **Marked by hand** (season, 3 of 10 already seen) | 7 `play` rows: `unknown`, `manual`, same `played_at`. Unreleased episodes and specials get none. Not in the timeline                                                                                                   |
| **Undo of the mark**                              | `removed_at` on those 7. Unsent outbox rows are deleted; sent ones become `absent`                                                                                                                                     |
| **"Mark as unwatched"**                           | `removed_at` on all plays of the episode, `position` deleted. Undo clears the mark and restores the position from memory                                                                                               |
| **Live channel**                                  | `title(kind=channel)`, `channel_visit`, `stream_choice('')`. A position or play is refused by a trigger                                                                                                                |
| **Import, 24 episodes with one time**             | `title` with name and year, aliases, `refresh_at=0`; 24 `play` rows `bulk`; 24 `remote_item` rows. Labels "S1 E4" are there at once, timeline unchanged. Filling adds artwork and episodes, then a next episode exists |
| **Two add-ons, different names**                  | Same ID, so one `title`. The first add-on in this profile's order gives the name, the second fills the missing poster                                                                                                  |
| **Two IDs turn out to be one title**              | An answer names `tmdb:9` and `tt9`: merge as in 1.5. Plays 2 hours apart collapse into one, plays a day apart stay two                                                                                                 |
| **Profile deleted**                               | `DELETE FROM profile`; everything cascades (tested, about 0.1 s on the Mac). Then unused add-ons, download files, token file, and `start.json`                                                                         |
| **App killed at 22:47**                           | The position is at most 10 s old. Below the threshold an older position stays untouched. Killed after the mark: `play` exists, position is gone. No row needs repair                                                   |

**No table for open sessions.** The document wants open sessions closed at the next start. With this design there is nothing to close. Only a service's "is watching" would remain, which the Trakt milestone can handle.

**Added for anime**

| Case                                                       | Rows                                                                                                                                                         |
| ---------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Attack on Titan Season 3 Part 2, episode 1, from Kitsu** | Own `title` for `kitsu:41982`, `play(s1e1)`, `episode_ref(s1e1, imdb, tt2560140, 3, 13)`. In the title from Cinemeta S3 E13 shows as watched, S1 E1 does not |
| **A source turns two seasons into one**                    | `play(s2e1)` becomes `play(s1e29)`, same time and origin. If one episode in use has no clear match, nothing changes                                          |

## 5. Slices

Slice 4 is split in two. Table files are complete and frozen after slice 1; later slices add queries only in their own `.sq` files.

| Slice                   | Files                                                                                                                                                                                                                   | Tests and what they prove                                                                                                            | Needs                                      |
| ----------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------ |
| **1 Databases**         | `gradle/libs.versions.toml`, root and `core/data` build files, all tables, `db/*`, `EpisodeKey`, `desktopMain` drivers, `androidApp/AndroidDatabaseDrivers.kt`, backup rules, `AppModule`, `DodoApplication`, `AppTest` | Build works with Kotlin 2.5; every refusal; deleting a profile leaves nothing; pragmas in Robolectric; damaged file; migration check | –                                          |
| **2a Scripted add-ons** | New `:core:data` `desktopMain/testing/*` (reusable by `AppTest`); line-ups `normal`, `rough`                                                                                                                            | Each add-on behaves as the test setup says                                                                                           | 1 (build file only)                        |
| **2b Request layer**    | `request/*`                                                                                                                                                                                                             | Order by importance, limits, shared and cancelled requests, 429, rest after 3 failures; request counts                               | 2a                                         |
| **3 Response cache**    | `cache/*`, `ResponseQueries.sq`; delete `KeyedCache` and `StremioRepository` with tests                                                                                                                                 | Fresh, stale, failed, too old, "nothing found", limit; virtual clock                                                                 | 2b                                         |
| **4a Titles**           | IDs, `library/TitleStore.kt`, `TitleMerge.kt`, `rules/Matching.kt`, `rules/FieldMerge.kt`, `TitleQueries.sq`                                                                                                            | Aliases, merging of every table, movie and series with the same TMDB number; the [anime cases](anime.md#test-cases)                  | 1                                          |
| **4b Filling, artwork** | `library/Filling.kt`, artwork cache setup in `:shared`                                                                                                                                                                  | 100 imported titles become complete; limits; a failing add-on erases nothing                                                         | 3, 4a                                      |
| **5 Journal rules**     | `rules/{Watched,ContinueWatching,BulkTimes}.kt`, `library/{Journal,Lists}*.kt`, `JournalQueries.sq`                                                                                                                     | Tables of cases; SQL against a naive Kotlin version with random journals; undo; outbox in the same transaction                       | 1                                          |
| **6 Recorder**          | `playback/*`, `PlaybackQueries.sq`                                                                                                                                                                                      | Simulated player; death after every step; live and unknown length save nothing                                                       | 5; episodes in the test come from fixtures |
| **7 Volume**            | Test data generator, desktop test, short measurement on the device                                                                                                                                                      | Times with 20,000 plays and 1,000 titles; no query scans the journal (`EXPLAIN QUERY PLAN`)                                          | 4a, 5                                      |

**Parallel after slice 1**, without shared files:

```text
        ┌─ A: 2a → 2b → 3 ──────┐
1 ──────┼─ B: 5 → 6             ├─► 4b
        └─ C: 4a ───────────────┘
            4a + 5 ──► 7
```

**8, real add-ons:** ask every add-on of the maintainer's list for manifest, catalogs, metadata and streams, by hand and never in `dodoVerify`. Report per add-on which fields arrive, which are missing or have another type, how large and how slow answers are, and whether titles, episodes and references end up correctly in the tables. Every deviation becomes a scripted case. Reports contain no names, addresses or keys. Needs 3 and 4a; a first look at the raw answers is possible as soon as the list exists.

- `AppModule.kt`, build files, `AGENTS.md` and the log are changed only by the coordinating session when lanes are joined.
- The Chromecast HD measurement needs the maintainer's device and go-ahead. The desktop result does not replace it.
- `AddonsRepository` and `addons.json` stay until the Add-ons milestone. Today only `AppModule.kt:35-37` creates the old repositories; no screen uses them.

## 6. Gaps, contradictions and decisions

### Found and settled in this plan

1. **Video ID as key** (data-architecture.md, `position` and `play`) does not work for imports. Solved with `episode_key`.
2. **TMDB and Trakt numbers** exist separately for movies and series; "source + value" is not unique. `kind` is part of the key.
3. **"`title` records which fields are missing"** contradicts "nothing computable is stored". Solved with NULL plus `refresh_at`.
4. **Cache table without last use**, although the longest unused entries go first.
5. **Titles the library knows** (line 74) leaves out visited channels. Added.
6. **Hardware settings** have no place outside a profile. Added `device_setting`.
7. **Theme** is in the settings file and per profile. `user.db` is the source; `start.json` is a copy for the first frame.
8. **Field merging** is planned here and in Add-ons slice 5. Rule and storage here, the user's order there.
9. **The current model lacks fields** this data needs: `bingeGroup` and `proxyHeaders` (Stremio.kt:173-181 has `group` and `headers`), cache times, `isLive`, `defaultVideoId`, IDs named in an answer. Cache times come with slice 3, IDs with 4a, the rest with Add-ons.
10. **No backup rules** in `AndroidManifest.xml`. Android's automatic backup is therefore presumably on and would include everything.

For the Library milestone: "Clear everything" in History also removes watched states, and with a connected service it does so there too. The confirmation has to say that.

11. **"One answer names both IDs"** (data-architecture.md, titles and their IDs) would merge all blocks of an anime into one title and tick wrong episodes. Solved with `episode_ref` and the anime rule in 1.5. This changes a statement of the binding document and needs the approval of this plan.

### Is a fixed decision wrong?

No. One statement is too strong: "the database refuses one" holds for channels and missing lengths, not for every live stream (1.4).

### Decisions of the maintainer (2026-12-22)

| #   | Question                                            | Decision                                                                                                   |
| --- | --------------------------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| 1   | Do titles belong to a profile or to all?            | To a profile.                                                                                              |
| 2   | May Android back up the data to the Google account? | No. Backup and device transfer are off for all app data.                                                   |
| 3   | A daily copy against damage?                        | Yes if it is easy, not essential. Comes last in the milestone and is dropped if it turns out to be costly. |
| 4   | From when is the data safe across updates?          | From the acceptance of this milestone, with good migrations through SQLDelight (3.6).                      |

Also asked for: the format is tested against **real, productive add-ons** before the milestone is accepted. The maintainer supplies the list, see [test-setup.md](../test-setup.md#several-add-ons-at-once).

### Critical Files for Implementation

- native/core/data/build.gradle.kts
- native/gradle/libs.versions.toml
- native/shared/src/commonMain/kotlin/app/dodora/dodostream/shared/di/AppModule.kt
- native/androidApp/src/main/kotlin/app/dodora/dodostream/DodoApplication.kt
- native/shared/src/desktopTest/kotlin/app/dodora/dodostream/shared/AppTest.kt

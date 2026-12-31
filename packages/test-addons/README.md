# Test add-ons

Thirteen local Stremio add-ons with an invented streaming catalogue, for testing DodoStream by eye and automatically. Films, series, people, channels, artwork, clips and trailers are made up and made by code. Nothing is loaded from the internet, except one YouTube trailer that you have to choose.

The roles of the add-ons are described in [test-setup.md](../../docs/test-setup.md).

## Start

```bash
pnpm --filter @dodostream/test-addons start          # twelve, line-up "many"
pnpm --filter @dodostream/test-addons start normal   # main, overlap, streams
pnpm --filter @dodostream/test-addons start rough    # normal + slow, flaky, down, broken
pnpm --filter @dodostream/test-addons start --only collections,main,overlap,slow,down  # collections and their sources
```

The command prints an install link for this computer (`127.0.0.1`) and for an Android emulator (`10.0.2.2`) for each add-on, then every request with its number. **Ctrl+C** stops everything and prints how many requests each add-on got and how many ran at the same time.

Clips need `ffmpeg` (with `libx264`; `libx265` for the 4K clip). Without it the catalogue and the stream "Sample 360p" still work, everything else answers 503.

| Option                         | Effect                                                                     |
| ------------------------------ | -------------------------------------------------------------------------- |
| `--only main,live`             | Only these add-ons                                                         |
| `--without down`               | Leaves add-ons out                                                         |
| `--slow-ms 3000`               | Delay of `slow`, 8000 by default                                           |
| `--down silent\|reset`         | `down` never answers (default) or cuts the connection                      |
| `--renumber complete\|partial` | Renumbers Iron Kettle Knights in `main`, see [Anime](#anime)               |
| `--now 2026-12-24T20:15:00Z`   | The servers' clock starts here: programme, live streams, future episodes   |
| `--log requests.jsonl`         | Writes every request as a line of JSON; settings in the address are hidden |
| `--network`                    | Listens on the whole network, for a real TV. Off by default                |
| `--quiet`                      | Does not print requests                                                    |

`/manifest.json` of each add-on is its only readiness probe. All behaviour depends on the request and its count. A restart sets every counter back.

## The cast

| Port | Add-on        | Name in the app | Job                                                               |
| ---- | ------------- | --------------- | ----------------------------------------------------------------- |
| 8770 | `main`        | Lantern Row     | The whole catalogue, fast and complete, with settings             |
| 8771 | `overlap`     | Zweitfassung    | Same IDs, German names, other posters, missing fields             |
| 8772 | `streams`     | Back Channel    | Streams and dozens of subtitles, good and bad ones                |
| 8773 | `twin-a`      | Twin Shelf      | One manifest ID at two addresses, first with the genre Family     |
| 8774 | `twin-b`      | Twin Shelf      | … then with the genre Thriller                                    |
| 8775 | `slow`        | Slow Boat       | Right answers after 8 seconds. The manifest comes at once         |
| 8776 | `flaky`       | Loose Wire      | For each address: 500, then 429 with `Retry-After: 2`, then right |
| 8777 | `down`        | Dead Letter     | Can be installed, then never answers                              |
| 8778 | `broken`      | Crooked Shelf   | Good entries between broken ones, and answers that are not JSON   |
| 8779 | `large`       | The Stacks      | 20 catalogs with 1,000 titles each, every poster drawn on request |
| 8780 | `live`        | On Air          | Ten channels with, without and with holes in the programme        |
| 8781 | `anime`       | Hoshi Shelf     | Anime as separate titles, numbered differently from `main`        |
| 8782 | `collections` | Paper Reel      | Collection fields, poster shapes, thematic groups, and bad values |

## I want to test X, which title do I open?

### Home, cards and details

| Test                                                | Open                                                                                     |
| --------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| The hero with the best artwork                      | `main` → Tonight at Lantern Row                                                          |
| Every metadata field at once                        | The Last Cartographer                                                                    |
| Very long title                                     | The Extraordinarily Long … Voyage of Captain Ottoline Brack and Her Reluctant Goat       |
| Very short title                                    | Ø                                                                                        |
| Japanese, Arabic, underscores                       | 灯台守の夏 · قمر فوق الميناء · cathedral_of_wires                                        |
| No artwork, year, rating or description             | Untitled Harbour Project                                                                 |
| Landscape posters                                   | `main` → Wide screen, or Tiny Courtroom and Bread & Thunder in a row of portrait posters |
| Square posters                                      | `main` → Live now                                                                        |
| Same title from two add-ons                         | Install `main` and `overlap`: All films, in both orders                                  |
| Different episode numbers in two add-ons            | Moth Season: 2 × 6 in `main`, 1 × 12 in `overlap`                                        |
| Not released yet, no streams                        | The Comet Tailor (May 2027)                                                              |
| Links to genre, people and similar titles           | The Last Cartographer                                                                    |
| Channel with uploads                                | Lantern Row Backstage                                                                    |
| Trailer                                             | Any film. YouTube: Ø, second trailer                                                     |
| Search, also in other scripts                       | "neon monsoon", "灯台"                                                                   |
| Similar titles                                      | Any film or series with `main`: More like this, at the end of its page                   |
| Animated poster, WebP and GIF                       | `main` → Neon Monsoon, The Last Cartographer: rest on the card with a remote             |
| Animated poster that is missing or above 8 MB       | A Quiet Orbit (404), The Glass Mountaineer (9 MB without a length): both stay still      |
| Catalogs that need a genre or a search              | `main` → Pick a genre first, Found by person (try "Marcus Obuya")                        |
| Paging                                              | `main` → All films (20 per page), `large` → any row (100 per page)                       |
| Add-on settings, all five kinds of field            | `http://127.0.0.1:8770/configure`                                                        |
| An add-on that must be configured first             | `http://127.0.0.1:8773/manifest.json` without settings                                   |
| A list of other add-ons (`addon_catalog`)           | `main` → The cast                                                                        |
| Provider IDs and episode ratings as text or numbers | `main` and `overlap`: The Last Cartographer and Moth Season                              |

### Collections

Start `collections` together with `main`, `overlap`, `slow` and `down`, as in the command above. Paper Reel is not part of the fixed line-ups.

| Test                                     | Open                                                                               |
| ---------------------------------------- | ---------------------------------------------------------------------------------- |
| Tabs and sources in three identity forms | Maps and Monsoons: manifest ID, manifest address, and no `addonId`                 |
| Sequential merge, no Show all            | Maps and Monsoons (`showAll: false`, `merge: sequential`)                          |
| Rows, interleaved merge and shuffle      | Night Journeys (`merge: interleaved`, `shuffle: true`)                             |
| Defaults when fields are absent          | Within the Garden: `showAll`, `merge` and `shuffle` are absent                     |
| A collection inside a collection         | Within the Garden → The Inner Garden                                               |
| Square, landscape and portrait items     | Mixed Poster Formats; also Night Journeys and The Inner Garden                     |
| An all-landscape collection              | The Landscape Reel                                                                 |
| Genre-filtered catalog sources           | Drama, Comedy and Sci-Fi; sources keep `genre` and omit custom part names          |
| Era items and matching source catalogs   | The 2010s, The 2020s and New Century                                               |
| Grouping depth                           | By decade → By genre → Drama, Comedy or Sci-Fi                                     |
| Empty items and an empty block           | The Empty Orbit and The Blank Mountain                                             |
| No installed source add-on               | The Uninstalled Reel                                                               |
| Slow, refusing, normal and empty parts   | The Slow and Silent Reel                                                           |
| Wrong values, field by field             | `collections` → Collection field tolerance → The Unruly Grid and The Crooked Index |
| A poster, background and logo of its own | Every collection, including the nested and older forms                             |
| The older video-list form                | `collections` → Older collection → The Older Reel                                  |

### Series

| Test                                             | Open                                                                 |
| ------------------------------------------------ | -------------------------------------------------------------------- |
| Specials, several seasons, a weekly running one  | Salt & Static: season 3 runs from 4 December 2026 to 5 February 2027 |
| More than 1,000 episodes, seasons named by year  | The Long Ferry: 1,225 episodes                                       |
| Next episode from the same source (`bingeGroup`) | Night Bus Diner, season 3, streams of Back Channel                   |
| Service, ready to play, source, age, data rate   | The first three streams of Back Channel; the others say nothing      |
| A whole season on one day                        | Fathom Nine                                                          |
| A new episode every day                          | Tiny Courtroom                                                       |

### Playback

Every clip shows its title, format and a clock with tenths of a second, so a seek can be checked by eye. There is no speech: **the beeps per second name the language**. English 1, German 2, Spanish 3, Japanese 4, French 5, Portuguese 6, Arabic 7. Beep and white flash belong together, which shows whether sound and picture are in step.

| Test                                         | Stream, on any released title                                                                                             |
| -------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------- |
| Full length, seeking, progress, "watched"    | Lantern Row **Auto** (HLS)                                                                                                |
| Change of resolution, sound and subtitles    | Lantern Row **Auto**: 3 sizes, 3 sound tracks, 3 text tracks                                                              |
| MKV: AAC, AC-3, E-AC-3, Opus, DTS            | Back Channel **1080p** `.mkv`, with commentary and Arabic subtitles                                                       |
| Subtitles that are pictures (PGS)            | Back Channel **1080p** `.mkv`, French                                                                                     |
| Subtitles with their own look (ASS) and font | Back Channel **1080p** "Styled", second English track                                                                     |
| Files that only FFmpeg reads                 | Back Channel **720p** "Disc" (M2TS), **⚠️** "damaged in the middle"                                                       |
| Chapters: skip the intro, credits            | Back Channel **1080p** `.mkv`, 90 seconds                                                                                 |
| 4K HEVC                                      | Back Channel **4K** (13 seconds; not actually HDR)                                                                        |
| Request headers (`proxyHeaders`)             | Back Channel **🔒**: MP4 and HLS                                                                                          |
| Redirect                                     | Back Channel **480p**                                                                                                     |
| Subtitles from add-ons, odd language names   | Any stream; one file is Latin-1, one says "English (SDH)"                                                                 |
| Dozens of subtitles for one language         | `streams`: every language eight times, one with "(forced)"                                                                |
| Subtitle files that are hard to read         | `streams`: German no. 9 is damaged, French no. 9 is UTF-16                                                                |
| Subtitle files that do not load              | `streams`: Italian 404, Dutch silent, Polish is a web page                                                                |
| Subtitles matched by file fingerprint        | **Sample 360p** (`videoHash`): the exact match comes first                                                                |
| Bad sources: 404, silent, web page, cut, 403 | Back Channel **⚠️**                                                                                                       |
| A notice instead of the film                 | Back Channel **⚠️** "Too short": 13 seconds                                                                               |
| Torrent, magnet and website sources          | Back Channel **Unsupported** (forty zeros and a magnet link, no real torrent), **Website**; the manifest says `p2p: true` |

### Live TV

| Test                                | Open                                                             |
| ----------------------------------- | ---------------------------------------------------------------- |
| Channel with a full programme       | Kestrel One                                                      |
| Channel numbers as text and numbers | Kestrel One and Harbour 24                                       |
| Window to go back in, 10 min        | Any channel, **Ten minutes**                                     |
| No window: one endless file         | Any channel, **One line**                                        |
| Reconnect at the live edge          | Any channel, **⚠️**: breaks off after 45 seconds, every time     |
| Length unknown                      | Any film, Back Channel **⚠️** "Length unknown"                   |
| No programme                        | Moss, Harbour Cam                                                |
| Holes in the programme              | Cog Kids: off the air from 21:00 to 05:00 UTC                    |
| A recording among the channels      | Midnight Matinee: 12 minutes, `isLive: false`                    |
| Guide for one day, page by page     | `live` → Channels with `date=2026-12-24`, four channels per page |
| Change of programme                 | Start with `--now 2026-12-24T20:14:30Z`                          |

### Slow, failing and broken add-ons

| Test                              | How                                                                                            |
| --------------------------------- | ---------------------------------------------------------------------------------------------- |
| Late content must not move focus  | `slow`, shorter with `--slow-ms 3000`                                                          |
| Retries and their distance        | `flaky`: the printed request numbers show them                                                 |
| No answer                         | `down`                                                                                         |
| Connection cut                    | `--down reset`                                                                                 |
| Connection refused                | Install `down`, stop, start again with `--without down`                                        |
| One bad entry among good ones     | `broken` → Good between broken: exactly the good titles must appear, one of them is sent twice |
| Answer is not JSON, empty or HTML | `broken` → the other rows                                                                      |

### Anime

`main` lists shows as TMDB or TheTVDB do, `anime` as anime databases do: a title for each season or part, always starting at episode 1. Its videos carry `imdb_id`, `imdbSeason`, `imdbEpisode` and `absoluteEpisode`.

| Case                                         | In `main`                                  | In `anime`                                                                              |
| -------------------------------------------- | ------------------------------------------ | --------------------------------------------------------------------------------------- |
| Four seasons against several titles          | Lantern Pilgrims                           | Lantern Pilgrims, Second Road, The Unlit City, Part 2, Last Oil                         |
| A special as a title of its own              | Lantern Pilgrims, special 1                | Snowbound Inn                                                                           |
| A recap that shifts the numbers              | Lantern Pilgrims, special 2                | Second Road, episode 7. Episode 8 is S2E7                                               |
| One long season against two titles           | Cloud Post Office, 1 × 24                  | Cloud Post Office and Winter Round, 12 each                                             |
| Two seasons against one long title           | Signal Garden, 2 × 13                      | Signal Garden, 26                                                                       |
| More than 1,000 episodes, then empty entries | Captain Comet Ramen!, 1,084                | 1,284: the last 200 are "Episode N", all with the same release time and without streams |
| A contradicting reference                    | Cloud Post Office **and** its Winter Round | Winter Round: the title says `tt9999990006`, its episodes say `tt9999990002`            |
| Renumbered, can be matched                   | Iron Kettle Knights, `--renumber complete` | 2 × 12 becomes 1 × 24, `tvdb_id` and dates stay                                         |
| Renumbered, cannot be matched completely     | Iron Kettle Knights, `--renumber partial`  | No `tvdb_id`, and episodes 13 and 14 share a date                                       |

For renumbering: watch some episodes, stop, start again with the option, and look at the history.

## Clips

Clips are made on request and kept in `.media/`, which is git-ignored and may be deleted at any time. HLS segments take up to a second, files a few seconds. The exception is Back Channel **360p**, one file in full length: it took 139 seconds for a film of 134 minutes. Prepare it, and all other files of a title, in advance:

```bash
pnpm --filter @dodostream/test-addons media                           # The Last Cartographer
pnpm --filter @dodostream/test-addons media dodo:salt-and-static:3:1  # another title
```

ffmpeg may report "Packet corrupt" between two HLS segments, because each segment is made on its own and its counters start at zero. Picture and sound are complete.

## Facts to know

- IDs cannot meet real ones: `dodo:…`, `dodoanime:…`, IMDb-like IDs from `tt9999990001`, TheTVDB-like numbers from 990,000,001.
- File sizes and file names in stream texts are fiction, only the sample states its real size and hash.
- Pictures in `assets/` are committed. `pnpm --filter @dodostream/test-addons artwork` draws them again from `src/art/`; it uses fonts of macOS, whose licence allows printing and displaying content with them. No font is part of this package. Labels in clips and the posters of `large` are drawn at run time and use other fonts on other systems.
- `contact-sheets <folder>` puts all artwork on a few overview pictures.
- The YouTube trailer on Ø is Big Buck Bunny, CC BY, Blender Foundation. It says so in its name.

## Working on it

```bash
pnpm --filter @dodostream/test-addons typecheck
pnpm --filter @dodostream/test-addons test
```

- `src/world/` holds the titles, `src/addons/` what each add-on makes of them, `src/media/` clips and playlists, `src/art/` the pictures.
- All answers use the types of `@types/stremio-addon-sdk`. `src/protocol.ts` adds missing fields and names the source of each. Only the marked fixtures in `src/addons/broken.ts` and `src/addons/collections.ts` leave the types, to test tolerance of bad values.
- The tests ask over HTTP on ports of their own and can run beside a started line-up. They make a few short clips; without ffmpeg those tests are skipped.

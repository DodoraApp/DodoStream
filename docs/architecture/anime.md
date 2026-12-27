# Anime: seasons and episode numbers

Why anime needs rules of its own, and which ones. The examples were read on 2026-12-22.

## The problem

Providers do not agree on what a season is. The same episode has a different address in each of them.

| Series          | Cinemeta (IMDb ID)                          | Kitsu add-on                                    | TMDB page                                           |
| --------------- | ------------------------------------------- | ----------------------------------------------- | --------------------------------------------------- |
| Attack on Titan | One show: 25, 12, 22, 30 episodes           | One title per broadcast block, each starts at 1 | One show: 25, 12, 22, 28; the finale is in Specials |
| Frieren         | Two seasons: 28 and 10                      | Two titles                                      | **One season with 38**                              |
| One Piece       | 23 seasons, 1,179 episodes                  | **One season with 1,421**                       | Other season borders than Cinemeta                  |
| Bleach          | 16 seasons, without Thousand-Year Blood War | Thousand-Year Blood War is a title of its own   | Two seasons: 366 and 50                             |

Example: "Attack on Titan Season 3 Part 2", episode 1, is `kitsu:41982:1` (S1 E1) and at the same time `tt2560140:3:13` (S3 E13).

### Wrong data, not only different data

- Kitsu's One Piece list ends with more than 200 placeholders. Episodes 1200 and 1420 are both called "Episode N" and share the release time 2026-09-27, so they count as released. 242 of its 1,421 entries point to an IMDb episode that Cinemeta does not have.
- Two mapping sources contradict each other for Thousand-Year Blood War: the Kitsu add-on names `tt14986406`, Fribb's list names `tt0434665` (Bleach).
- For nine other Kitsu titles checked, every named IMDb episode exists in Cinemeta with a release date within three days. The references are often good, but not always. Thousand-Year Blood War could not be compared, because it names an IMDb ID that was not fetched.

### Structures change

The AniBridge list still maps Jujutsu Kaisen on TMDB both as one long season (25–47) and as a second season (1–23). TMDB shows 24, 23 and 12 today. When a source renumbers, everything stored under the old number points to another episode.

## What the sources offer

| Source       | Helpful                                                                                                                                                                                                  |
| ------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Kitsu add-on | Names `imdb_id`, `imdbSeason`, `imdbEpisode` and `absoluteEpisode` for each episode. Not part of the Stremio protocol, so optional.                                                                      |
| Cinemeta     | Names a `tvdb_id` for each episode; present for all 1,795 regular episodes of the six series checked.                                                                                                    |
| Simkl        | Translates on its side: `use_tvdb_anime_seasons` or `use_tmdb_seasons` when writing, `extended=full_anime_seasons` when reading. With a Kitsu or MAL ID it takes plain episode numbers without a season. |
| Trakt        | Its public API contract accepts episode IDs for playback events and names `number_abs`. How it cuts anime seasons is known only from forum posts that can no longer be opened. **Not proven.**           |
| Open lists   | AniBridge (MIT, 9 MB, episode ranges), Fribb (ODbL, 7.5 MB), Anime-Lists (no licence found by GitHub).                                                                                                   |

## Why shared IDs are not enough

"Two IDs belong to one title if one answer names both" is wrong for anime. Every block of Attack on Titan names `tt2560140`. All of them would become one title, and because each starts at S1 E1, watching S3 E13 would tick S1 E1.

## Rules

1. **Show what the add-on says.** The app never cuts seasons itself. If the user opens a series from Kitsu, it looks as in Kitsu.
2. **Anime IDs and show IDs never merge titles.** Kitsu, MAL, AniList and AniDB name one broadcast block; IMDb, TMDB and TVDB name the whole show. The connection is stored per episode in `episode_ref`. Movies are exempt: they have no seasons, so all IDs mean the same film.
3. **A viewing counts in both views.** If the same episode was watched through another title of the profile, Details shows it as watched too. Continue Watching follows the title that was actually watched and shows a series once.
4. **A renumbered list moves the viewings along.** Old and new episodes are matched by the external episode ID, else by the same number with the same real name, else by a release date that occurs only once. If the match is not complete for all episodes with a play, a position or a download, the old list stays. The app never guesses.
5. **Services get their own language.** Simkl: the anime ID with the plain number, or the show ID with the flag for the numbering used. Trakt: the episode's own ID, never a season and number of unknown origin. What a service does not know is shown as rejected, not dropped silently.
6. **Placeholders are not episodes.** At least 30 entries (_start value_) at the end of a list with the same release time and only generic names count as not released: no "next episode", no "new episode". A list that consists only of such entries is a series released in one go, not a row of placeholders.
7. **Long seasons stay usable.** Details splits a season with more than 100 episodes into blocks and opens at the next one.
8. **Requests stay unchanged.** Streams are always asked for with the add-on's own video ID.

## Anime from Simkl

Simkl keeps one entry per broadcast block and names the season and episode of the show for each of its episodes. An entry goes to the first that fits:

1. The block, if the library has it. Its numbers stay as they are.
2. The show, if the library has it. The episodes take the numbers of the show.
3. A new title for the show, if Simkl names its IMDb ID and a place for every regular episode. Most add-ons know anime that way.
4. A new title for the block.

Films and extras often carry the IDs of their show. They are never treated as a part of it. An extra episode without a place in the show is left out rather than guessed. Several blocks of one show are one entry in My List: it leaves when the last one does.

## Skipping parts of an episode

AniSkip counts by the blocks of MyAnimeList. The app asks it only for an anime: a title with an ID of an anime list, the genre "Anime", or animation from Japan.

- **IDs of Kitsu, AniList, AniDB and MyAnimeList** name one block, so the episode number fits as it is. A season other than the first is not asked for.
- **IMDb** names the whole show. The number fits only if ARM lists exactly one block for the season. Several blocks for one season, extras, or one long row beyond the first season: no button. Nothing is guessed, because a wrong time skips the story.

Chapters in the file come first, for each part separately.

## Limits

- If a new season is a title of its own (Kitsu), the app does not know that it follows. Continue Watching ends with the block. That needs a relation from an add-on or a mapping list.
- An anime title without per-episode references is not connected to its show. Nothing is wrong then, only separate.
- The app ships no mapping list. It would be large, ages quickly, and the lists contradict each other. Only for skipping it asks [ARM](api-limits.md#arm), where a mistake costs no more than a button.

## Test cases

One show at IMDb and four blocks at Kitsu; one long season against two; more than 1,000 episodes with placeholders at the end; a source that renumbers between two starts; two sources that contradict each other; specials inside and outside the season.

## Sources

Read on 2026-12-22: answers of `v3-cinemeta.strem.io` and `anime-kitsu.strem.fun` for six series; the TMDB season pages; [Simkl: Handling anime](https://api.simkl.org/guides/anime); [Trakt API contracts](https://github.com/trakt/trakt-api); [AniBridge mappings](https://github.com/anibridge/anibridge-mappings); [Fribb/anime-lists](https://github.com/Fribb/anime-lists); [Anime-Lists](https://github.com/Anime-Lists/anime-lists).

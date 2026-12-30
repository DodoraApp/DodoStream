# The extended Stremio addon SDK

Add-ons can send more than the Stremio addon SDK describes: collections, ratings, people and more. DodoStream reads those extensions as documented here. The implementation is generic: it follows the fields an add-on declares, never its name, ID or address. Every field is optional, and support follows this contract, not what one add-on happens to send — a field nobody has been seen sending is still supported and tested with invented data. Unknown fields are ignored.

What the pages do with them is in [the blueprint](blueprint.md), what they cost in [the data architecture](data-architecture.md).

## How answers are read

- Wrong types and unknown values are left out one by one and never take the title with them.
- **Bold** fields are required: without them, that entry is left out.
- Answers are stored raw, so a new field needs no cache migration.

## Titles and catalog entries

| Field                                 | Shape                                                                                                            | Use                                                       |
| ------------------------------------- | ---------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------- |
| `collection`                          | object, may be empty                                                                                             | Marks and describes a collection                          |
| `landscapePoster`                     | image address                                                                                                    | Landscape cards, before the poster                        |
| `animatedPoster`                      | address of a GIF or animated WebP, at most 8 MB                                                                  | Plays over the poster of the focused card                 |
| `ids`                                 | provider → string or number: `imdb tmdb tvdb mal anilist kitsu anidb simkl trakt`                                | Matching; `0` counts as none                              |
| `originalTitle`, `tagline`            | string                                                                                                           | Details                                                   |
| `people`                              | **`name`**, **`role`** (`actor director writer producer composer creator guestStar`), `character`, `photo`, `id` | Cast and crew                                             |
| `certification`, `certificationLocal` | string                                                                                                           | Age rating, the local one first                           |
| `ratings`                             | **`source`**, **`value`**, `scale`                                                                               | Ratings, in the order given                               |
| `criticRating`                        | 0–100                                                                                                            | Rotten Tomatoes, before the same source in `ratings`      |
| `studios`, `networks`, `countries`    | strings                                                                                                          | Facts; `countries` before `country` to recognise an anime |
| `endDate`, `airDays`, `airTime`       | date, weekday names, "21:00"                                                                                     | Years and airing times                                    |
| `seasons`                             | **`season`**, `name`, `overview`, `poster`                                                                       | Season names, overviews and posters                       |
| `trailers`                            | **`source`** (YouTube ID or address), `type`, `name`; also stream objects                                        | Trailers                                                  |

A `landscapePoster` alone does not make a row landscape: that follows `posterShape`. Continue Watching keeps its stored picture.

**Animated posters.** Of several add-ons the first that sends one counts. Only cards of catalogs, search, collections, similar titles and pages of people play it; the cards of the library stay still, and it is not stored there. A card that shows a logo plays nothing. A file that is missing, broken, too large or in another format leaves the still poster.

**Ratings.** A value without `scale` is on the scale of its source: `imdb` 10, `tomatoes` 100, `tomatoesAudience` 100, `metacritic` 100, `letterboxd` 5, `rogerebert` 4, `trakt` 100, `tmdb` 10, `mal` 10. Other sources are ignored, and a repeated source keeps its first entry. `imdbRating` and `criticRating` win over the same source in the list.

**People.** With at least one usable entry, `people` replaces the other sources of cast and crew as a whole. Directors and creators come first as given, then actors, guest stars, writers, producers and composers. A name appears once, with its first role. Actors show their character, everybody else the role. The `id` is kept and not used yet.

**Seasons.** A name is shown if it says more than the number, so "Season 2" or "2. Staffel" stays the app's own "Season 2". The first entry of a season counts.

**Season posters.** Many add-ons send `app_extras.seasonPosters`, an object of season number and address; the `poster` of `seasons` comes first, a list is ignored, and nothing wrong inside `app_extras` takes the title with it.

**Trailers.** A stream object gives its `ytId`, `url` or `externalUrl` as the source and its `title` or `name` as the name. An address of a video at YouTube counts as its ID; any other http or https address opens in the browser, and everything else is left out. `trailers` come first, `trailerStreams` add the videos that are missing. Without a `name`, a `type` of one word other than "Trailer" names the video.

**Several add-ons.** `trailers` come from the first add-on that sends them, as a whole. `people` and `seasons` come from the first add-on in the user's order that sends them, like `countries`. Episodes come from one add-on as a whole, so a season name of another add-on applies only where the number is the same.

## Episodes

| Field             | Shape                | Use                                                      |
| ----------------- | -------------------- | -------------------------------------------------------- |
| `rating`          | 0–10, number or text | "8.4/10" on the episode; `0` counts as none              |
| `filler`, `recap` | true or false        | A word on the episode                                    |
| `ids`             | as for titles        | Recognising the episode in a new list (IMDb, TMDB, TVDB) |
| `people`          | as for titles        | Guest stars above the streams of the episode             |

An ID that several episodes of a title name belongs to the show and is ignored.

A title counts as a collection when it carries the block, even an empty one, or when its type is `collection`. A collection is never a film: no Play, My List, Download, watched mark or place in the hero; it opens its own page instead. Collection rows reach Home like other rows. A catalog of type `collection` is eligible even when it requires a genre, while every other catalog with a required extra stays off Home.

## The collection block

| Field     | Shape                         | Use                                                             |
| --------- | ----------------------------- | --------------------------------------------------------------- |
| `items`   | catalog entries               | The titles of the collection itself, other collections included |
| `sources` | see below                     | Where further titles come from                                  |
| `layout`  | `tabs` or `rows`              | The page's shape; `tabs` when missing                           |
| `showAll` | true if missing               | Part of the merged overview, see below                          |
| `merge`   | `sequential` or `interleaved` | Part of the merged overview                                     |
| `shuffle` | true or false                 | Part of the merged overview                                     |

`showAll`, `merge` and `shuffle` describe one merged list of all parts: `showAll` offers it as the first tab, `merge` takes each source to its end or weaves the sources together, `shuffle` mixes the titles. This merged list is not built yet; the three fields are read today and change nothing.

**Sources.** Each `sources` entry needs `type` and `catalogId`; `genre`, `addonId` and `name` are optional. `addonId` may be a manifest ID or an address.

| Case                                   | Result                                                      |
| -------------------------------------- | ----------------------------------------------------------- |
| No `addonId`                           | The add-on that answered                                    |
| `addonId` is a manifest ID or address  | That add-on; with two copies, the first in the user's order |
| Add-on missing or switched off         | Part left out                                               |
| Catalog hidden from Home               | Allowed                                                     |
| Catalog not in the manifest            | Asked anyway; a failure shows in the part                   |
| Another extra than a genre is required | Part left out                                               |
| Same source twice                      | Kept once                                                   |

Comparing addresses ignores the scheme and a trailing `/manifest.json`. Items that are themselves collections form their own row above the parts and open as their own pages; every other item forms the first part, named like the collection. The name of a part is the `name` of its source, else the catalog's name with its genre, and when two names are equal the kind of title stands beside them. Nothing is loaded ahead of time, so a collection that contains itself simply opens another page.

## The older form

A `movie` title without a block, from a catalog whose identity names collections ("collection" in type, ID or name), whose `videos` hold IDs of other titles: its videos become items of type `movie`. All conditions are required, so a normal film stays a film. Where the catalog is unknown, as from a link, the older form is not guessed.

## Subtitles

Also those inside a stream.

| Field             | Shape         | Use                                                          |
| ----------------- | ------------- | ------------------------------------------------------------ |
| `label`           | string        | Name of the choice, if it says more than the language        |
| `forced`          | true or false | Before the guess from the language text; `false` also counts |
| `hearingImpaired` | true or false | As `forced`                                                  |

## Streams

All of these are fields of a stream's `behaviorHints`.

| Field         | Shape                                                           | Use                                                                  |
| ------------- | --------------------------------------------------------------- | -------------------------------------------------------------------- |
| `service`     | text                                                            | The service the stream comes from, shown as the add-on writes it     |
| `cached`      | true or false                                                   | Whether the service has the file ready; missing means unknown        |
| `indexer`     | text                                                            | Where the add-on found the stream                                    |
| `publishDate` | date or date and time of ISO 8601; without a time, midnight UTC | Age; a date in the future counts as new                              |
| `duration`    | seconds, more than 0, number or text                            | With the size of the file the data rate                              |
| `folderName`  | text                                                            | Read for the resolution only if no other text of the stream names it |

A field counts before a guess from the text, and nothing is guessed for these. Services and sources are compared without regard to case. None of these fields makes a peer-to-peer stream playable, and on such a stream only `folderName` is read, so it is always counted.

**Filters and order.** A series can keep "ready to play" (`cached: false` is hidden), a service, a source, an age of up to a week, a month or a year, a data rate of up to 10, 25 or 50 Mbit/s, and an order: as the add-on sends them, largest, smallest or newest first. A filter keeps streams without the value under "Not specified"; an order puts them last, within each add-on, and leaves equal ones as sent. Attempts after a failed stream and "Start first stream automatically" follow that list; the remembered stream and the `bingeGroup` come first. The panel offers each of them only if it separates the streams that are there, and the one in use; "Clear filters" keeps the order.

## Catalogs and types

Catalogs of type `person` are not searched. A dotted type says its kind with its last part, in any case: `x.series` and `x.anime` are series, `x.movie` and `x.film` films, `x.tv` and `x.channel` channels. Requests keep the type as the add-on writes it.

## Similar titles

| Field                   | Shape             | Use                        |
| ----------------------- | ----------------- | -------------------------- |
| catalog extra `similar` | the ID of a title | Lists titles like that one |
| catalog `idPrefixes`    | strings           | The IDs the catalog knows  |

A catalog whose only required extra is `similar` (in any case) lists titles like another of its own type. It never appears on Home, on catalog pages, in search or in the row settings. It is asked with the first ID of the title that fits a prefix, in the order of the prefixes; without prefixes with the ID the title was opened with, and not at all if none fits. The IDs of a title are its own and those its details name, written as add-ons write them (`tt0111161`, `tmdb:278`).

The add-ons are asked one after another, in the user's order, until one answers with titles; a failure or an empty list leads to the next. The title itself, collections and people are left out, and a title is shown once.

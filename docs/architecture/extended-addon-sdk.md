# The extended Stremio addon SDK

Add-ons can send more than the Stremio addon SDK describes: collections, ratings, people and more. DodoStream reads those extensions as documented here. The implementation is generic: it follows the fields an add-on declares, never its name, ID or address. Every field is optional, and support follows this contract, not what one add-on happens to send — a field nobody has been seen sending is still supported and tested with invented data. Unknown fields are ignored.

What the pages do with them is in [the blueprint](blueprint.md), what they cost in [the data architecture](data-architecture.md).

## How answers are read

- Wrong types and unknown values are left out one by one and never take the title with them.
- **Bold** fields are required: without them, that entry is left out.
- Answers are stored raw, so a new field needs no cache migration.

## Titles and catalog entries

| Field        | Shape                | Use                              |
| ------------ | -------------------- | -------------------------------- |
| `collection` | object, may be empty | Marks and describes a collection |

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

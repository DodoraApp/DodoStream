# Product principles

DodoStream is opinionated. It does not aim for maximum configurability: it just works, with sensible defaults. Every feature plan is checked against these rules.

1. **Defaults before settings.** With a profile and an add-on, the app is good without a visit to Settings.
2. **Every setting has to justify itself.** Only real matters of taste or hardware remain. What the app can detect, it decides.
3. **Remember instead of asking.** Audio track, subtitles and the last source follow from what the user did.
4. **Adjust in place.** Management lives in the "…" menu where it is needed.
5. **Everything can be undone.** Undo instead of a confirmation, except for permanent deletion.
6. **Two clicks to the picture** when continuing, from app start to the running episode.
7. **Something to see at once.** Stored content first, fresh content arrives quietly, nothing jumps.
8. **Easy on other people's servers.** Every idea states its requests. What can run locally, runs locally.
9. **Streams belong to the add-ons.** We show them in their order and do not rank them. Filtering or another order is the choice of the viewer.

## Decisions that follow

- **History** is a journal: every viewing is an entry with a date. The resume position is stored separately, and Continue Watching has its own logic.
- **My List** is one list with search, filters and sorting. The data model allows custom lists later.
- **Home** rows can be moved, hidden and renamed per profile. This is optional: the automatic order is good without it.
- **Watched** means credits reached if known, else 90 %.
- **Sync** with Trakt and Simkl always goes both ways, without modes.
- **Add-ons** are installed once for everybody; each profile chooses which ones it uses.
- **Downloads** exist on phone and tablet, not on TV.
- **No peer-to-peer.** BitTorrent and magnet links never run in the app. Such streams are refused with a reason, and an add-on that offers them is marked.
- **One app for every device.** Layout follows the size of the window, input the way the app is operated. There is no TV version and no switch for it.
- **Not in scope:** ranking streams, live search against add-ons. See the [roadmap](roadmap.md#no-date).
- **No explaining texts** in the interface where a clear name is enough.

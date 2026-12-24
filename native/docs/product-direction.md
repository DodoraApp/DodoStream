# Product direction (maintainer input)

Collected from the maintainer after M2. These are directions for the redesign (M5) and the owning feature milestones; each feature still runs its own audit → rethink → plan step and settles the concrete spec with the maintainer.

## Product principles

DodoStream is opinionated. It does not aim for maximum configurability: it just works, with sensible defaults. Every feature plan is checked against these rules.

1. **Defaults before settings.** With a profile and an add-on, the app is good without a visit to Settings.
2. **Every setting has to justify itself.** Only real matters of taste or hardware remain. What the app can detect, it decides.
3. **Remember instead of asking.** Audio track, subtitles and the last source follow from what the user did.
4. **Adjust in place.** Management lives in the "…" menu where it is needed.
5. **Everything can be undone.** Undo instead of a confirmation, except for permanent deletion.
6. **Two clicks to the picture** when continuing, from app start to the running episode.
7. **Something to see at once.** Stored content first, fresh content arrives quietly, nothing jumps.
8. **Easy on other people's servers.** Every idea states its requests. What can run locally, runs locally.
9. **Streams belong to the add-ons.** We show them in their order and do not rank them.

## Decisions at the M5 kickoff

- **History** is a journal: every viewing is an entry with a date. The resume position is stored separately, and Continue Watching has its own logic.
- **My List** is one list with search, filters and sorting. The data model allows custom lists later.
- **Home** rows can be moved, hidden and renamed per profile. This is optional: the automatic order is good without it.
- **In scope:** stream filters (resolution, file size), "More like this" and downloads. RN has all three on unmerged branches.
- **Not in scope:** ranking streams, live search against add-ons. See [roadmap.md](roadmap.md).

## Decisions at the M5 checkpoint

- **Data is designed from scratch:** loading, storing, caching, writing history and syncing. RN's data layer is no starting point. See [data-architecture.md](redesign/data-architecture.md).
- **Must be better than RN from the first day:** My List and History, complete cards without opening Details, the next stream tried automatically, large files, live TV without invented progress.
- **Watched** means credits reached if known, else 90 %.
- **Sync** always goes both ways, without modes. The player engine is chosen under "Advanced" only. Downloads exist on phone and tablet, not on TV.

## Port approach

- Incremental migration from RN to Compose Multiplatform. Start from the RN app and the maintainer's months of daily use; integrate what was learned, add new features and improve everything rather than cloning RN 1:1.
- The new app is an **update of the RN app** (maintainer, 2026-12-24): app ID `app.dodora.dodostream`, name DodoStream. It takes over profiles and add-ons and says so at the first start. There is no RN test-parity gate.
- No app-wide `isTv`/device-class flag. Adaptive layout comes from window size classes (Material 3 adaptive/Compose) and input/IME behavior from the focus system; TV-specific handling lives only where the Android platform/focus behavior requires it.

## Firm improvements over the RN app

- **Home:** more customizable Home screen; the hero section is navigable and clearly more impressive than in RN. Staying on a card shows details and perhaps a trailer.
- **Poster scrolling:** the focused card stays in the second place while the row has more cards, then focus moves on to the last one; Up and Down bring every row to rest at the same height. No jumping to the end of the row or RN scroll quirks. Applies to rails and grids; verify on TV.
- **History and library:** History needs an intuitive dedicated UI with search and filtering; History and Continue Watching are too coupled today and must be separated; My List and History are too simple and need richer management/browsing.
- **Media details:** keep the general contents of the current details screen and refine them.
- **Player:** keep the general player UI, but redesign chapter markers (chapter segments on the seek bar, clear labels/skip affordances, focus/hover previews).
- **Overflow menus:** more "…" menus across the app so cards, rows and screens expose management actions easily.
- **Storage:** rethink the whole storage architecture (database schema, caches, files, DataStore, downloads) in the architecture blueprint as a native model; legacy adoption is only an optional later import bridge.
- **Meta caching and aggregation:** rethink how metadata is cached, merged and refreshed across providers and add-ons.
- **Design system and strings/i18n:** rebuilt greenfield — native Material 3 Expressive foundation without RN token names/presets/scaling, and native Compose string resources without the RN JSON generator/keys.

## Architecture hooks to keep in mind — do not implement now

- **First-class metadata providers** (for example TMDB, TVDB) instead of relying only on the Stremio add-on setup. Keep provider abstraction, external IDs, caching/aggregation and migration in the M5 architecture; not implemented in the current scope.
- **Downloads** are in the current scope; see [feature-downloads.md](plan/feature-downloads.md).
- **Content sources SDK slice:** Stremio SDK support is one slice; in that slice keep the source boundary open for other kinds of sources. Do not build alternatives now.

## Done in the immediate greenfield cleanup

- Design foundation rebuilt: native Material 3 role-based colors (Emerald default), native Outfit/Poppins scale, native dimensions, Material 3 Expressive mapping, no RN presets/scaling/placeholder assets.
- Strings/i18n: native Compose resource XMLs (`values`, `values-de`, `values-pt`) as source of truth; RN `src/i18n` generator, RN keys/namespaces and the `native-strings` gate removed; locale parity test replaces the drift generator.
- DodoStream Next app foundation: own app id (`app.dodora.dodostream.next`), own version file (`native/version.properties`, 0.1.0), standard debug signing (Expo debug keystore/upgrade signing removed), native launcher artwork, prod flavor removed for now, app-wide `isTv`/`LocalIsTv`/`PlatformEnvironment` device flags removed.
- M2 screens remain validation artifacts until their feature milestone; network/data behaviour and SDKs are decided in their slice (see `greenfield-audit.md`).

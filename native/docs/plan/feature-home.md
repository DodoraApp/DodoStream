# Feature: Home

**Status:** started: slices 1, 4, 6 and the details of slice 5 are built, and Continue Watching of slice 3. Open: channels. The trailer attempt comes after 1.0 (maintainer, 2026-12-24). **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Add-ons, Media details, Stream selection, Player, Library, App shell.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/app/(app)/(tabs)/index.tsx`, hero and catalog rails, `src/store/home.store.ts`, `useContinueWatching`, `useMediaCompletedState`, flow `home.yaml`; M2/M3 Home starting points in [migration-plan.md](../migration-plan.md#design-language). See [RN inventory](../rn-feature-inventory.md#home).

## Maintainer direction

- Home must be more customizable.
- The hero section must be navigable, and clearly more impressive than in RN (2026-12-22). It is the first thing one sees; a plain port is not enough. Sketches come before code.
- Staying on a card for a moment shows more about the title, and perhaps starts a trailer (2026-12-22).
- Rail scrolling must feel native: pressing Right moves focus to the next card and the focused card stays in the second place while the row has more cards; only at the end does focus move on to the last one (2026-12-22, replaces "scrolls just enough"). Up and Down bring every row to rest at the same height. A card cut off at the left edge while the last one has focus is fine (2026-12-22).
- Meta caching/aggregation (shared with Search/Details) and storage architecture feed Home's catalog and metadata rails; see [product-direction.md](../product-direction.md).

## Implementation plan

**Goal:** Good without any adjustment, and adjustable where one looks.

Binding spec: blueprint [home](../redesign/blueprint.md#home), [continue watching](../redesign/blueprint.md#continue-watching), [live tv](../redesign/blueprint.md#live-tv); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Automatic order without duplicate rows
- Continue Watching, My List, recent channels, catalogs
- Hero that can be operated and resumes the right episode, with a design of its own: large artwork, title logo, smooth change between titles
- Details after staying on a card, see [below](#staying-on-a-card)
- Move, rename, hide, reset
- Rows that load when they come near

**Not in this feature**

- Layout variants

**Slices**, each one commit with its own proof

1. Rows from stored content
2. Scrolling and focus (the row behaviour exists in `DodoMediaRail`); a row that changes while one of its cards has focus (sync, new episode) keeps that card and its ring fully visible
3. Continue Watching and channels
4. Hero: direction A "Stage" from the [sketches](../redesign/hero/README.md), chosen on 2026-12-22. Built ahead as a component with sample data; this slice connects it to stored content
5. Staying on a card: details, then the trailer attempt
6. Adjusting rows, and bringing back titles that were removed from Continue Watching

**Proof:** Cold start offline shows stored rows. Holding Right in a row on the Chromecast HD without visible stutter. Request counter within the budget with the add-on line-up `many` from the [test setup](../test-setup.md#fixed-line-ups).

## Adjusting: decisions (2026-12-23)

- The behaviour is in the blueprint. The page is a sub-page of the settings (maintainer); Home leads to it with "Edit Home".
- **Removed titles belong to the row they came from.** One hides on Home, so the way back starts there; the settings are the second way for a row that is gone. The Library was considered and left out: My List and History are no places of Continue Watching.
- The list of removed titles does not move while somebody works in it, so focus stays and a wrong press can be taken back in the same place.

## Hero: decisions (2026-12-22)

- Direction A "Stage". It has to **feel** very good: Left and Right in the hero, Continue Watching below it, and a smooth crossfade of the details above when a card has focus.
- Touch scrolls freely, without a pinned stage and without snapping.
- More than one row must be visible: below the hero the stage gets lower and posters smaller, so that the next row shows with its title and more than half of its cards.
- The sketches `a-tv-hero`, `a-tv-rows-continue` and `a-tv-rows` are approved and are to be built exactly like that ([sources](../redesign/hero/README.md)).
- With a remote the hero has Play or Resume, Details, and upright dots at the right edge; Up and Down on the dots turn the title without an end. No hint and no hidden gesture is needed (2026-12-23, after the first test on a TV).
- **When:** not ahead of the data foundation after all. It is built in parallel with other work once the data layer stands.

## Staying on a card

- After about 450 ms on one card, year, runtime, rating, genres and a short description appear. Neither focus nor rows move, so there must be a place for them that is always there. The hero area is the first candidate; the sketches decide.
- Moving on ends it at once. Holding Right never starts it.
- Shown first from stored data. A missing description costs one request per metadata add-on, only after the wait, and is then cached.
- On touch there is no focus, so the long-press menu shows the same details.
- **Trailer, as an attempt:** after about two more seconds, muted, in the same place. It is kept only if all of this holds:
  - The add-on provides a trailer that may be played this way. Stremio add-ons usually name a YouTube video, so the terms and the technology of embedding must be checked first.
  - The Chromecast HD shows no stutter in the rows, and starting a stream is not delayed.
  - One switch turns it off. It never starts with data saving on, or while something else plays.
- If the attempt fails, the details stay and the trailer remains a button on the details page.

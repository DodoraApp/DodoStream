# Hero sketches for Home

Three directions for the hero, for the maintainer to choose from. Design only, no app code. Requirements: [feature-home.md](../../plan/feature-home.md), [blueprint](../blueprint.md#home). Colours, type, spacing, cards, focus ring and navigation come from `core/designsystem`; 1 CSS px is 1 dp. All titles and artwork are invented and painted by `art.js`.

**Recommendation: A, Stage.** It has the largest picture, keeps a fixed place for details, and has room for a trailer that nothing covers.

## Same in all three

- **Three focus targets on TV** (changed by the maintainer on 2026-12-23 after using it on a TV; the sketches still show one): the main action, a labelled Details button, and the dots, which stand upright at the right edge. Left and Right only move between them and never change the title; Left on the main action leads to the navigation. On the dots Up and Down turn the title without an end, OK returns to the main action, Left to Details. Holding OK on the main action opens the menu, as on every card. On touch one swipes, also without an end.
- The dots show the position; small arrows above and below them appear only while they have focus.
- Staying means about 450 ms (700 ms felt too slow on the TV). Before that only the ring moves, so holding Right loads no large picture and sends no request.
- Focus is the light ring, selection the quiet fill in the navigation.

## A: Stage

One picture carries the whole screen, with the text on its left.

- **Left / Right:** picture and text crossfade (400 ms); the button stays in place and changes its label.
- **Down:** the picture shrinks into the upper right corner and the rows rise once. From then on the stage is pinned and rows move below it.
- **Staying:** the stage changes to the focused title. The previous one stays until then, so the place is never empty. After about two more seconds the picture becomes a framed trailer in the same corner, with nothing on top of it.
- **Weak TV:** one large picture, two during a crossfade; decoding at 1280 x 720 is enough. The move is a scale in `graphicsLayer`. The fades are plain gradients, no blur.
- **Poor data:** without a background, a flat dark colour from the poster and the poster at its own size. Without a logo, or with one too dark to read, the title is set in Outfit in up to four lines. Missing facts and descriptions leave no gap marker; the button moves up. Without a poster, the title tile of the kit.
- **Weakness:** only one row fits below the stage, and it is the most familiar of the three.
- **More rows** (`a-tv-rows-continue`, `a-tv-rows`, after the choice): in the rows the stage is 150 dp high (156 dp in the app, for more room above the row title) with a two-line description, posters are 120 x 180 dp. The current row is whole, the next one shows its title and more than half of its cards.

## B: Film strip

Pictures above, words below. The hero is a row of large pictures; a ledge at the bottom carries the words for whatever has focus.

- **Left / Right:** the strip moves and the open picture stays in second place, like the cards in a row. OK on the picture plays.
- **Down:** the strip scrolls away, the ledge stays.
- **Staying:** the ledge fills in. A trailer would run in its small picture.
- **Weak TV:** the smallest pictures, but opening and closing panels changes their widths. That must be done by clipping, not by layout, and needs a test on the Chromecast HD.
- **Weakness:** eyes travel far between picture and words, the ledge costs 148 dp on every row, and the trailer is only 206 x 116 dp. Slices cut from a poster often miss its subject.

## C: Title page

Like a magazine cover: a flat field in the colour of the title, large type set by the app, artwork with a hard edge. No gradients.

- **Left / Right:** colour, type and picture change together.
- **Down:** rows replace the picture; the column on the left stays.
- **Staying:** the column takes the colour and words of the focused card. A trailer would run at its foot (212 x 119 dp).
- **Weak TV:** the cheapest: one half-width picture and a colour change. Title logos are never needed.
- **Weakness:** only three posters per row. The colour must be darkened until text is readable, some posters give a dull one, and the changing field can feel restless. The navigation needs its own colours on it.

## To decide or check

- **Row height in A:** the rule "title 40 dp below the top" is kept inside the row area, which starts at 202 dp. The title therefore rests at 242 dp of the screen. In B and C it rests at 40 dp of the screen.
- **Scrim in A:** stronger than `DodoScrim` under the text and gone sooner, so bright artwork stays readable (`a-tv-bright.png`). It would need its own token.
- **Trailers:** the wish is in feature-home.md. As far as we know YouTube does not allow anything on top of its player, which is why A frames the trailer. The terms have not been checked.
- Speed, motion and readability from three metres are judged from still pictures only. Nothing ran on a device.

## Rendering

`render.mjs` needs Node 22 or later and any Chromium already on the machine. It starts it without a window, in a temporary profile of its own.

```bash
CHROME=/path/to/chromium node native/docs/redesign/hero/render.mjs          # all pictures
CHROME=/path/to/chromium node native/docs/redesign/hero/render.mjs a-tv     # some of them
```

Shots that start with `sample-` are the artwork of the sample titles in dev builds. They run only when named, and their WebP copies are in `native/shared/src/sampleArt/home-sample/`.

The PNGs go to `native/build/evidence/hero/`, which git ignores. The script also reports overlapping, cut-off and off-screen text.

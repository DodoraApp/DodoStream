# Media kit

Pictures of DodoStream for articles, videos and posts. You may use them when you write or talk about DodoStream.

![DodoStream on a TV, a tablet and a phone](key-visual-1080p.jpg)

## What is here

| Folder or file                           | Content                                                               | Size                     |
| ---------------------------------------- | --------------------------------------------------------------------- | ------------------------ |
| `key-visual.jpg`, `key-visual-1080p.jpg` | The main picture                                                      | 3840 × 2160, 1920 × 1080 |
| [`features/`](features)                  | One picture for each feature, 16:9                                    | 2560 × 1440              |
| [`reddit/`](reddit)                      | The same as a gallery in 4:5, `cover.jpg` first                       | 1600 × 2000              |
| `banners/github-social-preview.jpg`      | Link preview of the repository                                        | 1280 × 640               |
| `banners/github-release.jpg`             | Top of a release page                                                 | 1920 × 640               |
| `banners/discord-announcement.jpg`       | Announcements                                                         | 1600 × 900               |
| [`screenshots/`](screenshots)            | TV, tablet and phone, each plain and in `framed/` (no background)     | up to 3568 × 1648        |
| [`logo/`](logo)                          | The mark as SVG and PNG, and with the name for dark and light grounds | –                        |

## Please keep in mind

- Every film, series and channel in the pictures is invented and drawn for this project. Please don't replace them with real titles.
- DodoStream is a player. It comes with no content and doesn't offer any, so please don't describe it that way.
- Leave the mark as it is: no other colors, no stretching.
- DodoStream is an independent project and not affiliated with Stremio or [Simkl](https://simkl.com).
- DodoStream uses Trakt but is not endorsed or certified by Trakt. Please keep this line where you use the pictures `integrations.jpg` or `details.jpg`.

**In one sentence:** DodoStream is a free, open-source media hub for Android TV, tablets and phones that works with the add-ons you choose.

## Make the pictures again

The screens come from the real app, drawn in print size by a desktop test. That test plays no video: what the player shows is a still, and in the pictures of the anime the styled subtitles are drawn on it. You need Python 3 with Pillow and numpy (`pip install -r media/scripts/requirements.txt`). When the reference images of the screenshot tests change on `main`, a [workflow](../.github/workflows/pictures.yml) runs these steps and opens a pull request if the pictures differ.

```bash
pnpm install
pnpm test-addons --only main,live --now 2027-01-15T08:00:00Z
```

Leave the add-ons running and, in a second terminal at the root of the repository:

```bash
export DODO_MEDIA_KIT="$PWD/build/media-kit"
(cd packages/test-addons && npx tsx scripts/media-kit-artwork.ts "$DODO_MEDIA_KIT/artwork")
./gradlew :shared:desktopTest --tests '*MediaKitCapture*'
python3 media/scripts/compose.py "$DODO_MEDIA_KIT"
```

`compose.py` also takes names, such as `compose.py <folder> home tv-player`, and then builds only those.

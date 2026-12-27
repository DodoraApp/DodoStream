"""Builds every picture in media/ from the captures of the app.

    python3 media/scripts/compose.py <folder with artwork/ and captures/> [name ...]

Needs Pillow and numpy. How the folder is filled is in media/README.md.
"""

import sys
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "media"
KIT = Path(sys.argv[1]).resolve()
FONTS = ROOT / "core/designsystem/src/commonMain/composeResources/font"
INK, MUTED, BASE = "#E7EFE9", "#B3C2B8", (11, 15, 12)

# Bezel and corner radius for a picture one unit wide.
FRAMES = {
    "tv": (0.0071, 0.0133),
    "tablet": (0.0267, 0.059),
    "phone": (0.03, 0.164),
    "wide-phone": (0.0139, 0.0757),
}


# --- Devices ---------------------------------------------------------------------------------------------------------


def rounded(size, radius):
    k = 3
    mask = Image.new("L", (size[0] * k, size[1] * k))
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] * k - 1, size[1] * k - 1), radius * k, fill=255)
    return mask.resize(size, Image.LANCZOS)


def kind_of(shot):
    if shot == "phone-player":
        return "wide-phone"
    return shot.split("-")[0]


def device(shot, width):
    """A flat frame of no real make: thin metal edge, black bezel, picture."""
    bezel, radius = (round(share * width) for share in FRAMES[kind_of(shot)])
    rim = max(2, round(min(width, 1100) * 0.0045))
    image = Image.open(KIT / "captures" / f"{shot}.png").convert("RGB")
    image = image.resize((width, round(image.height * width / image.width)), Image.LANCZOS)
    w, h = image.width + 2 * (bezel + rim), image.height + 2 * (bezel + rim)
    out = Image.new("RGBA", (w, h))
    light = np.linspace(1.5, 0.6, h)[:, None, None] * np.array((58, 66, 61))[None, None, :]
    metal = Image.fromarray(np.broadcast_to(light.clip(0, 255), (h, w, 3)).astype("uint8").copy())
    out.paste(metal, (0, 0), rounded((w, h), radius))
    out.paste((5, 6, 5), (rim, rim), rounded((w - 2 * rim, h - 2 * rim), max(radius - rim, 2)))
    out.paste(image, (rim + bezel, rim + bezel), rounded(image.size, max(radius - rim - bezel, 4)))
    return out, radius


# --- Canvas ----------------------------------------------------------------------------------------------------------


def soft(image, radius):
    """A wide blur, worked out on a small copy."""
    w, h = image.size
    small = image.resize((w // 8, h // 8), Image.BOX).filter(ImageFilter.GaussianBlur(radius / 8))
    return small.resize((w, h), Image.BICUBIC)


class Canvas:
    """Places are given in units of a picture that is 1080 high (wide ones) or 1080 wide (tall ones)."""

    def __init__(self, w, h, art, center):
        self.w, self.h = w, h
        self.k = min(w, h) / 1080
        self.art = art
        glow = self.cover((w, h))
        glow = soft(glow, 0.13 * max(w, h))
        yy, xx = np.mgrid[0:h, 0:w].astype("float32")
        reach = 0.58 * max(w, h)
        dist = np.sqrt(((xx / w - center[0]) * w / reach) ** 2 + ((yy / h - center[1]) * h / reach) ** 2)
        mask = (np.clip(1 - dist, 0, 1) ** 1.25 * 0.85)[..., None]
        ground = np.array(BASE, "float32") * (1 - mask) + np.asarray(glow, "float32") * mask
        # Grain against banding.
        ground += np.random.default_rng(3).normal(0, 1.3, (h, w, 1))
        self.image = Image.fromarray(ground.clip(0, 255).astype("uint8"))

    def cover(self, size):
        art = Image.open(KIT / "artwork/backdrop" / f"{self.art}.jpg").convert("RGB")
        scale = max(size[0] / art.width, size[1] / art.height)
        art = art.resize((round(art.width * scale) + 1, round(art.height * scale) + 1))
        x, y = (art.width - size[0]) // 2, (art.height - size[1]) // 2
        return art.crop((x, y, x + size[0], y + size[1]))

    def u(self, value):
        return round(value * self.k)

    def halo(self, x, y, w, h, strength):
        """The wall behind a screen catches its light."""
        pad = self.u(65)
        light = Image.new("RGB", self.image.size)
        light.paste(self.cover((w + 2 * pad, h + 2 * pad)), (x - pad, y - pad))
        light = soft(light, self.u(84))
        self.image = ImageChops.screen(self.image, light.point(lambda v: int(v * strength)))

    def put(self, shot, width, x, y, halo=0.0):
        """A device with its top left corner at [x], [y]. It may leave the canvas."""
        frame, radius = device(shot, self.u(width))
        x, y = self.u(x), self.u(y)
        if halo:
            self.halo(x, y, frame.width, frame.height, halo)
        shade = Image.new("L", self.image.size)
        drop = self.u(16)
        ImageDraw.Draw(shade).rounded_rectangle(
            (x, y + drop, x + frame.width, y + frame.height + drop), radius, fill=205
        )
        self.image.paste((2, 4, 3), (0, 0), soft(shade, self.u(32)))
        self.image.paste(frame, (x, y), frame)

    def text(self, x, y, lines, font, size, color, leading, anchor="la"):
        draw = ImageDraw.Draw(self.image)
        face = ImageFont.truetype(str(FONTS / f"{font}.ttf"), self.u(size))
        for line in lines.split("\n"):
            draw.text((self.u(x), self.u(y)), line, color, face, anchor=anchor)
            y += size * leading
        return y

    def brand(self, x, y, height):
        """The mark with the name beside it."""
        mark = logo()
        mark = mark.resize((round(mark.width * self.u(height) / mark.height), self.u(height)), Image.LANCZOS)
        self.image.paste(mark, (self.u(x), self.u(y)), mark)
        self.text(
            x + mark.width / self.k + height * 0.23, y + height / 2, "DodoStream", "outfit_bold", height * 0.62, INK, 1, "lm"
        )

    def save(self, name, quality=92, size=None):
        path = OUT / name
        path.parent.mkdir(parents=True, exist_ok=True)
        image = self.image if size is None else self.image.resize(size, Image.LANCZOS)
        image.save(path, quality=quality, subsampling=0, optimize=True)
        return name


@lru_cache
def logo():
    mark = Image.open(KIT / "logo.png").convert("RGBA")
    return mark.crop(mark.getbbox())


# --- Features: one wide picture and one tall one for each ------------------------------------------------------------

# Devices: capture, width, x, y, light on the wall.
FEATURES = {
    "setup": dict(
        art="the-last-cartographer",
        head="Setup",
        sub="Create a profile and install an add-on.\nOn a TV you can do both\nfrom your phone.",
        wide=[
            ("tv-first-home", 1130, 730, 100, 0.6),
            ("phone-setup-name", 250, 1300, 480, 0),
            ("phone-setup-add-on", 250, 1590, 480, 0),
        ],
        tall=[
            ("tv-first-home", 1000, 34, 510, 0.6),
            ("phone-setup-name", 310, 330, 830, 0),
            ("phone-setup-add-on", 310, 690, 830, 0),
        ],
    ),
    "downloads": dict(
        art="a-quiet-orbit",
        head="Downloads",
        sub="Save films, episodes and seasons\non phones and tablets\nand watch them offline.",
        wide=[("tablet-player-orbit", 1000, 735, 150, 0.5), ("phone-downloads", 270, 1595, 425, 0)],
        tall=[("tablet-player-orbit", 960, 40, 600, 0.5), ("phone-downloads", 330, 660, 800, 0)],
    ),
    "home": dict(
        art="salt-and-static",
        head="Home",
        sub="Continue Watching, My List and\nthe catalogs of your add-ons, in rows.",
        wide=[("tv-rows", 1180, 690, 130, 0.6), ("phone-home", 262, 1590, 455, 0)],
        tall=[("tv-rows", 1130, 70, 560, 0.6), ("phone-home", 330, 660, 760, 0)],
    ),
    "details": dict(
        art="neon-monsoon",
        head="Details",
        sub="Cast, seasons and episodes.\nRatings, film series and similar\ntitles, if you turn on Trakt.",
        wide=[("tv-theme-emerald", 1160, 710, 130, 0.7), ("phone-details-more", 262, 1590, 455, 0)],
        tall=[("tv-theme-emerald", 1130, 70, 560, 0.7), ("phone-details-more", 330, 660, 760, 0)],
    ),
    "add-ons": dict(
        art="night-bus-diner",
        head="Add-ons",
        sub="Install Stremio add-ons by link.\nTheir streams appear in one list, with\nfilters for resolution and add-on.",
        wide=[("tv-streams", 1180, 690, 130, 0.7), ("phone-streams", 262, 660, 455, 0)],
        tall=[("tv-streams", 1130, -130, 560, 0.7), ("phone-streams", 330, 90, 760, 0)],
    ),
    "player": dict(
        art="the-glass-mountaineer",
        head="Player",
        sub="Chapters, skipping of intros,\nnext episode, audio tracks\nand subtitle styles.",
        wide=[("tv-player", 1100, 780, 90, 0.6), ("phone-player", 560, 1240, 755, 0)],
        tall=[("tv-player", 1000, 34, 530, 0.6), ("tablet-player", 620, 40, 985, 0), ("phone-player", 560, 480, 1060, 0)],
    ),
    "anime": dict(
        art="captain-comet-ramen",
        head="Anime",
        sub="Styled subtitles look as\ntheir makers meant them.\nOpenings and endings\ncan be skipped.",
        wide=[("tv-anime", 1130, 730, 130, 0.5), ("phone-anime", 262, 640, 455, 0)],
        tall=[("tv-anime", 1000, 34, 600, 0.5), ("phone-anime", 340, 90, 960, 0)],
    ),
    "library": dict(
        art="copper-moon-saloon",
        head="Library",
        sub="My List and History,\nboth with search and filters.",
        wide=[("tablet-library", 1000, 735, 150, 0.45), ("phone-history", 270, 1595, 425, 0)],
        tall=[("tablet-library", 960, 40, 540, 0.45), ("phone-history", 330, 660, 740, 0)],
    ),
    "profiles": dict(
        art="fathom-nine",
        head="Profiles",
        sub="Each profile has its own list, history,\nadd-ons, theme and language.\nA PIN is optional.",
        wide=[("tv-profiles", 1060, 690, 150, 0.8), ("phone-profiles", 262, 1590, 455, 0)],
        tall=[("tv-profiles", 1000, 34, 530, 0.8), ("phone-profiles", 340, 640, 985, 0)],
    ),
    "themes": dict(
        art="terminal-garden",
        head="Themes",
        sub="Emerald, Sapphire, Amethyst\nand Ember. Each profile\nhas its own.",
        wide=[
            ("tv-theme-emerald", 590, 660, 190, 0.35),
            ("tv-theme-sapphire", 590, 1284, 190, 0),
            ("tv-theme-amethyst", 590, 660, 556, 0),
            ("tv-theme-ember", 590, 1284, 556, 0),
        ],
        tall=[
            ("tv-theme-emerald", 760, 40, 490, 0.35),
            ("tv-theme-sapphire", 760, 120, 620, 0),
            ("tv-theme-amethyst", 760, 200, 750, 0),
            ("tv-theme-ember", 760, 280, 880, 0),
        ],
    ),
    "edit-home": dict(
        art="salt-and-static",
        head="Edit Home",
        sub="Move, rename and hide rows,\nseparately for each profile.",
        wide=[("tv-own-home", 1130, 690, 130, 0.6), ("phone-edit-home", 285, 1570, 410, 0)],
        tall=[("tv-own-home", 1130, 70, 560, 0.6), ("phone-edit-home", 370, 620, 820, 0)],
    ),
    "integrations": dict(
        art="the-long-ferry",
        head="Integrations",
        sub="Connect Trakt, Simkl or both.\nHistory and My List sync both ways.",
        wide=[("tablet-history", 960, 700, 130, 0.45), ("phone-connections", 380, 1450, 560, 0)],
        tall=[("tablet-history", 960, 40, 540, 0.45), ("phone-connections", 460, 540, 910, 0)],
    ),
    "privacy": dict(
        art="understory",
        head="Privacy",
        sub="No account, no ads, no tracking.\nHistory and lists stay on the device\nunless you connect Trakt or Simkl.",
        wide=[("tv-pin", 1100, 750, 130, 0.7), ("phone-library", 262, 670, 455, 0)],
        tall=[("tv-pin", 1000, 34, 560, 0.7), ("phone-library", 330, 90, 800, 0)],
    ),
    "live-tv": dict(
        art="blue-hour-getaway",
        head="Live TV",
        sub="Channels from your add-ons\nappear on Home as rows.",
        wide=[("tv-live", 1180, 700, 200, 0.7)],
        tall=[("tv-live", 1130, 60, 600, 0.7)],
    ),
}


def feature(name):
    spec = FEATURES[name]
    wide = Canvas(2560, 1440, spec["art"], (0.68, 0.42))
    for shot in spec["wide"]:
        wide.put(*shot)
    y = 540 - (94 + 24 + (spec["sub"].count("\n") + 1) * 42) / 2
    y = wide.text(98, y, spec["head"], "outfit_bold", 84, INK, 1.12)
    wide.text(100, y + 24, spec["sub"], "poppins_regular", 27, MUTED, 1.5)
    wide.brand(100, 84, 52)
    wide.save(f"features/{name}.jpg")

    tall = Canvas(1600, 2000, spec["art"], (0.5, 0.62))
    for shot in spec["tall"]:
        tall.put(*shot)
    tall.brand(70, 66, 56)
    y = tall.text(66, 172, spec["head"], "outfit_bold", 112, INK, 1.1)
    tall.text(70, y + 18, spec["sub"], "poppins_regular", 32, MUTED, 1.42)
    tall.save(f"reddit/{name}.jpg")
    return name


# --- Key visual and banners ------------------------------------------------------------------------------------------

CLAIM = "One home\nfor everything\nyou watch."
# What the banners of the current version say.
NEWS = "Version 1.1. Styled subtitles,\nand a button to skip openings."
FACTS = "Free and open source.\nFor Android TV, tablet and phone."


def key_visual():
    c = Canvas(3840, 2160, "the-last-cartographer", (0.67, 0.42))
    c.put("tv-home", 1130, 695, 115, 0.62)
    c.put("tablet-details", 525, 1005, 692)
    c.put("phone-details", 250, 1607, 474)
    c.brand(100, 270, 95)
    y = c.text(97, 425, CLAIM, "outfit_bold", 79, INK, 1.09)
    c.text(100, y + 22, FACTS, "poppins_regular", 28, MUTED, 1.46)
    c.save("key-visual.jpg", 93)
    c.save("key-visual-1080p.jpg", 90, (1920, 1080))


def key_visual_tall():
    c = Canvas(1600, 2000, "the-last-cartographer", (0.5, 0.62))
    c.put("tv-home", 1000, 34, 520, 0.62)
    c.put("tablet-details", 480, 70, 995)
    c.put("phone-details", 270, 745, 735)
    c.brand(70, 66, 66)
    y = c.text(66, 178, "One home for\neverything you watch.", "outfit_bold", 92, INK, 1.1)
    c.text(70, y + 18, FACTS, "poppins_regular", 32, MUTED, 1.42)
    c.save("reddit/cover.jpg")


def social():
    """GitHub shows it 1280 × 640 and wants less than 1 MB. Previews cut the edges, so nothing important is there."""
    c = Canvas(2560, 1280, "the-last-cartographer", (0.67, 0.42))
    c.put("tv-home", 1140, 860, 170, 0.62)
    c.put("phone-details", 280, 1770, 400)
    c.brand(120, 250, 100)
    y = c.text(116, 420, CLAIM, "outfit_bold", 88, INK, 1.09)
    c.text(120, y + 24, FACTS, "poppins_regular", 32, MUTED, 1.46)
    c.save("banners/github-social-preview.jpg", 90, (1280, 640))


def release():
    c = Canvas(3840, 1280, "captain-comet-ramen", (0.72, 0.45))
    c.put("tv-anime", 1330, 1720, 130, 0.5)
    c.put("phone-anime", 280, 1500, 420)
    c.brand(150, 300, 120)
    y = c.text(146, 480, "The Anime\nUpdate", "outfit_bold", 122, INK, 1.08)
    c.text(152, y + 28, NEWS, "poppins_regular", 36, MUTED, 1.4)
    c.save("banners/github-release.jpg", 90, (1920, 640))


def discord():
    c = Canvas(3200, 1800, "captain-comet-ramen", (0.67, 0.42))
    c.put("tv-anime", 1130, 730, 160, 0.5)
    c.put("phone-anime", 250, 640, 480)
    c.brand(100, 300, 95)
    y = c.text(97, 450, "The Anime\nUpdate", "outfit_bold", 84, INK, 1.09)
    c.text(100, y + 22, NEWS, "poppins_regular", 28, MUTED, 1.46)
    c.save("banners/discord-announcement.jpg", 90, (1600, 900))


# --- Screenshots -----------------------------------------------------------------------------------------------------

SCREENSHOTS = {
    "tv": ["setup-name", "setup-add-on", "home", "rows", "catalog", "details", "streams", "player", "anime", "library", "search", "profiles", "live", "own-home", "pin"],
    "tablet": ["home", "details", "player", "library", "history", "downloads"],
    "phone": ["setup-name", "setup-add-on", "home", "details", "series", "anime", "streams", "player", "library", "history", "downloads", "search", "profiles", "edit-home", "connections"],
}
FRAMED_WIDTH = {"tv": 1920, "tablet": 1600, "phone": 720, "wide-phone": 1440}


def screenshot(shot):
    kind, name = shot.split("-", 1)
    plain = OUT / "screenshots" / kind / f"{name}.jpg"
    framed = OUT / "screenshots" / kind / "framed" / f"{name}.webp"
    framed.parent.mkdir(parents=True, exist_ok=True)
    image = Image.open(KIT / "captures" / f"{shot}.png").convert("RGB")
    if kind == "tv":
        image = image.resize((2560, 1440), Image.LANCZOS)
    image.save(plain, quality=87, subsampling=0, optimize=True)
    device(shot, FRAMED_WIDTH[kind_of(shot)])[0].save(framed, quality=84, method=6)


def marks():
    (OUT / "logo").mkdir(parents=True, exist_ok=True)
    mark = logo()
    mark.resize((round(mark.width * 1024 / mark.height), 1024), Image.LANCZOS).save(OUT / "logo/mark.png", optimize=True)
    for name, ink in {"on-dark": INK, "on-light": "#101512"}.items():
        face = ImageFont.truetype(str(FONTS / "outfit_bold.ttf"), 248)
        small = mark.resize((round(mark.width * 400 / mark.height), 400), Image.LANCZOS)
        end = small.width + 92 + round(face.getlength("DodoStream"))
        out = Image.new("RGBA", (end + 8, 400))
        out.paste(small, (0, 0))
        # Drawn on clear ground of the same colour, so the edges do not turn dark.
        words = Image.new("L", out.size)
        ImageDraw.Draw(words).text((small.width + 92, 200), "DodoStream", 255, face, anchor="lm")
        colour = Image.new("RGBA", out.size, ink)
        colour.putalpha(words)
        Image.alpha_composite(out, colour).save(OUT / f"logo/lockup-{name}.png", optimize=True)


JOBS = {
    "key-visual": (key_visual,),
    "cover": (key_visual_tall,),
    "social": (social,),
    "release": (release,),
    "discord": (discord,),
    "logo": (marks,),
    **{name: (feature, name) for name in FEATURES},
    **{f"{kind}-{name}": (screenshot, f"{kind}-{name}") for kind, names in SCREENSHOTS.items() for name in names},
}


def run(name):
    job, *arguments = JOBS[name]
    job(*arguments)
    return name


if __name__ == "__main__":
    with ProcessPoolExecutor(4) as pool:
        for done in pool.map(run, sys.argv[2:] or JOBS):
            print(done, flush=True)

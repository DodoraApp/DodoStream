import sharp from 'sharp';

import { Artwork } from './artwork';
import { ChannelArt } from './channels';
import { Draw, escapeXml } from './draw';
import { drawStill } from './stills';
import { setTitle, Title } from './type';

const POSTER = { w: 1000, h: 1500 };
const SQUARE = { w: 1000, h: 1000 };
const WIDE = { w: 1920, h: 1080 };

/** Fine film grain, made once and laid over every picture. */
let grain: Promise<Buffer> | undefined;
const filmGrain = (): Promise<Buffer> => {
  grain ??= sharp(
    Buffer.from(
      '<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200"><filter id="g"><feTurbulence type="fractalNoise" baseFrequency="0.8" numOctaves="2" seed="11" stitchTiles="stitch"/><feColorMatrix values="0 0 0 0 0.5  0 0 0 0 0.5  0 0 0 0 0.5  1.1 0 0 0 -0.42"/></filter><rect width="200" height="200" filter="url(#g)"/></svg>'
    )
  )
    .png()
    .toBuffer();
  return grain;
};

const develop = async (svg: string, width: number, quality: number): Promise<Buffer> => {
  const picture = await sharp(Buffer.from(svg)).resize(width).removeAlpha().toBuffer();
  return sharp(picture)
    .composite([{ input: await filmGrain(), tile: true, blend: 'soft-light' }])
    .jpeg({ quality, mozjpeg: true })
    .toBuffer();
};

export interface PosterText {
  tagline?: string;
  billing?: string;
}

const billing = (a: Draw, art: Artwork, text: PosterText): string => {
  const words = text.billing;
  if (!words || art.billing === false) return '';
  const lines = words.match(/.{1,78}(\s|$)/g) ?? [];
  return lines
    .slice(0, 2)
    .map(
      (line, i) =>
        `<text x="${a.w / 2}" y="${a.h - 66 + i * 27}" text-anchor="middle" font-family="PT Sans Narrow" font-size="23" letter-spacing="2.4" fill="${art.billing ?? art.ink}" opacity="0.8">${escapeXml(line.trim().toUpperCase())}</text>`
    )
    .join('');
};

/** Cover with title, tagline and billing block, in the requested aspect ratio. */
const cover = async (
  id: string,
  art: Artwork,
  text: PosterText,
  shape: { w: number; h: number },
  width: number
): Promise<Buffer> => {
  const a = new Draw(shape.w, shape.h, id);
  art.scene(a);
  const title = await setTitle(art.title, a.w * (art.width ?? 0.82), a.h * (art.maxHeight ?? 0.24));
  const x = art.title.align === 'left' ? 80 : (a.w - title.width) / 2;
  const y =
    art.place === 'top' ? 118 : art.place === 'middle' ? a.h * 0.3 : a.h - 138 - title.height;
  a.add(`<g transform="translate(${x} ${y})">${title.markup}</g>`);
  if (text.tagline && art.tagline !== false) {
    a.add(
      `<text x="${a.w / 2}" y="${art.place === 'top' ? 76 : 84}" text-anchor="middle" font-family="PT Sans Narrow" font-size="30" letter-spacing="3" fill="${art.ink}">${escapeXml(text.tagline)}</text>`
    );
  }
  a.add(billing(a, art, text));
  return develop(a.svg(), width, 80);
};

/** Portrait cover with title, tagline and billing block. */
export const poster = async (
  id: string,
  art: Artwork,
  text: PosterText,
  width = 500
): Promise<Buffer> => cover(id, art, text, POSTER, width);

/** The poster with a slow push in and back, so it is plain to see that it moves. */
export const animatedPoster = async (
  id: string,
  art: Artwork,
  text: PosterText,
  format: 'webp' | 'gif',
  // GIF packs far worse, so it is drawn smaller.
  width = format === 'gif' ? 240 : 320
): Promise<Buffer> => {
  const still = await cover(id, art, text, POSTER, width * 2);
  const height = (width * 3) / 2;
  const frames = await Promise.all(
    Array.from({ length: 16 }, (_, i) => {
      const zoom = 1 + 0.12 * Math.sin((Math.PI * i) / 16);
      const size = { width: Math.round(width * zoom), height: Math.round(height * zoom) };
      return sharp(still)
        .resize(size)
        .extract({
          left: Math.floor((size.width - width) / 2),
          top: Math.floor((size.height - height) / 2),
          width,
          height,
        })
        .png()
        .toBuffer();
    })
  );
  const movie = sharp(frames, { join: { animated: true } });
  const options = { delay: frames.map(() => 90), loop: 0 };
  return format === 'webp'
    ? movie.webp({ ...options, quality: 60 }).toBuffer()
    : movie.gif({ ...options, colours: 128 }).toBuffer();
};

/** Square cover with the same scene and title, composed for a square card rather than cropped. */
export const squarePoster = async (
  id: string,
  art: Artwork,
  text: PosterText,
  width = 500
): Promise<Buffer> => cover(id, art, text, SQUARE, width);

/** Wide picture without any type, as the app puts its own over it. */
export const backdrop = async (id: string, art: Artwork, width = 1920): Promise<Buffer> => {
  const a = new Draw(WIDE.w, WIDE.h, id);
  art.scene(a);
  return develop(a.svg(), width, 74);
};

/** Wide cover: the wide scene with the title on the left. */
export const landscapePoster = async (id: string, art: Artwork, width = 800): Promise<Buffer> => {
  const a = new Draw(WIDE.w, WIDE.h, id);
  art.scene(a);
  a.fill(
    a.lin(
      [
        [0, '#000', 0.5],
        [0.6, '#000', 0],
      ],
      [0, 0],
      [1, 0]
    )
  );
  const title = await setTitle(
    { ...art.title, color: isDark(art.title.color) ? '#ffffff' : art.title.color },
    a.w * 0.42,
    a.h * 0.6
  );
  a.add(`<g transform="translate(110 ${(a.h - title.height) / 2})">${title.markup}</g>`);
  return develop(a.svg(), width, 80);
};

const isDark = (color: string): boolean => {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16));
  return r * 0.3 + g * 0.59 + b * 0.11 < 110;
};

/**
 * Title logo on transparent ground. The app shows it on dark pictures, so dark lettering is
 * turned light.
 */
export const logo = async (art: Artwork, width = 800): Promise<Buffer> => {
  const light = (color?: string) => (color && isDark(color) ? '#ffffff' : color);
  const title = await setTitle(
    {
      ...art.title,
      color: light(art.title.color)!,
      lines: art.title.lines.map((line) => ({ ...line, color: light(line.color) })),
    },
    width * 0.9,
    width * 0.42
  );
  const pad = width * 0.05;
  const [w, h] = [title.width + pad * 2, title.height + pad * 2];
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}"><g transform="translate(${pad} ${pad})">${title.markup}</g></svg>`;
  return sharp(Buffer.from(svg)).trim().png({ palette: true, quality: 90 }).toBuffer();
};

export const still = async (id: string, art: Artwork, episode: number): Promise<Buffer> =>
  develop(drawStill(id, art, episode).svg(), 480, 70);

const word = (channel: ChannelArt, color = channel.ink): Title => ({
  font: channel.font,
  weight: channel.weight,
  color,
  leading: 0.2,
  lines: channel.name.map((text) => ({ text, size: 'fit' as const })),
});

/** Square channel card. */
export const channelTile = async (
  id: string,
  channel: ChannelArt,
  width = 400
): Promise<Buffer> => {
  const a = new Draw(600, 600, id);
  a.fill(
    a.lin(
      [
        [0, channel.back[0]],
        [1, channel.back[1]],
      ],
      [0, 0],
      [1, 1]
    )
  );
  a.group({ transform: 'translate(300 220) scale(1.25)' }, () => channel.mark(a));
  const title = await setTitle(word(channel), 330, 150);
  a.add(
    `<g transform="translate(${(600 - title.width) / 2} ${390 + (150 - title.height) / 2})">${title.markup}</g>`
  );
  return develop(a.svg(), width, 84);
};

/** Mark and name side by side on transparent ground. */
export const channelLogo = async (id: string, channel: ChannelArt): Promise<Buffer> => {
  const a = new Draw(900, 300, id);
  a.rect(
    20,
    20,
    260,
    260,
    a.lin([
      [0, channel.back[0]],
      [1, channel.back[1]],
    ]),
    { rx: 56 }
  );
  a.group({ transform: 'translate(150 150)' }, () => channel.mark(a));
  const title = await setTitle(word(channel, '#ffffff'), 540, 210);
  a.add(`<g transform="translate(320 ${(300 - title.height) / 2})">${title.markup}</g>`);
  return sharp(Buffer.from(a.svg()))
    .trim()
    .resize(600)
    .png({ palette: true, quality: 90 })
    .toBuffer();
};

/** Studio background with the mark, large and out of focus. */
export const channelBackdrop = async (id: string, channel: ChannelArt): Promise<Buffer> => {
  const a = new Draw(WIDE.w, WIDE.h, id);
  a.fill(
    a.lin(
      [
        [0, channel.back[0]],
        [1, channel.back[1]],
      ],
      [0, 0],
      [1, 1]
    )
  );
  for (let i = 0; i < 9; i += 1) {
    const x = i * 260 - 300;
    a.poly(
      [
        [x, 0],
        [x + 120, 0],
        [x + 520, 1080],
        [x + 400, 1080],
      ],
      '#ffffff',
      { opacity: 0.035 + (i % 3) * 0.02 }
    );
  }
  a.group({ transform: 'translate(1380 520) scale(4.4)', opacity: 0.16, filter: a.blur(2) }, () =>
    channel.mark(a)
  );
  a.group({ transform: 'translate(1380 520) scale(1.9)', filter: a.shadow(0, 10, 10, 0.3) }, () =>
    channel.mark(a)
  );
  a.vignette(0.45);
  return develop(a.svg(), 1280, 74);
};

/** Square add-on logo, as shown in a list of add-ons. */
export const addonLogo = async (id: string, channel: ChannelArt): Promise<Buffer> => {
  const a = new Draw(256, 256, id);
  a.rect(
    0,
    0,
    256,
    256,
    a.lin([
      [0, channel.back[0]],
      [1, channel.back[1]],
    ]),
    { rx: 56 }
  );
  a.group({ transform: 'translate(128 128) scale(0.88)' }, () => channel.mark(a));
  return sharp(Buffer.from(a.svg())).png({ palette: true, quality: 92 }).toBuffer();
};

/**
 * The same film as another distributor would sell it: the wide scene in two inks, cropped to a
 * poster, with another title in another face.
 */
export const secondEdition = async (
  id: string,
  art: Artwork,
  name: string,
  inks: [dark: string, light: string]
): Promise<Buffer> => {
  const wide = new Draw(WIDE.w, WIDE.h, `${id}/second`);
  art.scene(wide);
  const picture = await sharp(Buffer.from(wide.svg()))
    .extract({ left: Math.round(wide.fx - 360), top: 0, width: 614, height: 1080 })
    .resize(500, 880)
    .greyscale()
    .normalise()
    .toBuffer();
  const [dark, light] = inks.map((ink) => [1, 3, 5].map((i) => parseInt(ink.slice(i, i + 2), 16)));
  const toned = await sharp(picture)
    .toColourspace('srgb')
    .linear(
      dark.map((d, i) => (light[i] - d) / 255),
      dark
    )
    .extract({ left: 0, top: 130, width: 500, height: 560 })
    .toBuffer();
  const a = new Draw(500, 750, id);
  a.fill(inks[1]);
  const words = name.split(' ');
  const lines: string[] = [];
  for (const next of words) {
    const last = lines[lines.length - 1];
    if (last && `${last} ${next}`.length <= 13) lines[lines.length - 1] = `${last} ${next}`;
    else lines.push(next);
  }
  const title = await setTitle(
    {
      font: 'Helvetica Neue',
      weight: 700,
      spacing: -30,
      align: 'left',
      leading: 0.24,
      color: inks[0],
      lines: lines.map((text) => ({ text })),
    },
    420,
    130
  );
  a.add(`<g transform="translate(36 ${572 + (150 - title.height) / 2})">${title.markup}</g>`);
  return sharp(Buffer.from(a.svg()))
    .composite([{ input: toned, left: 0, top: 0 }])
    .removeAlpha()
    .jpeg({ quality: 78, mozjpeg: true })
    .toBuffer();
};

/** Title logo that fits into a box, for the end of a trailer. */
export const compactLogo = async (art: Artwork, width: number, height: number): Promise<Buffer> =>
  sharp(await logo(art))
    .resize(width, height, { fit: 'inside' })
    .png()
    .toBuffer();

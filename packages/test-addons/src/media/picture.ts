import sharp from 'sharp';

import { Draw, escapeXml } from '../art/draw';

/** Pictures for the overlay of the clips. This ffmpeg build cannot draw text, so sharp does. */

const FONT = 'Menlo';

/** The digits 0 to 9 below each other; the clip shows one of them through a moving window. */
export const digitStrip = async (cell: number): Promise<Buffer> => {
  const digits = Array.from(
    { length: 10 },
    (_, i) =>
      `<text x="50" y="${i * 100 + 78}" text-anchor="middle" font-family="${FONT}" font-weight="700" font-size="82" fill="#fff">${i}</text>`
  ).join('');
  return sharp(
    Buffer.from(
      `<svg xmlns="http://www.w3.org/2000/svg" width="${cell}" height="${cell * 10}" viewBox="0 0 100 1000">${digits}</svg>`
    )
  )
    .png()
    .toBuffer();
};

export interface Label {
  title: string;
  episode?: string;
  /** What exactly is playing: resolution, container, language. */
  variant: string;
}

/** Everything that does not move: names, the panel behind the clock, the track of the progress bar. */
export const labelPlate = async (label: Label, width: number, height: number): Promise<Buffer> => {
  const a = new Draw(1920, 1080, 'label');
  a.shade(760, 1080, '#000000', 0.8);
  a.rect(0, 1012, 1920, 10, '#ffffff', { opacity: 0.25 });
  a.rect(80, 74, 760, 150, '#000000', { opacity: 0.62, rx: 24 });
  for (const x of [204, 390, 576]) a.circle(x + 57, 126, 8, '#fff').circle(x + 57, 168, 8, '#fff');
  const text = (y: number, size: number, words: string, opacity: number) =>
    a.add(
      `<text x="80" y="${y}" font-family="Avenir Next, Hiragino Sans, Geeza Pro" font-weight="700" font-size="${size}" fill="#fff" fill-opacity="${opacity}">${escapeXml(words)}</text>`
    );
  text(label.episode ? 880 : 930, label.title.length > 48 ? 40 : 68, label.title, 1);
  if (label.episode) text(934, 40, label.episode, 0.9);
  text(984, 32, label.variant, 0.75);
  return sharp(Buffer.from(a.svg())).resize(width, height).png().toBuffer();
};

import sharp from 'sharp';

import { escapeXml } from '../art/draw';

/** Subtitles that are pictures, as on a disc (PGS, a .sup file). ffmpeg reads them but cannot make them. */

const WIDTH = 1920;
const HEIGHT = 1080;
const BOX = { width: 1200, height: 96 };

const u16 = (value: number): number[] => [value >> 8, value & 255];

const segment = (type: number, seconds: number, body: number[]): Buffer => {
  const head = Buffer.alloc(13);
  head.write('PG', 0, 'latin1');
  head.writeUInt32BE(Math.round(seconds * 90_000), 2);
  head.writeUInt8(type, 10);
  head.writeUInt16BE(body.length, 11);
  return Buffer.concat([head, Buffer.from(body)]);
};

/** One line of colour numbers in the run lengths of the format. */
const packed = (line: Uint8Array): number[] => {
  const out: number[] = [];
  for (let at = 0; at < line.length;) {
    const colour = line[at];
    let run = 1;
    while (at + run < line.length && line[at + run] === colour && run < 0x3fff) run += 1;
    at += run;
    const long = run > 63;
    if (colour && run < 3) out.push(...Array<number>(run).fill(colour));
    else {
      const kind = (colour ? 0x80 : 0) | (long ? 0x40 : 0);
      out.push(0, ...(long ? [kind | (run >> 8), run & 255] : [kind | run]));
      if (colour) out.push(colour);
    }
  }
  return [...out, 0, 0];
};

/** White letters with a black edge: 1 is the edge, 2 the letter, 0 lets the film through. */
const picture = async (words: string): Promise<number[]> => {
  const text = `x="${BOX.width / 2}" y="70" text-anchor="middle" font-family="Georgia" font-style="italic" font-size="60"`;
  const { data } = await sharp(
    Buffer.from(
      `<svg xmlns="http://www.w3.org/2000/svg" width="${BOX.width}" height="${BOX.height}"><text ${text} fill="#fff" stroke="#000" stroke-width="8" paint-order="stroke">${escapeXml(words)}</text></svg>`
    )
  )
    .ensureAlpha()
    .raw()
    .toBuffer({ resolveWithObject: true });
  const colours = new Uint8Array(BOX.width * BOX.height).map((_, i) =>
    data[i * 4 + 3] < 128 ? 0 : data[i * 4] < 128 ? 1 : 2
  );
  return Array.from({ length: BOX.height }, (_, y) =>
    packed(colours.subarray(y * BOX.width, (y + 1) * BOX.width))
  ).flat();
};

/** Shows each line for four of every five seconds. */
export const pictureSubtitles = async (lines: string[], seconds: number): Promise<Buffer> => {
  const pictures = await Promise.all(lines.map((line) => picture(line.replaceAll('\n', ' '))));
  const place = [...u16((WIDTH - BOX.width) / 2), ...u16(HEIGHT - BOX.height - 60)];
  const size = [...u16(BOX.width), ...u16(BOX.height)];
  const out: Buffer[] = [];
  for (let i = 0; (i + 1) * 5 <= seconds; i += 1) {
    const show = i * 5 + 0.5;
    const composition = (number: number, objects: number[]) => [
      ...[...u16(WIDTH), ...u16(HEIGHT), 0x10, ...u16(number)],
      ...[objects.length ? 0x80 : 0, 0, 0, objects.length ? 1 : 0, ...objects],
    ];
    const pixels = pictures[i % pictures.length];
    const length = pixels.length + 4;
    out.push(
      segment(0x16, show, composition(i * 2, [0, 0, 0, 0, ...place])),
      segment(0x17, show, [1, 0, ...place, ...size]),
      segment(0x14, show, [0, 0, 1, 16, 128, 128, 255, 2, 235, 128, 128, 255]),
      segment(0x15, show, [
        0,
        0,
        0,
        0xc0,
        length >> 16,
        ...u16(length & 0xffff),
        ...size,
        ...pixels,
      ]),
      segment(0x80, show, []),
      segment(0x16, show + 4, composition(i * 2 + 1, [])),
      segment(0x17, show + 4, [1, 0, ...place, ...size]),
      segment(0x80, show + 4, [])
    );
  }
  return Buffer.concat(out);
};

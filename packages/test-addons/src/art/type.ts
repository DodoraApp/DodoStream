import sharp from 'sharp';

import { escapeXml } from './draw';

/** One line of a title. `size` is relative to the other lines; `fill` lines are set to full width. */
export interface TitleLine {
  text: string;
  font?: string;
  weight?: number;
  style?: 'italic';
  /** Letter spacing in thousandths of the size. */
  spacing?: number;
  /** Relative size, or `fit` to stretch the line to the width of the block. */
  size?: number | 'fit';
  color?: string;
}

export interface Title {
  lines: TitleLine[];
  font: string;
  weight?: number;
  spacing?: number;
  /** Space between lines, relative to the height of the letters. */
  leading?: number;
  align?: 'left' | 'center' | 'right';
  color: string;
  glow?: string;
  tilt?: number;
  rough?: boolean;
}

interface Extent {
  left: number;
  top: number;
  width: number;
  height: number;
}

export interface Lockup {
  /** SVG with its upper left corner at 0, 0. */
  markup: string;
  width: number;
  height: number;
}

const PROBE = 100;
const extents = new Map<string, Promise<Extent>>();

const textMarkup = (
  line: TitleLine,
  title: Title,
  size: number,
  x: number,
  y: number,
  color: string
): string => {
  const spacing = ((line.spacing ?? title.spacing ?? 0) / 1000) * size;
  return `<text x="${x.toFixed(1)}" y="${y.toFixed(1)}" font-family="${line.font ?? title.font}" font-weight="${line.weight ?? title.weight ?? 400}" font-style="${line.style ?? 'normal'}" font-size="${size.toFixed(1)}" letter-spacing="${spacing.toFixed(2)}" fill="${color}">${escapeXml(line.text)}</text>`;
};

/** Measures the visible letters, because fonts reserve very different space around them. */
const measure = (line: TitleLine, title: Title): Promise<Extent> => {
  const key = JSON.stringify([line, title.font, title.weight, title.spacing]);
  let extent = extents.get(key);
  if (!extent) {
    extent = (async () => {
      const width = 400 + line.text.length * PROBE * 1.5;
      const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="300">${textMarkup(line, title, PROBE, 100, 180, '#fff')}</svg>`;
      const { info } = await sharp(Buffer.from(svg))
        .trim({ background: { r: 0, g: 0, b: 0, alpha: 0 }, threshold: 1 })
        .toBuffer({ resolveWithObject: true });
      return {
        left: -(info.trimOffsetLeft ?? 0) - 100,
        top: -(info.trimOffsetTop ?? 0) - 180,
        width: info.width,
        height: info.height,
      };
    })();
    extents.set(key, extent);
  }
  return extent;
};

/** Sets a title as one block of the given width, or smaller if it would become too tall. */
export const setTitle = async (
  title: Title,
  maxWidth: number,
  maxHeight: number
): Promise<Lockup> => {
  const boxes = await Promise.all(title.lines.map((line) => measure(line, title)));
  const natural = title.lines.map((line, i) =>
    line.size === 'fit' ? 0 : boxes[i].width * (line.size ?? 1)
  );
  const widest = Math.max(...natural) || boxes[0].width;
  const factors = title.lines.map((line, i) =>
    line.size === 'fit' ? widest / boxes[i].width : (line.size ?? 1)
  );
  const leading = title.leading ?? 0.28;
  const reference = Math.max(...boxes.map((box, i) => box.height * factors[i]));
  const heights = boxes.map((box, i) => box.height * factors[i]);
  const total =
    heights.reduce((sum, height) => sum + height, 0) + (heights.length - 1) * leading * reference;
  const scale = Math.min(maxWidth / widest, maxHeight / total);
  const width = widest * scale;
  let y = 0;
  let markup = '';
  title.lines.forEach((line, i) => {
    const size = PROBE * factors[i] * scale;
    const box = boxes[i];
    const unit = size / PROBE;
    const free = width - box.width * unit;
    const offset = title.align === 'left' ? 0 : title.align === 'right' ? free : free / 2;
    markup += textMarkup(
      line,
      title,
      size,
      offset - box.left * unit,
      y - box.top * unit,
      line.color ?? title.color
    );
    y += box.height * unit + leading * reference * scale;
  });
  const height = total * scale;
  let result = markup;
  if (title.rough) {
    result = `<filter id="tr" x="-5%" y="-5%" width="110%" height="110%"><feTurbulence type="fractalNoise" baseFrequency="0.05" numOctaves="3" seed="3"/><feDisplacementMap in="SourceGraphic" scale="${(height * 0.03).toFixed(1)}"/></filter><g filter="url(#tr)">${result}</g>`;
  }
  if (title.glow) {
    result = `<filter id="tg" x="-40%" y="-60%" width="180%" height="220%"><feGaussianBlur stdDeviation="${(reference * scale * 0.16).toFixed(1)}"/></filter><g filter="url(#tg)" opacity="0.95">${recolor(result, title.glow)}</g>${result}`;
  }
  if (title.tilt) {
    result = `<g transform="rotate(${title.tilt} ${width / 2} ${height / 2})">${result}</g>`;
  }
  return { markup: result, width, height };
};

const recolor = (markup: string, color: string): string =>
  markup.replace(/ fill="[^"]*">/g, ` fill="${color}">`);

import { Random, random } from './random';

type Attributes = Record<string, string | number | undefined>;
type Stop = [offset: number, color: string, opacity?: number];
type Point = [x: number, y: number];

export const escapeXml = (text: string): string =>
  text.replace(/[<>&"]/g, (c) => ({ '<': '&lt;', '>': '&gt;', '&': '&amp;', '"': '&quot;' })[c]!);

const attributes = (values: Attributes): string =>
  Object.entries(values)
    .filter(([, value]) => value !== undefined)
    .map(([key, value]) => ` ${key}="${typeof value === 'number' ? round(value) : value}"`)
    .join('');

const round = (value: number): number => Math.round(value * 10) / 10;

/**
 * A drawing surface that collects SVG. Scenes are written against two formats, 1000 × 1500 for
 * posters and 1920 × 1080 for wide pictures, and place their subject at `fx`: centred on a poster,
 * right of centre on a wide picture, where the app puts text on the left.
 */
export class Draw {
  readonly tall: boolean;
  readonly fx: number;
  readonly next: Random;
  private readonly defs: string[] = [];
  private readonly body: string[] = [];
  private ids = 0;

  constructor(
    readonly w: number,
    readonly h: number,
    seed: string
  ) {
    this.tall = h > w;
    this.fx = this.tall ? w / 2 : w * 0.68;
    this.next = random(seed);
  }

  /** Random number in a range. */
  between(from: number, to: number): number {
    return from + this.next() * (to - from);
  }

  private define(markup: (id: string) => string): string {
    this.ids += 1;
    const id = `d${this.ids}`;
    this.defs.push(markup(id));
    return `url(#${id})`;
  }

  /** Linear gradient; from top to bottom unless told otherwise. */
  lin(stops: Stop[], [x1, y1]: Point = [0, 0], [x2, y2]: Point = [0, 1]): string {
    return this.define(
      (id) =>
        `<linearGradient id="${id}" x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}">${stopMarkup(stops)}</linearGradient>`
    );
  }

  /** Radial gradient relative to the shape it fills. */
  rad(stops: Stop[], cx = 0.5, cy = 0.5, r = 0.5): string {
    return this.define(
      (id) =>
        `<radialGradient id="${id}" cx="${cx}" cy="${cy}" r="${r}">${stopMarkup(stops)}</radialGradient>`
    );
  }

  blur(radius: number): string {
    return this.define(
      (id) =>
        `<filter id="${id}" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="${radius}"/></filter>`
    );
  }

  /** Roughens edges like a print block or torn paper. */
  rough(amount: number, frequency = 0.03): string {
    return this.define(
      (id) =>
        `<filter id="${id}" x="-5%" y="-5%" width="110%" height="110%"><feTurbulence type="fractalNoise" baseFrequency="${frequency}" numOctaves="3" seed="7"/><feDisplacementMap in="SourceGraphic" scale="${amount}" xChannelSelector="R" yChannelSelector="G"/></filter>`
    );
  }

  /** Soft drop shadow, for layers of cut paper. */
  shadow(dx: number, dy: number, radius: number, opacity: number): string {
    return this.define(
      (id) =>
        `<filter id="${id}" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="${dx}" dy="${dy}" stdDeviation="${radius}" flood-color="#000" flood-opacity="${opacity}"/></filter>`
    );
  }

  /** Repeating tile. */
  tile(width: number, height: number, content: string, transform = ''): string {
    return this.define(
      (id) =>
        `<pattern id="${id}" width="${width}" height="${height}" patternUnits="userSpaceOnUse" patternTransform="${transform}">${content}</pattern>`
    );
  }

  clip(content: string): string {
    return this.define((id) => `<clipPath id="${id}">${content}</clipPath>`);
  }

  mask(content: string): string {
    return this.define((id) => `<mask id="${id}">${content}</mask>`);
  }

  add(markup: string): this {
    this.body.push(markup);
    return this;
  }

  group(values: Attributes, content: () => void): this {
    this.body.push(`<g${attributes(values)}>`);
    content();
    this.body.push('</g>');
    return this;
  }

  fill(paint: string, values: Attributes = {}): this {
    return this.rect(0, 0, this.w, this.h, paint, values);
  }

  rect(x: number, y: number, w: number, h: number, fill: string, values: Attributes = {}): this {
    return this.add(
      `<rect${attributes({ x, y, width: Math.max(w, 0), height: Math.max(h, 0), fill, ...values })}/>`
    );
  }

  circle(cx: number, cy: number, r: number, fill: string, values: Attributes = {}): this {
    return this.add(`<circle${attributes({ cx, cy, r, fill, ...values })}/>`);
  }

  oval(
    cx: number,
    cy: number,
    rx: number,
    ry: number,
    fill: string,
    values: Attributes = {}
  ): this {
    return this.add(`<ellipse${attributes({ cx, cy, rx, ry, fill, ...values })}/>`);
  }

  path(d: string, fill: string, values: Attributes = {}): this {
    return this.add(`<path${attributes({ d, fill, ...values })}/>`);
  }

  stroke(d: string, stroke: string, width: number, values: Attributes = {}): this {
    return this.path(d, 'none', { stroke, 'stroke-width': width, ...values });
  }

  poly(points: Point[], fill: string, values: Attributes = {}): this {
    return this.add(
      `<polygon${attributes({ points: points.map((p) => p.map(round).join(',')).join(' '), fill, ...values })}/>`
    );
  }

  // --- Light and weather --------------------------------------------------------------------

  sky(...colors: string[]): this {
    return this.fill(this.lin(colors.map((color, i): Stop => [i / (colors.length - 1), color])));
  }

  /** Soft light around a point. */
  glow(x: number, y: number, r: number, color: string, opacity = 1): this {
    return this.circle(
      x,
      y,
      r,
      this.rad([
        [0, color, opacity],
        [0.35, color, opacity * 0.45],
        [1, color, 0],
      ])
    );
  }

  stars(count: number, bottom: number, color = '#fff', size = 2.2): this {
    for (let i = 0; i < count; i += 1) {
      this.circle(
        this.next() * this.w,
        this.next() * bottom,
        0.5 + this.next() ** 4 * size,
        color,
        {
          opacity: 0.25 + this.next() * 0.7,
        }
      );
    }
    return this;
  }

  rain(count: number, color: string, length: number, slant = 0.18, opacity = 0.3): this {
    let d = '';
    for (let i = 0; i < count; i += 1) {
      const x = this.next() * this.w * 1.2;
      const y = this.next() * this.h;
      const l = length * (0.4 + this.next());
      d += `M${round(x)} ${round(y)}l${round(-l * slant)} ${round(l)}`;
    }
    return this.stroke(d, color, 1.8, { opacity, 'stroke-linecap': 'round' });
  }

  /** Bank of fog: a stack of blurred ovals. */
  fog(y: number, height: number, color: string, opacity = 0.5): this {
    const filter = this.blur(height * 0.35);
    return this.group({ filter, opacity }, () => {
      for (let i = 0; i < 7; i += 1) {
        this.oval(
          (i / 6) * this.w,
          y + this.between(-0.3, 0.3) * height,
          this.w * this.between(0.15, 0.3),
          height * this.between(0.25, 0.6),
          color
        );
      }
    });
  }

  /** Darkens the lower or upper part so that type stays readable. */
  shade(from: number, to: number, color = '#000', opacity = 0.85): this {
    const top = Math.min(from, to);
    const down = to > from;
    return this.rect(
      0,
      top,
      this.w,
      Math.abs(to - from) + 1,
      this.lin([
        [0, color, down ? 0 : opacity],
        [1, color, down ? opacity : 0],
      ])
    );
  }

  vignette(opacity = 0.6, color = '#000'): this {
    return this.fill(
      this.rad(
        [
          [0.45, color, 0],
          [1, color, opacity],
        ],
        0.5,
        0.5,
        0.75
      )
    );
  }

  // --- Land and water -----------------------------------------------------------------------

  /** Mountain ridge by midpoint displacement, closed down to the lower edge. */
  ridge(y: number, height: number, roughness: number, fill: string, values: Attributes = {}): this {
    let line = [this.next() * height, this.next() * height, this.next() * height];
    let amount = height * 0.6;
    for (let i = 0; i < 6; i += 1) {
      const finer: number[] = [];
      for (let j = 0; j < line.length - 1; j += 1) {
        finer.push(line[j], (line[j] + line[j + 1]) / 2 + (this.next() - 0.5) * amount);
      }
      line = [...finer, line[line.length - 1]];
      amount *= roughness;
    }
    const points = line.map((v, i): Point => [(i / (line.length - 1)) * this.w, y - v]);
    return this.poly([[0, this.h], ...points, [this.w, this.h]], fill, values);
  }

  /** Rolling hills or swell. */
  swell(y: number, height: number, waves: number, fill: string, values: Attributes = {}): this {
    const phase = this.next() * 6.3;
    const second = this.next() * 6.3;
    const points: Point[] = [];
    for (let i = 0; i <= 90; i += 1) {
      const t = i / 90;
      points.push([
        t * this.w,
        y -
          height * 0.7 * Math.sin(t * waves * 6.283 + phase) -
          height * 0.3 * Math.sin(t * waves * 14 + second),
      ]);
    }
    return this.poly([[0, this.h], ...points, [this.w, this.h]], fill, values);
  }

  /** Broken light on water below a light source. */
  glitter(x: number, top: number, bottom: number, spread: number, color: string, count = 90): this {
    for (let i = 0; i < count; i += 1) {
      const t = this.next();
      const y = top + (bottom - top) * t * t;
      const width = (8 + 90 * t * t) * (0.4 + this.next());
      this.rect(
        x + (this.next() - 0.5) * spread * (0.35 + t) - width / 2,
        y,
        width,
        1.5 + 5 * t,
        color,
        { rx: 2, opacity: 0.25 + this.next() * 0.6 }
      );
    }
    return this;
  }

  /** City silhouette with lit windows. */
  skyline(
    y: number,
    height: number,
    fill: string,
    windows?: { colors: string[]; density: number }
  ): this {
    let x = -20;
    while (x < this.w) {
      const width = this.between(45, 130);
      const top = y - height * (0.35 + this.next() * 0.65);
      this.rect(x, top, width, this.h - top, fill);
      if (this.next() > 0.7) this.rect(x + width * 0.45, top - 60, 4, 60, fill);
      if (windows) {
        for (let wy = top + 14; wy < y - 10; wy += 20) {
          for (let wx = x + 8; wx < x + width - 12; wx += 15) {
            if (this.next() < windows.density) {
              const color = windows.colors[Math.floor(this.next() * windows.colors.length)];
              this.rect(wx, wy, 7, 10, color, { opacity: 0.35 + this.next() * 0.65 });
            }
          }
        }
      }
      x += width + this.between(-4, 14);
    }
    return this;
  }

  pine(x: number, y: number, height: number, fill: string, values: Attributes = {}): this {
    const points: Point[] = [[x, y - height]];
    const steps = 7;
    for (let i = 1; i <= steps; i += 1) {
      const half = (i / steps) * height * 0.24 * (0.85 + this.next() * 0.3);
      const level = y - height + (i / steps) * height * 0.93;
      points.push([x + half, level], [x + half * 0.5, level - height * 0.02]);
    }
    for (let i = steps; i >= 1; i -= 1) {
      const half = (i / steps) * height * 0.24 * (0.85 + this.next() * 0.3);
      const level = y - height + (i / steps) * height * 0.93;
      points.push([x - half * 0.5, level - height * 0.02], [x - half, level]);
    }
    this.rect(x - height * 0.015, y - height * 0.1, height * 0.03, height * 0.12, fill, values);
    return this.poly(points, fill, values);
  }

  birds(x: number, y: number, count: number, spread: number, color: string): this {
    for (let i = 0; i < count; i += 1) {
      const bx = x + (this.next() - 0.5) * spread;
      const by = y + (this.next() - 0.5) * spread * 0.45;
      const s = this.between(7, 18);
      this.stroke(
        `M${bx - s} ${by - s * 0.4}q${s * 0.6} ${-s * 0.3} ${s} ${s * 0.4}q${s * 0.4} ${-s * 0.7} ${s} ${-s * 0.4}`,
        color,
        2.6,
        { 'stroke-linecap': 'round' }
      );
    }
    return this;
  }

  // --- People -------------------------------------------------------------------------------

  /** Person seen from behind or in the dark; `x`, `y` are the feet. */
  person(
    x: number,
    y: number,
    height: number,
    fill: string,
    look: { hat?: boolean; dress?: boolean; child?: boolean; long?: boolean; bun?: boolean } = {},
    values: Attributes = {}
  ): this {
    const k = height / 100;
    const head = look.child ? 9.5 : 6.4;
    const body = look.dress
      ? 'M-3 -88C-9 -86 -11 -82 -11 -74L-7 -58C-9 -44 -15 -30 -18 -16L-5 -14L-5 0L-1 0L0 -13L1 0L5 0L5 -14L18 -16C15 -30 9 -44 7 -58L11 -74C11 -82 9 -86 3 -88Z'
      : look.long
        ? 'M-3 -88C-12 -85 -14 -81 -15 -70L-20 -14C-12 -10 -8 -10 -7 -11L-7 0L-1 0L0 -11L1 0L7 0L7 -11C8 -10 12 -10 20 -14L15 -70C14 -81 12 -85 3 -88Z'
        : 'M-3 -88C-11 -86 -13 -82 -14 -72L-15 -44L-11 -43L-10 -48L-9 0L-2 0L0 -42L2 0L9 0L10 -48L11 -43L15 -44L14 -72C13 -82 11 -86 3 -88Z';
    return this.group(
      { transform: `translate(${round(x)} ${round(y)}) scale(${k})`, ...values },
      () => {
        this.path(body, fill);
        this.oval(0, look.child ? -94 : -93, head, head * 1.18, fill);
        if (look.bun) this.circle(0, -102.5, 3.6, fill);
        if (look.hat) {
          this.oval(0, -96.5, 12, 2.2, fill);
          this.path('M-7 -97C-7 -106 -3 -106 0 -104.5C3 -106 7 -106 7 -97Z', fill);
        }
      }
    );
  }

  /** Head in profile, looking right; `x`, `y` is the centre of the head, `size` its height. */
  profile(x: number, y: number, size: number, fill: string, values: Attributes = {}): this {
    const flip = values.flip ? -1 : 1;
    const { flip: _flip, ...rest } = values;
    const k = size / 130;
    return this.group(
      {
        transform: `translate(${round(x)} ${round(y)}) scale(${k * flip} ${k}) translate(-52 -62)`,
        ...rest,
      },
      () =>
        this.path(
          'M-26 172C-20 146 14 142 17 122C18 108 12 100 6 88C-8 62 -4 28 20 11C44 -6 78 -2 88 22C91 31 88 38 89 46C90 54 99 66 102 73C103 77 97 78 95 80C94 83 98 85 97 88C96 90 93 90 93 91C94 93 97 95 95 98C93 101 91 100 91 103C91 108 91 114 82 115C73 116 66 113 63 118C60 126 62 140 82 148C100 154 110 162 114 172Z',
          fill
        )
    );
  }

  svg(): string {
    return `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${this.w}" height="${this.h}" viewBox="0 0 ${this.w} ${this.h}"><defs>${this.defs.join('')}</defs>${this.body.join('')}</svg>`;
  }
}

const stopMarkup = (stops: Stop[]): string =>
  stops
    .map(
      ([offset, color, opacity]) =>
        `<stop offset="${offset}" stop-color="${color}"${opacity === undefined ? '' : ` stop-opacity="${opacity}"`}/>`
    )
    .join('');

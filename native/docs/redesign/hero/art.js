/* eslint-disable -- sketch source: plain browser scripts that share their globals through sketches.html */
// Original artwork for the hero sketches, painted on a canvas. Every scene takes the canvas size and `fx`, the
// horizontal place of its subject (0..1), so one scene gives both the wide background and the poster.

function rng(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = Math.imul(s ^ (s >>> 15), 1 | s);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const TAU = Math.PI * 2;
const lerp = (a, b, t) => a + (b - a) * t;
const smooth = (t) => t * t * (3 - 2 * t);

function noise2(seed) {
  const r = rng(seed);
  const grid = Float32Array.from({ length: 65536 }, () => r());
  const at = (x, y) => grid[((y & 255) << 8) | (x & 255)];
  return (x, y) => {
    const xi = Math.floor(x),
      yi = Math.floor(y);
    const u = smooth(x - xi),
      v = smooth(y - yi);
    return lerp(
      lerp(at(xi, yi), at(xi + 1, yi), u),
      lerp(at(xi, yi + 1), at(xi + 1, yi + 1), u),
      v
    );
  };
}
function fbm(seed, octaves = 5) {
  const n = noise2(seed);
  return (x, y) => {
    let sum = 0,
      amp = 0.5,
      f = 1;
    for (let i = 0; i < octaves; i++) {
      sum += amp * n(x * f + i * 17, y * f + i * 31);
      amp *= 0.5;
      f *= 2.03;
    }
    return sum;
  };
}

function vertical(c, x, y, w, h, stops) {
  const g = c.createLinearGradient(0, y, 0, y + h);
  stops.forEach(([o, col]) => g.addColorStop(o, col));
  c.fillStyle = g;
  c.fillRect(x, y, w, h);
}
function glow(c, x, y, r, color, alpha = 1, mode = 'screen') {
  c.save();
  c.globalCompositeOperation = mode;
  const g = c.createRadialGradient(x, y, 0, x, y, r);
  for (let i = 0; i <= 8; i++) {
    const t = i / 8;
    g.addColorStop(t, `rgba(${color},${alpha * Math.pow(1 - t, 2.2)})`);
  }
  c.fillStyle = g;
  c.fillRect(x - r, y - r, r * 2, r * 2);
  c.restore();
}
// Clouds and fog: noise at a quarter of the size, scaled up softly.
function clouds(
  c,
  W,
  H,
  {
    seed,
    color,
    y0 = 0,
    y1 = 1,
    scale = 3,
    stretch = 3,
    low = 0.42,
    high = 0.75,
    alpha = 1,
    mode = 'source-over',
    light = null,
  }
) {
  const w = Math.ceil(W / 4),
    top = Math.floor((H * y0) / 4),
    h = Math.max(2, Math.ceil((H * (y1 - y0)) / 4));
  const layer = new OffscreenCanvas(w, h),
    lc = layer.getContext('2d');
  const img = lc.createImageData(w, h),
    n = fbm(seed, 6),
    u = H / 4;
  for (let y = 0; y < h; y++)
    for (let x = 0; x < w; x++) {
      const nx = (((x / u) * scale) / stretch) * 2,
        ny = (y / u) * scale * 2;
      const warp = n(nx * 0.7 + 40, ny * 0.7);
      const v = n(nx + warp * 1.6, ny + warp * 0.8);
      let a = Math.min(1, Math.max(0, (v - low) / (high - low)));
      a = smooth(a) * alpha * Math.sin(Math.PI * Math.min(1, Math.max(0, (y + 0.5) / h))) ** 0.7;
      let col = color;
      if (light) {
        const up = n(nx + warp * 1.6, ny - 0.18 + warp * 0.8);
        const t = Math.min(1, Math.max(0, (v - up) * 4 + 0.35));
        col = color.map((k, i) => lerp(k, light[i], t));
      }
      const i = (y * w + x) * 4;
      img.data[i] = col[0];
      img.data[i + 1] = col[1];
      img.data[i + 2] = col[2];
      img.data[i + 3] = a * 255;
    }
  lc.putImageData(img, 0, 0);
  c.save();
  c.globalCompositeOperation = mode;
  c.imageSmoothingQuality = 'high';
  c.drawImage(layer, 0, top * 4, w * 4, h * 4);
  c.restore();
}
function ridgeLine(W, seed, base, amp, freq, sharp = 1) {
  const n = fbm(seed, 6);
  const pts = [];
  for (let i = 0; i <= 320; i++) {
    const x = (i / 320) * W;
    let v = n((x / 1000) * freq + seed, seed * 0.37);
    v = 1 - Math.abs(v * 2 - 0.98) * sharp;
    pts.push([x, base - amp * v]);
  }
  return pts;
}
function fillBelow(c, pts, W, H, style) {
  c.beginPath();
  c.moveTo(0, H);
  pts.forEach(([x, y]) => c.lineTo(x, y));
  c.lineTo(W, H);
  c.closePath();
  c.fillStyle = style;
  c.fill();
}
function strokeLine(c, pts, style, width) {
  c.beginPath();
  pts.forEach(([x, y], i) => (i ? c.lineTo(x, y) : c.moveTo(x, y)));
  c.strokeStyle = style;
  c.lineWidth = width;
  c.stroke();
}
function stars(c, W, H, seed, count, maxY) {
  const r = rng(seed);
  for (let i = 0; i < count; i++) {
    const y = r() * maxY * H,
      s = r();
    c.fillStyle = `rgba(225,238,255,${(0.15 + 0.75 * s * s) * (1 - y / (maxY * H))})`;
    c.beginPath();
    c.arc(r() * W, y, H * (0.0006 + 0.0014 * s * s), 0, TAU);
    c.fill();
  }
}
function grain(c, W, H, seed, amount = 0.07) {
  const s = 256,
    layer = new OffscreenCanvas(s, s),
    lc = layer.getContext('2d'),
    img = lc.createImageData(s, s),
    r = rng(seed);
  for (let i = 0; i < img.data.length; i += 4) {
    const v = r() * 255;
    img.data[i] = img.data[i + 1] = img.data[i + 2] = v;
    img.data[i + 3] = 255;
  }
  lc.putImageData(img, 0, 0);
  c.save();
  c.globalCompositeOperation = 'overlay';
  c.globalAlpha = amount;
  c.fillStyle = c.createPattern(layer, 'repeat');
  c.fillRect(0, 0, W, H);
  c.restore();
}

const scenes = {
  // Salt & Static: a radio station on a headland, calling into the night.
  salt(c, W, H, fx, u) {
    const hz = H * 0.66;
    vertical(c, 0, 0, W, hz, [
      [0, '#050b1a'],
      [0.45, '#0d2740'],
      [0.8, '#205068'],
      [1, '#5d959a'],
    ]);
    stars(c, W, H, 4, 420, 0.55);
    const mx = (fx > 0.6 ? fx - 0.12 : 0.24) * W,
      my = H * 0.25;
    glow(c, mx, my, u * 0.6, '150,205,215', 0.55);
    c.fillStyle = '#eef6ea';
    c.beginPath();
    c.arc(mx, my, u * 0.043, 0, TAU);
    c.fill();
    c.fillStyle = 'rgba(150,180,185,.35)';
    [
      [-0.3, -0.2, 0.28],
      [0.25, 0.15, 0.2],
      [-0.05, 0.45, 0.16],
    ].forEach(([a, b, k]) => {
      c.beginPath();
      c.arc(mx + a * u * 0.043, my + b * u * 0.043, k * u * 0.043, 0, TAU);
      c.fill();
    });
    clouds(c, W, H, {
      seed: 11,
      color: [20, 48, 70],
      light: [128, 178, 186],
      y0: 0.12,
      y1: 0.66,
      scale: 2.6,
      stretch: 5,
      low: 0.46,
      high: 0.72,
      alpha: 0.85,
    });
    // Sea
    vertical(c, 0, hz, W, H - hz, [
      [0, '#4d8489'],
      [0.1, '#1f4c5c'],
      [0.45, '#0b2436'],
      [1, '#040b16'],
    ]);
    const r = rng(7);
    for (let i = 0; i < 900; i++) {
      const t = r() ** 1.6,
        y = hz + 2 + t * (H - hz),
        w = u * (0.008 + 0.09 * t) * (0.4 + r());
      const near = Math.exp(-(((r() - 0.5) * 2) ** 2)),
        off = (r() + r() + r() - 1.5) * u * (0.07 + 0.3 * t);
      const inPath = i % 2 === 0;
      const x = inPath ? mx + off : r() * W;
      c.fillStyle = inPath
        ? `rgba(225,242,230,${(0.6 - 0.35 * t) * near})`
        : `rgba(${i % 3 ? '3,12,24' : '110,165,172'},${0.2 + 0.15 * r()})`;
      c.beginPath();
      c.ellipse(x, y, w, u * (0.0007 + 0.0028 * t), 0, 0, TAU);
      c.fill();
    }
    clouds(c, W, H, {
      seed: 23,
      color: [140, 185, 190],
      y0: 0.57,
      y1: 0.76,
      scale: 3,
      stretch: 8,
      low: 0.4,
      high: 0.8,
      alpha: 0.5,
    });
    // Headland
    const sx = fx * W,
      gy = H * 0.565,
      edge = sx - u * 0.36;
    const n = fbm(31, 5),
      top = [],
      cliff = [];
    for (let i = 0; i <= 160; i++) {
      const x = lerp(edge, W + 20, i / 160);
      const rise = Math.min(1, (x - edge) / (u * 0.16));
      top.push([
        x,
        gy +
          (1 - smooth(rise)) * u * 0.05 -
          n((x / u) * 5, 1) * u * 0.028 -
          Math.max(0, x - sx - u * 0.3) * 0.12,
      ]);
    }
    for (let i = 0; i <= 50; i++) {
      const t = i / 50;
      cliff.push([
        edge - t * t * u * 0.16 + (n(t * 14, 9) - 0.5) * u * 0.055,
        lerp(top[0][1], hz + u * 0.17, t),
      ]);
    }
    c.beginPath();
    top.forEach(([x, y], i) => (i ? c.lineTo(x, y) : c.moveTo(x, y)));
    c.lineTo(W + 20, H);
    c.lineTo(cliff[50][0] + u * 0.1, H);
    [...cliff].reverse().forEach(([x, y]) => c.lineTo(x, y));
    c.closePath();
    const rock = c.createLinearGradient(0, gy, 0, H);
    rock.addColorStop(0, '#0e2430');
    rock.addColorStop(0.35, '#091824');
    rock.addColorStop(1, '#03080f');
    c.fillStyle = rock;
    c.fill();
    c.save();
    c.clip();
    for (let i = 0; i < 900; i++) {
      const x = lerp(edge - u * 0.2, W, r()),
        y = gy + r() ** 1.3 * (H - gy),
        l = u * (0.015 + r() * 0.055);
      const lit = Math.max(0, 1 - (x - edge) / (u * 0.4)) * 0.5 + 0.08;
      c.strokeStyle = i % 2 ? `rgba(118,168,172,${lit * r() * 0.6})` : `rgba(0,4,10,${0.35 * r()})`;
      c.lineWidth = u * (0.001 + r() * 0.004);
      c.beginPath();
      c.moveTo(x, y);
      c.lineTo(x - l * 0.25 + r() * l * 0.3, y + l);
      c.stroke();
    }
    c.restore();
    strokeLine(c, top, 'rgba(150,200,200,.35)', u * 0.002);
    // Surf
    for (let i = 0; i < 260; i++) {
      const t = r();
      c.fillStyle = `rgba(220,240,238,${0.28 * r()})`;
      c.beginPath();
      c.ellipse(
        cliff[50][0] + (r() - 0.6) * u * 0.3 + t * u * 0.1,
        hz + u * (0.165 + t * 0.07),
        u * 0.03 * r(),
        u * 0.003,
        0,
        0,
        TAU
      );
      c.fill();
    }
    // Radio waves
    const mastX = sx + u * 0.16,
      mastB = gy - u * 0.012,
      mastT = mastB - u * 0.44;
    c.save();
    c.lineCap = 'round';
    for (let k = 1; k <= 7; k++) {
      c.strokeStyle = `rgba(255,196,130,${0.5 * (1 - k / 8)})`;
      c.lineWidth = u * 0.0026;
      c.setLineDash([u * (0.012 + 0.012 * (k % 3)), u * 0.011, u * 0.004, u * 0.011]);
      c.beginPath();
      c.arc(mastX, mastT, u * 0.058 * k, Math.PI * 0.84, Math.PI * 1.4);
      c.stroke();
    }
    c.restore();
    // Mast
    const half = (t) => lerp(u * 0.026, u * 0.004, t);
    c.lineCap = 'round';
    for (let i = 0; i < 16; i++) {
      const a = i / 16,
        b = (i + 1) / 16,
        ya = lerp(mastB, mastT, a),
        yb = lerp(mastB, mastT, b);
      c.strokeStyle = Math.floor(i / 2) % 2 ? '#c8d6d2' : '#a83a30';
      c.lineWidth = u * 0.0034;
      c.beginPath();
      c.moveTo(mastX - half(a), ya);
      c.lineTo(mastX - half(b), yb);
      c.moveTo(mastX + half(a), ya);
      c.lineTo(mastX + half(b), yb);
      c.moveTo(mastX - half(a), ya);
      c.lineTo(mastX + half(b), yb);
      c.moveTo(mastX + half(a), ya);
      c.lineTo(mastX - half(b), yb);
      c.moveTo(mastX - half(b), yb);
      c.lineTo(mastX + half(b), yb);
      c.stroke();
    }
    c.strokeStyle = 'rgba(170,200,200,.3)';
    c.lineWidth = u * 0.0012;
    [-0.26, -0.15, 0.17, 0.3].forEach((d) => {
      c.beginPath();
      c.moveTo(mastX, lerp(mastB, mastT, Math.abs(d) > 0.2 ? 0.9 : 0.55));
      c.lineTo(mastX + d * u, gy + u * 0.01);
      c.stroke();
    });
    c.beginPath();
    c.moveTo(mastX, mastT);
    c.lineTo(mastX, mastT - u * 0.05);
    c.strokeStyle = '#c8d6d2';
    c.lineWidth = u * 0.003;
    c.stroke();
    [
      [mastT - u * 0.05, 1],
      [lerp(mastB, mastT, 0.5), 0.6],
    ].forEach(([y, k]) => {
      glow(c, mastX, y, u * 0.11 * k, '255,70,50', 0.95);
      c.fillStyle = '#ffd0c0';
      c.beginPath();
      c.arc(mastX, y, u * 0.0055, 0, TAU);
      c.fill();
    });
    // Station
    const bx = sx - u * 0.13,
      bw = u * 0.2,
      bh = u * 0.062,
      by = gy - u * 0.008;
    glow(c, bx + bw * 0.45, by - bh * 0.4, u * 0.3, '255,165,80', 0.55);
    c.fillStyle = '#0c1a22';
    c.fillRect(bx, by - bh, bw, bh + u * 0.02);
    c.fillStyle = '#081219';
    c.beginPath();
    c.moveTo(bx - u * 0.012, by - bh);
    c.lineTo(bx + u * 0.03, by - bh - u * 0.042);
    c.lineTo(bx + bw - u * 0.03, by - bh - u * 0.042);
    c.lineTo(bx + bw + u * 0.012, by - bh);
    c.fill();
    c.strokeStyle = 'rgba(160,205,205,.5)';
    c.lineWidth = u * 0.0018;
    c.beginPath();
    c.moveTo(bx - u * 0.012, by - bh);
    c.lineTo(bx + u * 0.03, by - bh - u * 0.042);
    c.lineTo(bx + bw - u * 0.03, by - bh - u * 0.042);
    c.stroke();
    c.fillStyle = '#081219';
    c.fillRect(bx + bw * 0.22, by - bh - u * 0.07, u * 0.014, u * 0.035);
    [
      [0.08, 0.17],
      [0.31, 0.17],
      [0.54, 0.17],
    ].forEach(([a, w]) => {
      c.fillStyle = '#ffc36b';
      c.fillRect(bx + bw * a, by - bh * 0.74, bw * w, bh * 0.4);
      c.fillStyle = '#fff0c4';
      c.fillRect(bx + bw * a, by - bh * 0.5, bw * w, bh * 0.16);
      c.fillStyle = '#0c1a22';
      c.fillRect(bx + bw * (a + w / 2) - u * 0.001, by - bh * 0.74, u * 0.002, bh * 0.4);
    });
    c.fillStyle = '#0a141b';
    c.beginPath();
    c.arc(bx + bw * 0.39, by - bh * 0.42, u * 0.0085, 0, TAU);
    c.fill();
    c.fillRect(bx + bw * 0.345, by - bh * 0.42, bw * 0.09, bh * 0.09);
    c.fillStyle = '#ffb45c';
    c.fillRect(bx + bw * 0.82, by - bh * 0.72, bw * 0.1, bh * 0.72);
    // Light on the grass, and someone at the edge
    c.save();
    c.globalCompositeOperation = 'screen';
    for (let i = 0; i < 140; i++) {
      const x = bx + (r() * 1.5 - 0.25) * bw;
      c.strokeStyle = `rgba(255,170,90,${0.4 * r()})`;
      c.lineWidth = u * 0.0012;
      c.beginPath();
      c.moveTo(x, by + u * (0.004 + r() * 0.03));
      c.lineTo(x + u * 0.003, by + u * (-0.004 + r() * 0.02));
      c.stroke();
    }
    c.restore();
    person(c, edge + u * 0.075, gy + u * 0.004, u * 0.052, '#040a10');
    glow(c, edge + u * 0.063, gy - u * 0.022, u * 0.05, '255,210,140', 0.9);
    // Foreground rocks
    const front = ridgeLine(W, 5, H * 1.0, H * 0.075, 5, 2);
    fillBelow(c, front, W, H, '#02060c');
  },

  // The Last Cartographer: the land turns into its own map.
  carto(c, W, H, fx, u) {
    vertical(c, 0, 0, W, H * 0.8, [
      [0, '#17303d'],
      [0.3, '#4a6a66'],
      [0.55, '#c98a52'],
      [0.75, '#f0b265'],
      [1, '#f8d79a'],
    ]);
    const sx = (fx + (fx > 0.6 ? -0.03 : 0)) * W,
      sy = H * 0.36;
    clouds(c, W, H, {
      seed: 8,
      color: [190, 105, 66],
      light: [255, 214, 150],
      y0: 0,
      y1: 0.55,
      scale: 2.4,
      stretch: 6,
      low: 0.45,
      high: 0.75,
      alpha: 0.75,
    });
    glow(c, sx, sy, u * 0.85, '255,190,110', 0.7);
    c.fillStyle = '#ffeec6';
    c.beginPath();
    c.arc(sx, sy, u * 0.165, 0, TAU);
    c.fill();
    // Survey rings around the sun
    c.strokeStyle = 'rgba(255,240,205,.42)';
    [0.2, 0.245, 0.33].forEach((k, i) => {
      c.lineWidth = u * (i === 1 ? 0.0035 : 0.0015);
      c.setLineDash(i === 1 ? [u * 0.002, u * 0.0205] : []);
      c.beginPath();
      c.arc(sx, sy, u * k, 0, TAU);
      c.stroke();
    });
    c.setLineDash([]);
    const layers = [
      { s: 3, b: 0.66, a: 0.3, f: 2.4, col: ['#dba069', '#eec184'], line: 0.0 },
      { s: 14, b: 0.72, a: 0.27, f: 2.8, col: ['#b8704c', '#dba06a'], line: 0.1 },
      { s: 27, b: 0.81, a: 0.25, f: 2.3, col: ['#84483a', '#b96f4c'], line: 0.22 },
      { s: 38, b: 0.92, a: 0.22, f: 1.9, col: ['#4b2c30', '#83483a'], line: 0.34 },
    ];
    const k = 1000 / u; // same mountain size at every canvas size
    layers.forEach((l) => {
      const pts = ridgeLine(W * k, l.s, H * l.b, H * l.a, l.f, 1.7).map(([x, y]) => [x / k, y]);
      const g = c.createLinearGradient(0, H * (l.b - l.a), 0, H * (l.b + 0.1));
      g.addColorStop(0, l.col[0]);
      g.addColorStop(1, l.col[1]);
      fillBelow(c, pts, W, H, g);
      strokeLine(c, pts, 'rgba(255,226,170,.55)', u * 0.0017);
      if (l.line)
        for (let j = 1; j < 26; j++) {
          const d = j * u * 0.0155;
          const soft = pts.map(([x, y], i) => {
            let s = 0,
              m = 0;
            for (let q = -j * 2; q <= j * 2; q += 2) {
              const p = pts[i + q];
              if (p) {
                s += p[1];
                m++;
              }
            }
            return [x, s / m + d];
          });
          strokeLine(
            c,
            soft,
            `rgba(255,226,176,${l.line * (1 - j / 27) * (j % 5 ? 0.75 : 1.5)})`,
            u * (j % 5 ? 0.0011 : 0.0021)
          );
        }
      clouds(c, W, H, {
        seed: l.s + 50,
        color: [250, 205, 145],
        y0: l.b - 0.12,
        y1: l.b + 0.1,
        scale: 2,
        stretch: 9,
        low: 0.4,
        high: 0.8,
        alpha: 0.45,
      });
    });
    // Near ridge with contour lines as ground
    const near = [],
      n = fbm(77, 5),
      px = fx * W;
    for (let i = 0; i <= 320; i++) {
      const x = (i / 320) * W,
        d = (x - px) / u;
      near.push([
        x,
        H * 0.8 +
          d * d * u * 0.34 -
          n((x / u) * 4, 3) * u * 0.025 +
          Math.max(0, -d - 0.5) * u * 0.02,
      ]);
    }
    fillBelow(c, near, W, H, '#1d1620');
    for (let j = 1; j < 14; j++)
      strokeLine(
        c,
        near.map(([x, y]) => [
          x,
          y + j * u * 0.021 + Math.sin((x / u) * 7 + j * 0.5) * u * 0.004 * j * 0.5,
        ]),
        `rgba(240,170,110,${(0.42 - j * 0.027) * (j % 4 ? 0.6 : 1.2)})`,
        u * (j % 4 ? 0.0012 : 0.0022)
      );
    strokeLine(c, near, 'rgba(255,205,140,.7)', u * 0.002);
    // Route
    c.save();
    c.setLineDash([u * 0.012, u * 0.011]);
    c.strokeStyle = '#ff7f57';
    c.lineWidth = u * 0.0042;
    c.lineCap = 'round';
    c.beginPath();
    c.moveTo(px + u * 0.015, H * 0.795);
    c.bezierCurveTo(px + u * 0.16, H * 0.86, px - u * 0.2, H * 0.9, px + u * 0.06, H * 1.02);
    c.stroke();
    c.restore();
    traveller(c, px, H * 0.797, u * 0.215, '#140e17');
    c.strokeStyle = 'rgba(40,24,30,.75)';
    c.lineWidth = u * 0.0028;
    c.lineCap = 'round';
    [
      [-0.42, 0.17, 1],
      [-0.36, 0.14, 0.7],
      [-0.33, 0.19, 0.6],
      [0.3, 0.12, 0.8],
    ].forEach(([dx, y, s]) => {
      const x = sx + dx * u,
        w = u * 0.016 * s;
      c.beginPath();
      c.moveTo(x - w, H * y - w * 0.4);
      c.quadraticCurveTo(x - w * 0.3, H * y - w * 0.7, x, H * y);
      c.quadraticCurveTo(x + w * 0.3, H * y - w * 0.7, x + w, H * y - w * 0.4);
      c.stroke();
    });
  },

  // Neon Monsoon: a flooded street under signs nobody can read any more.
  neon(c, W, H, fx, u) {
    const vx = fx * W,
      vy = H * 0.6,
      r = rng(91);
    vertical(c, 0, 0, W, H, [
      [0, '#0b0620'],
      [0.35, '#2a0f45'],
      [0.6, '#7a2768'],
      [1, '#0a0618'],
    ]);
    glow(c, vx, vy - u * 0.05, u * 0.75, '255,90,150', 0.75);
    glow(c, vx, vy, u * 0.3, '255,190,170', 0.8);
    clouds(c, W, H, {
      seed: 5,
      color: [70, 25, 90],
      light: [225, 80, 150],
      y0: 0,
      y1: 0.6,
      scale: 2.2,
      stretch: 3,
      low: 0.42,
      high: 0.78,
      alpha: 0.6,
    });
    const hues = ['255,64,150', '60,225,235', '255,176,60', '150,110,255', '255,80,90'];
    const side = (dir) => {
      const reach = dir < 0 ? vx : W - vx,
        count = 9;
      for (let i = count - 1; i >= 0; i--) {
        // i = 0 is the nearest building
        const t0 = Math.pow(0.66, i),
          t1 = Math.pow(0.66, i + 1),
          span = Math.max(reach, u * 0.5) * 1.06;
        const xa = vx + dir * (u * 0.045 + span * t0),
          xb = vx + dir * (u * 0.045 + span * t1);
        const top = vy - u * (0.1 + 0.85 * t0) * (0.72 + 0.5 * r()),
          bottom = vy + u * 0.3 * t1 + u * 0.012;
        const depth = i / count,
          x = Math.min(xa, xb),
          w = Math.abs(xa - xb) + 1;
        const mix = (a, b) => Math.round(lerp(a, b, depth * 0.85));
        const g = c.createLinearGradient(0, top, 0, bottom);
        g.addColorStop(0, `rgb(${mix(13, 92)},${mix(8, 32)},${mix(32, 96)})`);
        g.addColorStop(1, `rgb(${mix(26, 170)},${mix(12, 62)},${mix(48, 124)})`);
        c.fillStyle = g;
        c.fillRect(x, top, w, H - top);
        const cell = u * (0.034 * t0 + 0.005),
          cw = cell * 0.62;
        for (let y = top + cell; y < bottom - cell * 1.5; y += cell * 1.35)
          for (let xx = x + cell * 0.5; xx < x + w - cw; xx += cell) {
            const q = r();
            if (q < 0.34) {
              c.fillStyle = `rgba(${q < 0.07 ? '110,225,235' : q < 0.12 ? '255,120,170' : '255,205,130'},${0.2 + 0.6 * r()})`;
              c.fillRect(xx, y, cw, cell * 0.72);
            }
          }
        c.fillStyle = `rgba(255,130,190,${0.1 + 0.22 * depth})`;
        c.fillRect(dir < 0 ? x + w - u * 0.003 : x, top, u * 0.003, bottom - top);
        if (i < 7) {
          const signs = i < 3 ? 2 : 1;
          for (let s = 0; s < signs; s++) {
            const sw = u * (0.075 * t0 + 0.012),
              sh = sw * (2 + r() * 1.7),
              hue = hues[Math.floor(r() * 5)];
            const sxx = dir < 0 ? x + w - sw * 0.35 : x - sw * 0.65,
              syy = lerp(top + sw, bottom - sh - u * 0.08 * t0, 0.25 + s * 0.4 + r() * 0.25);
            sign(c, sxx, syy, sw, sh, hue, r, u);
          }
        }
      }
    };
    side(-1);
    side(1);
    // Cables
    c.strokeStyle = 'rgba(8,4,20,.8)';
    c.lineWidth = u * 0.002;
    for (let i = 0; i < 6; i++) {
      const y = H * (0.08 + 0.07 * i);
      c.beginPath();
      c.moveTo(vx - u * (0.75 - i * 0.09), y - u * 0.03 * r());
      c.quadraticCurveTo(vx, y + u * (0.09 - i * 0.008), vx + u * (0.75 - i * 0.09), y);
      c.stroke();
    }
    // The wet street mirrors everything
    const gy = vy + u * 0.035;
    const copy = new OffscreenCanvas(W, H);
    copy.getContext('2d').drawImage(c.canvas, 0, 0);
    c.save();
    c.beginPath();
    c.rect(0, gy, W, H - gy);
    c.clip();
    c.fillStyle = '#0a0518';
    c.fillRect(0, gy, W, H);
    const wob = fbm(17, 4);
    for (let y = Math.floor(gy); y < H; y += 2) {
      const d = (y - gy) / (H - gy),
        shift = (wob((y / u) * 60, 1) - 0.48) * u * (0.012 + 0.09 * d);
      const src = gy - (y - gy) * 1.35;
      if (src > 1) {
        c.globalAlpha = lerp(0.85, 0.42, d);
        c.drawImage(copy, 0, src, W, 2, shift, y, W, 2.4);
      }
    }
    c.globalAlpha = 1;
    for (let i = 0; i < 420; i++) {
      const t = r(),
        y = gy + t * t * (H - gy),
        x = r() * W;
      c.fillStyle = i % 3 ? `rgba(6,3,18,${0.4 * r()})` : `rgba(255,170,215,${0.22 * r()})`;
      c.beginPath();
      c.ellipse(x, y, u * (0.01 + 0.08 * t) * r(), u * (0.0008 + 0.003 * t), 0, 0, TAU);
      c.fill();
    }
    c.restore();
    vertical(c, 0, gy - u * 0.02, W, u * 0.05, [
      [0, 'rgba(255,130,170,0)'],
      [0.5, 'rgba(255,150,180,.4)'],
      [1, 'rgba(255,130,170,0)'],
    ]);
    // Figure with an umbrella
    const px = vx + u * 0.02,
      py = vy + u * 0.19,
      s = u * 0.27;
    c.save();
    c.globalAlpha = 0.5;
    c.translate(0, py * 2 + u * 0.004);
    c.scale(1, -1);
    umbrella(c, px, py, s, '#08040f');
    c.restore();
    glow(c, px, py - s * 0.55, u * 0.2, '255,130,180', 0.4);
    umbrella(c, px, py, s, '#08040f');
    // Rain
    c.save();
    c.globalCompositeOperation = 'screen';
    for (let i = 0; i < 620; i++) {
      const x = r() * W * 1.1,
        y = r() * H,
        l = u * (0.02 + 0.07 * r());
      c.strokeStyle = `rgba(215,205,255,${0.05 + 0.2 * r() * r()})`;
      c.lineWidth = u * (0.0006 + 0.0012 * r());
      c.beginPath();
      c.moveTo(x, y);
      c.lineTo(x - l * 0.16, y + l);
      c.stroke();
    }
    c.restore();
  },

  // Moth Season: one porch lamp, and everything that comes to it.
  moth(c, W, H, fx, u) {
    vertical(c, 0, 0, W, H, [
      [0, '#120d20'],
      [0.4, '#2c1a34'],
      [0.72, '#6a3440'],
      [0.86, '#a9583f'],
      [1, '#2a141c'],
    ]);
    stars(c, W, H, 13, 200, 0.5);
    clouds(c, W, H, {
      seed: 61,
      color: [66, 34, 58],
      light: [190, 96, 80],
      y0: 0.3,
      y1: 0.9,
      scale: 2.6,
      stretch: 7,
      low: 0.44,
      high: 0.75,
      alpha: 0.8,
    });
    const lx = fx * W,
      ly = H * 0.43,
      r = rng(29);
    const hill = ridgeLine(W, 9, H * 0.88, H * 0.1, (2 * u) / 1000, 1.2);
    fillBelow(c, hill, W, H, '#1c0f1a');
    // House
    const hx = lx - u * 0.62,
      hy = H * 0.845;
    c.fillStyle = '#120a14';
    c.fillRect(hx, hy - u * 0.075, u * 0.13, u * 0.1);
    c.beginPath();
    c.moveTo(hx - u * 0.015, hy - u * 0.075);
    c.lineTo(hx + u * 0.065, hy - u * 0.145);
    c.lineTo(hx + u * 0.145, hy - u * 0.075);
    c.fill();
    c.fillRect(hx + u * 0.095, hy - u * 0.15, u * 0.016, u * 0.06);
    glow(c, hx + u * 0.045, hy - u * 0.03, u * 0.09, '255,180,90', 0.7);
    c.fillStyle = '#ffc878';
    c.fillRect(hx + u * 0.03, hy - u * 0.05, u * 0.026, u * 0.032);
    glow(c, lx, ly, u * 0.95, '255,150,70', 0.75);
    glow(c, lx, ly, u * 0.42, '255,205,130', 0.9);
    c.strokeStyle = 'rgba(255,214,150,.13)';
    c.lineWidth = u * 0.0016;
    [0.3, 0.36, 0.43, 0.51].forEach((k) => {
      c.beginPath();
      c.arc(lx, ly, u * k, 0, TAU);
      c.stroke();
    });
    c.fillStyle = '#ffe9b8';
    c.beginPath();
    c.arc(lx, ly, u * 0.235, 0, TAU);
    c.fill();
    glow(c, lx, ly, u * 0.22, '255,255,240', 0.8);
    // Small moths around the lamp
    for (let i = 0; i < 46; i++) {
      const a = r() * TAU,
        d = u * (0.26 + 0.5 * r() ** 1.3),
        x = lx + Math.cos(a) * d,
        y = ly + Math.sin(a) * d * 0.85,
        s = u * (0.012 + 0.034 * r() ** 2);
      moth(
        c,
        x,
        y,
        s,
        a + Math.PI / 2 + r(),
        0.45 + 0.55 * r(),
        d < u * 0.42 ? '#7a3f2c' : '#d99a66',
        d < u * 0.42 ? '#4a221e' : '#8a4a3a',
        false
      );
    }
    moth(c, lx, ly, u * 0.27, 0.12, 1, '#8a4430', '#3a1a20', true);
    // Grass
    for (let i = 0; i < (W / u) * 420; i++) {
      const x = r() * W,
        h = u * (0.04 + 0.13 * r() ** 2),
        b = H * 1.01,
        lit = Math.exp(-(((x - lx) / (u * 0.5)) ** 2));
      c.strokeStyle =
        i % 4 === 0
          ? `rgba(${lerp(90, 230, lit)},${lerp(45, 130, lit)},${lerp(50, 70, lit)},.6)`
          : '#0e0710';
      c.lineWidth = u * (0.0015 + 0.0025 * r());
      c.beginPath();
      c.moveTo(x, b);
      c.quadraticCurveTo(x, b - h * 0.6, x + (r() - 0.5) * h * 0.7, b - h);
      c.stroke();
    }
  },

  // Small Hours Ferry
  ferry(c, W, H, fx, u) {
    const hz = H * 0.6,
      x = fx * W,
      r = rng(3);
    vertical(c, 0, 0, W, hz, [
      [0, '#0a1c1c'],
      [0.6, '#1f5148'],
      [1, '#8cc0a0'],
    ]);
    glow(c, x, hz - u * 0.12, u * 0.9, '190,235,190', 0.5);
    c.fillStyle = '#e9f5d2';
    c.beginPath();
    c.arc(x, hz - u * 0.2, u * 0.27, 0, TAU);
    c.fill();
    clouds(c, W, H, {
      seed: 71,
      color: [30, 78, 70],
      light: [150, 200, 165],
      y0: 0.15,
      y1: 0.66,
      scale: 2.4,
      stretch: 8,
      low: 0.45,
      high: 0.7,
      alpha: 0.8,
    });
    vertical(c, 0, hz, W, H - hz, [
      [0, '#6fa78f'],
      [0.12, '#25584e'],
      [1, '#04100f'],
    ]);
    const y = hz + u * 0.055,
      w = u * 0.6;
    const lights = [];
    c.fillStyle = '#071413';
    c.beginPath();
    c.moveTo(x - w / 2, y - u * 0.05);
    c.lineTo(x + w / 2 + u * 0.05, y - u * 0.062);
    c.lineTo(x + w / 2 - u * 0.02, y + u * 0.03);
    c.lineTo(x - w / 2 + u * 0.03, y + u * 0.03);
    c.fill();
    c.fillRect(x - w * 0.42, y - u * 0.1, w * 0.8, u * 0.055);
    c.fillRect(x - w * 0.34, y - u * 0.145, w * 0.6, u * 0.05);
    c.fillRect(x + w * 0.08, y - u * 0.185, w * 0.14, u * 0.045);
    c.fillRect(x - w * 0.2, y - u * 0.215, u * 0.05, u * 0.08);
    for (let i = 0; i < 17; i++) lights.push([x - w * 0.4 + i * w * 0.046, y - u * 0.082]);
    for (let i = 0; i < 12; i++) lights.push([x - w * 0.32 + i * w * 0.047, y - u * 0.128]);
    lights.forEach(([a, b]) => {
      c.fillStyle = r() < 0.85 ? '#ffd98a' : '#3a3a28';
      c.fillRect(a, b, u * 0.014, u * 0.016);
    });
    glow(c, x, y - u * 0.09, u * 0.4, '255,200,110', 0.45);
    for (let i = 0; i < 520; i++) {
      const t = r(),
        yy = y + u * 0.035 + t * t * (H - y),
        warm = i % 2;
      c.fillStyle = warm
        ? `rgba(255,205,120,${0.55 * (1 - t) * r()})`
        : `rgba(3,14,13,${0.5 * r()})`;
      c.beginPath();
      c.ellipse(
        warm ? x + (r() - 0.5) * w : r() * W,
        yy,
        u * (0.008 + 0.05 * t),
        u * (0.001 + 0.003 * t),
        0,
        0,
        TAU
      );
      c.fill();
    }
    clouds(c, W, H, {
      seed: 72,
      color: [170, 210, 180],
      y0: 0.5,
      y1: 0.78,
      scale: 2,
      stretch: 8,
      low: 0.42,
      high: 0.85,
      alpha: 0.55,
    });
  },

  // A Field Guide to Thunder
  thunder(c, W, H, fx, u) {
    const x = fx * W,
      hz = H * 0.74,
      r = rng(44);
    vertical(c, 0, 0, W, hz, [
      [0, '#161a33'],
      [0.5, '#3b4166'],
      [0.85, '#a98a86'],
      [1, '#f0c98c'],
    ]);
    clouds(c, W, H, {
      seed: 101,
      color: [24, 26, 52],
      light: [170, 160, 190],
      y0: -0.1,
      y1: 0.72,
      scale: 1.9,
      stretch: 1.6,
      low: 0.33,
      high: 0.55,
      alpha: 1,
    });
    clouds(c, W, H, {
      seed: 104,
      color: [40, 40, 74],
      light: [230, 205, 205],
      y0: 0.1,
      y1: 0.62,
      scale: 3.4,
      stretch: 1.8,
      low: 0.48,
      high: 0.62,
      alpha: 0.9,
    });
    const bolt = (x0, y0, x1, y1, d, w) => {
      let pts = [
        [x0, y0],
        [x1, y1],
      ];
      for (let k = 0; k < 6; k++) {
        const q = [pts[0]];
        for (let i = 1; i < pts.length; i++) {
          const [a, b] = [pts[i - 1], pts[i]];
          q.push(
            [(a[0] + b[0]) / 2 + (r() - 0.5) * d, (a[1] + b[1]) / 2 + (r() - 0.5) * d * 0.3],
            b
          );
        }
        pts = q;
        d *= 0.55;
      }
      strokeLine(c, pts, 'rgba(190,190,255,.35)', w * 4);
      strokeLine(c, pts, '#fdf8ff', w);
      return pts;
    };
    glow(c, x + u * 0.1, H * 0.3, u * 0.6, '205,195,255', 0.8);
    c.lineJoin = 'round';
    const main = bolt(x + u * 0.08, H * 0.24, x + u * 0.2, hz, u * 0.24, u * 0.006);
    [16, 28, 40].forEach((i, k) =>
      bolt(
        main[i][0],
        main[i][1],
        main[i][0] + u * (k % 2 ? 0.22 : -0.2),
        main[i][1] + u * 0.2,
        u * 0.1,
        u * 0.0025
      )
    );
    glow(c, x + u * 0.2, hz, u * 0.3, '255,235,220', 0.8);
    vertical(c, 0, hz, W, H - hz, [
      [0, '#d59a4c'],
      [0.3, '#96602f'],
      [1, '#24140f'],
    ]);
    c.fillStyle = '#17131d';
    c.fillRect(x - u * 0.228, hz - u * 0.11, u * 0.014, u * 0.13);
    for (let i = 0; i < 70; i++) {
      c.beginPath();
      c.arc(
        x - u * 0.22 + (r() + r() - 1) * u * 0.12,
        hz - u * 0.16 + (r() + r() - 1) * u * 0.085,
        u * (0.015 + 0.02 * r()),
        0,
        TAU
      );
      c.fill();
    }
    for (let i = 0; i < (W / u) * 1100; i++) {
      const t = r() ** 0.7,
        xx = r() * W,
        y = hz + t * (H - hz) * 1.1,
        h = u * (0.012 + 0.09 * t);
      c.strokeStyle = ['#f1c067', '#a86c33', '#5a3520', '#d9964a'][i % 4];
      c.globalAlpha = 0.3 + 0.5 * r();
      c.lineWidth = u * (0.0008 + 0.0028 * t);
      c.beginPath();
      c.moveTo(xx, y);
      c.quadraticCurveTo(xx, y - h * 0.7, xx + h * 0.28, y - h);
      c.stroke();
    }
    c.globalAlpha = 1;
  },

  // Glasshouse Nine
  glasshouse(c, W, H, fx, u) {
    const x = fx * W,
      b = H * 0.76,
      r = rng(12),
      w = u * 0.56,
      h = u * 0.25,
      roof = u * 0.2;
    vertical(c, 0, 0, W, H, [
      [0, '#0c1330'],
      [0.6, '#2b3f73'],
      [0.78, '#7790b8'],
      [1, '#c5d3e6'],
    ]);
    stars(c, W, H, 5, 260, 0.6);
    const k = 1000 / u,
      pines = rng(8);
    for (let layer = 0; layer < 2; layer++)
      for (let i = 0; i < (W / u) * 26; i++) {
        const px = pines() * W,
          ph = u * (0.16 + 0.16 * pines()) * (layer ? 1 : 0.8),
          by = b + u * 0.01;
        c.fillStyle = layer ? '#101b36' : '#22335f';
        for (let t = 0; t < 4; t++) {
          const q = t / 4;
          c.beginPath();
          c.moveTo(px, by - ph);
          c.lineTo(px - ph * 0.2 * (q + 0.3), by - ph * (1 - q - 0.28));
          c.lineTo(px + ph * 0.2 * (q + 0.3), by - ph * (1 - q - 0.28));
          c.fill();
        }
      }
    vertical(c, 0, b, W, H - b, [
      [0, '#8fa6c8'],
      [1, '#dfe8f2'],
    ]);
    glow(c, x, b - h * 0.6, u * 0.8, '215,245,130', 0.6);
    const shape = () => {
      c.beginPath();
      c.moveTo(x - w / 2, b);
      c.lineTo(x - w / 2, b - h);
      c.lineTo(x, b - h - roof);
      c.lineTo(x + w / 2, b - h);
      c.lineTo(x + w / 2, b);
      c.closePath();
    };
    shape();
    const g = c.createLinearGradient(0, b - h - roof, 0, b);
    g.addColorStop(0, '#d9ef9a');
    g.addColorStop(1, '#f7f6b4');
    c.fillStyle = g;
    c.fill();
    c.save();
    c.clip();
    for (let i = 0; i < 26; i++) {
      const px = x + (r() - 0.5) * w,
        ph = u * (0.1 + 0.24 * r()),
        col = ['#1f5a3c', '#2f7a48', '#17452f', '#4d9450'][i % 4];
      c.strokeStyle = col;
      c.fillStyle = col;
      c.lineWidth = u * 0.004;
      c.beginPath();
      c.moveTo(px, b);
      c.lineTo(px, b - ph);
      c.stroke();
      for (let j = 0; j < 9; j++) {
        const a = -Math.PI / 2 + (j - 4) * 0.36,
          l = u * (0.05 + 0.05 * r());
        c.beginPath();
        c.ellipse(
          px + Math.cos(a) * l * 0.55,
          b - ph + Math.sin(a) * l * 0.45 + l * 0.2,
          l * 0.55,
          l * 0.11,
          a + (j - 4) * 0.12,
          0,
          TAU
        );
        c.fill();
      }
    }
    c.restore();
    c.strokeStyle = '#16243f';
    c.lineWidth = u * 0.006;
    shape();
    c.stroke();
    c.lineWidth = u * 0.0028;
    for (let i = 1; i < 8; i++) {
      const px = x - w / 2 + (w * i) / 8,
        t = 1 - Math.abs(px - x) / (w / 2);
      c.beginPath();
      c.moveTo(px, b);
      c.lineTo(px, b - h - roof * t);
      c.stroke();
    }
    [0.5, 1].forEach((t) => {
      c.beginPath();
      c.moveTo(x - w / 2, b - h * t);
      c.lineTo(x + w / 2, b - h * t);
      c.stroke();
    });
    c.fillStyle = 'rgba(245,247,170,.35)';
    c.beginPath();
    c.moveTo(x - w / 2, b);
    c.lineTo(x + w / 2, b);
    c.lineTo(x + w * 0.85, H);
    c.lineTo(x - w * 0.85, H);
    c.fill();
    person(c, x + w * 0.28, b + u * 0.09, u * 0.11, '#0d162c');
    for (let i = 0; i < 380; i++) {
      c.fillStyle = `rgba(255,255,255,${0.25 + 0.6 * r()})`;
      c.beginPath();
      c.arc(r() * W, r() * H, u * (0.001 + 0.0045 * r() ** 3), 0, TAU);
      c.fill();
    }
  },

  // Copper Orchard
  orchard(c, W, H, fx, u) {
    const x = fx * W,
      hz = H * 0.5,
      r = rng(66);
    vertical(c, 0, 0, W, hz, [
      [0, '#f4d9b0'],
      [1, '#f0a36c'],
    ]);
    c.fillStyle = '#d8432f';
    c.beginPath();
    c.arc(x, hz - u * 0.06, u * 0.24, 0, TAU);
    c.fill();
    clouds(c, W, H, {
      seed: 201,
      color: [248, 214, 170],
      y0: 0.1,
      y1: 0.5,
      scale: 2.4,
      stretch: 9,
      low: 0.47,
      high: 0.6,
      alpha: 0.8,
    });
    vertical(c, 0, hz, W, H - hz, [
      [0, '#2d7468'],
      [1, '#0c2f33'],
    ]);
    for (let i = -9; i <= 9; i++) {
      c.fillStyle = 'rgba(240,163,108,.22)';
      c.beginPath();
      c.moveTo(x + i * u * 0.03, hz);
      c.lineTo(x + i * u * 0.42 - u * 0.05, H);
      c.lineTo(x + i * u * 0.42 + u * 0.05, H);
      c.fill();
    }
    for (let row = 0; row < 9; row++) {
      const t = (row / 8) ** 2,
        y = lerp(hz + u * 0.005, H * 1.02, t),
        s = lerp(0.02, 0.2, t) * u;
      for (let i = -9; i <= 9; i++) {
        const px = x + (i + 0.5) * lerp(u * 0.03, u * 0.42, t);
        if (px < -s || px > W + s) continue;
        c.fillStyle = '#12262b';
        c.fillRect(px - s * 0.05, y - s * 0.6, s * 0.1, s * 0.6);
        for (let j = 0; j < 22; j++) {
          c.fillStyle = ['#163f3e', '#1f5a50', '#c8622f', '#e58a3c', '#163f3e'][
            Math.floor(r() * 5)
          ];
          const a = r() * TAU,
            d = s * 0.42 * Math.sqrt(r());
          c.beginPath();
          c.arc(
            px + Math.cos(a) * d,
            y - s * 0.95 + Math.sin(a) * d * 0.85,
            s * (0.09 + 0.1 * r()),
            0,
            TAU
          );
          c.fill();
        }
      }
    }
  },

  // The Quiet Engine
  engine(c, W, H, fx, u) {
    const x = fx * W,
      b = H * 0.78,
      r = rng(18);
    vertical(c, 0, 0, W, H, [
      [0, '#101418'],
      [0.55, '#37424c'],
      [0.8, '#76848c'],
      [1, '#c9d2d4'],
    ]);
    clouds(c, W, H, {
      seed: 301,
      color: [48, 58, 66],
      light: [150, 160, 166],
      y0: 0,
      y1: 0.75,
      scale: 2,
      stretch: 2,
      low: 0.4,
      high: 0.7,
      alpha: 0.8,
    });
    glow(c, x, b - u * 0.27, u * 0.75, '255,225,170', 0.75);
    c.strokeStyle = '#20282d';
    c.lineWidth = u * 0.008;
    [-1, 1].forEach((d) => {
      c.beginPath();
      c.moveTo(x + d * u * 0.1, b);
      c.lineTo(x + d * u * 0.26, H);
      c.stroke();
    });
    for (let i = 0; i < 9; i++) {
      const t = (i / 8) ** 1.6,
        y = lerp(b, H, t);
      c.lineWidth = u * lerp(0.004, 0.02, t);
      c.beginPath();
      c.moveTo(x - u * lerp(0.14, 0.34, t), y);
      c.lineTo(x + u * lerp(0.14, 0.34, t), y);
      c.stroke();
    }
    c.fillStyle = '#0b0f12';
    c.fillRect(x - u * 0.19, b - u * 0.34, u * 0.38, u * 0.3);
    c.beginPath();
    c.arc(x, b - u * 0.27, u * 0.165, 0, TAU);
    c.fill();
    c.fillRect(x - u * 0.045, b - u * 0.55, u * 0.09, u * 0.16);
    c.fillRect(x - u * 0.065, b - u * 0.56, u * 0.13, u * 0.025);
    c.beginPath();
    c.moveTo(x - u * 0.17, b - u * 0.06);
    c.lineTo(x + u * 0.17, b - u * 0.06);
    c.lineTo(x + u * 0.23, b + u * 0.035);
    c.lineTo(x - u * 0.23, b + u * 0.035);
    c.fill();
    c.strokeStyle = '#7e2f28';
    c.lineWidth = u * 0.012;
    c.beginPath();
    c.arc(x, b - u * 0.27, u * 0.15, 0, TAU);
    c.stroke();
    c.strokeStyle = '#39434a';
    c.lineWidth = u * 0.004;
    c.beginPath();
    c.arc(x, b - u * 0.27, u * 0.105, 0, TAU);
    c.stroke();
    glow(c, x, b - u * 0.27, u * 0.3, '255,240,205', 1);
    c.fillStyle = '#fffbea';
    c.beginPath();
    c.arc(x, b - u * 0.27, u * 0.042, 0, TAU);
    c.fill();
    clouds(c, W, H, {
      seed: 302,
      color: [205, 212, 214],
      y0: -0.05,
      y1: 0.5,
      scale: 2.2,
      stretch: 1.4,
      low: 0.45,
      high: 0.7,
      alpha: 0.7,
    });
    for (let i = 0; i < 420; i++) {
      c.fillStyle = `rgba(255,255,255,${0.2 + 0.6 * r()})`;
      c.beginPath();
      c.arc(r() * W, r() * H, u * (0.001 + 0.006 * r() ** 3), 0, TAU);
      c.fill();
    }
  },

  // Kite Weather
  kite(c, W, H, fx, u) {
    const x = fx * W,
      r = rng(52);
    vertical(c, 0, 0, W, H, [
      [0, '#4f9fb8'],
      [0.6, '#b8dcd6'],
      [0.75, '#f3e6c4'],
      [1, '#e2c48e'],
    ]);
    clouds(c, W, H, {
      seed: 402,
      color: [214, 232, 230],
      light: [255, 255, 250],
      y0: 0,
      y1: 0.7,
      scale: 2,
      stretch: 3,
      low: 0.45,
      high: 0.62,
      alpha: 0.9,
    });
    const dune = (s, base, amp, col) =>
      fillBelow(
        c,
        ridgeLine((W * 1000) / u, s, H * base, H * amp, 1.2, 1).map(([a, y]) => [
          (a * u) / 1000,
          y,
        ]),
        W,
        H,
        col
      );
    dune(2, 0.8, 0.1, '#e9cf9c');
    dune(6, 0.9, 0.11, '#d6ae72');
    dune(9, 1.02, 0.13, '#a87848');
    const kite = (kx, ky, s, rot, a, b2, ex) => {
      c.strokeStyle = 'rgba(40,50,60,.55)';
      c.lineWidth = u * 0.0016;
      c.beginPath();
      c.moveTo(kx, ky);
      c.quadraticCurveTo(kx + (ex - kx) * 0.3, H * 0.62, ex, H * 0.84);
      c.stroke();
      c.save();
      c.translate(kx, ky);
      c.rotate(rot);
      [
        [-1, a],
        [1, b2],
      ].forEach(([d, col]) => {
        c.fillStyle = col;
        c.beginPath();
        c.moveTo(0, -s);
        c.lineTo(d * s * 0.7, -s * 0.2);
        c.lineTo(0, s);
        c.fill();
      });
      c.strokeStyle = a;
      c.lineWidth = u * 0.005;
      c.beginPath();
      c.moveTo(0, s);
      c.bezierCurveTo(s * 0.7, s * 1.5, -s * 0.7, s * 1.9, s * 0.3, s * 2.5);
      c.stroke();
      c.restore();
    };
    kite(x - u * 0.15, H * 0.36, u * 0.13, -0.35, '#d5402f', '#f08a4a', x - u * 0.02);
    kite(x + u * 0.2, H * 0.22, u * 0.085, 0.4, '#214b6b', '#3d86a8', x + u * 0.06);
    kite(x + u * 0.06, H * 0.52, u * 0.05, 0.1, '#f4b63f', '#fbe08a', x + u * 0.1);
    [
      [-0.02, 0.06],
      [0.06, 0.05],
      [0.1, 0.045],
    ].forEach(([d, s]) => person(c, x + d * u, H * 0.88, u * s * 1.3, '#3a2a2a'));
  },
};

function person(c, x, y, h, color) {
  c.fillStyle = color;
  c.beginPath();
  c.arc(x, y - h * 0.88, h * 0.105, 0, TAU);
  c.fill();
  c.beginPath();
  c.moveTo(x - h * 0.13, y - h * 0.74);
  c.quadraticCurveTo(x, y - h * 0.82, x + h * 0.13, y - h * 0.74);
  c.lineTo(x + h * 0.18, y - h * 0.3);
  c.lineTo(x + h * 0.1, y);
  c.lineTo(x + h * 0.02, y);
  c.lineTo(x, y - h * 0.28);
  c.lineTo(x - h * 0.04, y);
  c.lineTo(x - h * 0.12, y);
  c.lineTo(x - h * 0.17, y - h * 0.3);
  c.fill();
}
function traveller(c, x, y, h, color) {
  c.save();
  c.translate(x, y);
  c.scale(h, h);
  c.fillStyle = color;
  c.strokeStyle = color;
  c.lineCap = 'round';
  c.lineJoin = 'round';
  // Cloak
  c.beginPath();
  c.moveTo(-0.07, -0.8);
  c.bezierCurveTo(-0.2, -0.6, -0.24, -0.3, -0.31, -0.05);
  c.quadraticCurveTo(-0.2, -0.1, -0.12, -0.03);
  c.quadraticCurveTo(-0.02, -0.09, 0.07, -0.03);
  c.quadraticCurveTo(0.13, -0.07, 0.17, -0.05);
  c.bezierCurveTo(0.15, -0.35, 0.16, -0.6, 0.07, -0.8);
  c.fill();
  c.fillRect(-0.09, -0.08, 0.055, 0.09);
  c.fillRect(0.05, -0.08, 0.055, 0.09);
  // Head and hat
  c.beginPath();
  c.arc(0, -0.87, 0.068, 0, TAU);
  c.fill();
  c.beginPath();
  c.ellipse(0, -0.9, 0.155, 0.024, -0.06, 0, TAU);
  c.fill();
  c.beginPath();
  c.moveTo(-0.075, -0.9);
  c.quadraticCurveTo(-0.05, -1.01, 0.01, -1);
  c.quadraticCurveTo(0.07, -0.99, 0.075, -0.91);
  c.fill();
  // Rolled maps on the back
  c.lineWidth = 0.05;
  [
    [-0.2, -0.5, -0.05, -1.02],
    [-0.14, -0.47, 0.0, -0.97],
  ].forEach(([a, b, d, e], i) => {
    c.strokeStyle = i ? '#3a2830' : '#4e3436';
    c.beginPath();
    c.moveTo(a, b);
    c.lineTo(a - (d - a) * 0.55, e);
    c.stroke();
  });
  c.strokeStyle = color;
  c.lineWidth = 0.045;
  c.beginPath();
  c.moveTo(0.05, -0.7);
  c.lineTo(0.2, -0.55);
  c.lineTo(0.29, -0.62);
  c.stroke();
  c.lineWidth = 0.018;
  c.beginPath();
  c.moveTo(0.3, -1.08);
  c.lineTo(0.27, 0.02);
  c.stroke();
  c.restore();
}
function umbrella(c, x, y, h, color) {
  c.save();
  c.translate(x, y);
  c.scale(h, h);
  c.fillStyle = color;
  c.strokeStyle = color;
  c.beginPath();
  c.moveTo(-0.1, -0.7);
  c.quadraticCurveTo(0, -0.77, 0.1, -0.7);
  c.lineTo(0.15, -0.25);
  c.lineTo(0.08, -0.22);
  c.lineTo(0.075, 0);
  c.lineTo(0.015, 0);
  c.lineTo(0, -0.2);
  c.lineTo(-0.03, 0);
  c.lineTo(-0.09, 0);
  c.lineTo(-0.08, -0.22);
  c.lineTo(-0.15, -0.25);
  c.fill();
  c.beginPath();
  c.arc(0, -0.79, 0.065, 0, TAU);
  c.fill();
  c.lineWidth = 0.014;
  c.beginPath();
  c.moveTo(0.06, -0.52);
  c.lineTo(0.06, -1.1);
  c.stroke();
  c.beginPath();
  c.moveTo(-0.33, -0.86);
  c.bezierCurveTo(-0.28, -1.14, 0.4, -1.14, 0.45, -0.86);
  c.quadraticCurveTo(0.38, -0.91, 0.32, -0.865);
  c.quadraticCurveTo(0.2, -0.92, 0.06, -0.865);
  c.quadraticCurveTo(-0.08, -0.92, -0.2, -0.865);
  c.quadraticCurveTo(-0.27, -0.91, -0.33, -0.86);
  c.fill();
  c.strokeStyle = 'rgba(255,120,185,.85)';
  c.lineWidth = 0.009;
  c.beginPath();
  c.moveTo(-0.33, -0.86);
  c.bezierCurveTo(-0.28, -1.14, 0.4, -1.14, 0.45, -0.86);
  c.stroke();
  c.restore();
}
function sign(c, x, y, w, h, hue, r, u) {
  glow(c, x + w / 2, y + h / 2, h * 0.95, hue, 0.55);
  c.fillStyle = 'rgba(14,5,28,.88)';
  c.fillRect(x, y, w, h);
  c.strokeStyle = `rgb(${hue})`;
  c.lineWidth = Math.max(0.6, w * 0.045);
  c.strokeRect(x + w * 0.07, y + w * 0.07, w * 0.86, h - w * 0.14);
  const marks = Math.max(2, Math.floor((h / w) * 1.25)),
    cell = (h - w * 0.3) / marks;
  c.strokeStyle = `rgba(255,255,255,.92)`;
  c.lineWidth = Math.max(0.6, w * 0.07);
  c.lineCap = 'round';
  // Invented marks, not letters of any script
  for (let i = 0; i < marks; i++) {
    const cx = x + w / 2,
      cy = y + w * 0.15 + cell * (i + 0.5),
      s = Math.min(cell, w) * 0.3,
      k = Math.floor(r() * 5);
    c.beginPath();
    if (k === 0) {
      c.arc(cx, cy, s * 0.8, 0, TAU);
      c.moveTo(cx, cy - s * 0.3);
      c.lineTo(cx, cy + s * 0.3);
    }
    if (k === 1) {
      c.moveTo(cx - s, cy + s * 0.7);
      c.lineTo(cx, cy - s);
      c.lineTo(cx + s, cy + s * 0.7);
    }
    if (k === 2) {
      c.moveTo(cx - s, cy - s * 0.6);
      c.quadraticCurveTo(cx, cy + s, cx + s, cy - s * 0.6);
      c.moveTo(cx - s * 0.5, cy + s * 0.8);
      c.lineTo(cx + s * 0.5, cy + s * 0.8);
    }
    if (k === 3) {
      c.moveTo(cx - s, cy);
      c.lineTo(cx + s, cy);
      c.moveTo(cx - s * 0.5, cy - s * 0.8);
      c.lineTo(cx - s * 0.5, cy + s * 0.8);
    }
    if (k === 4) {
      c.arc(cx, cy, s * 0.85, 0.3, Math.PI * 1.4);
    }
    c.stroke();
  }
}
function moth(c, x, y, s, rot, alpha, light, dark, detailed) {
  c.save();
  c.translate(x, y);
  c.rotate(rot);
  c.scale(s, s);
  c.globalAlpha = alpha;
  [-1, 1].forEach((d) => {
    c.save();
    c.scale(d, 1);
    const hind = new Path2D(
      'M.03 .02 C.3 -.02 .66 .14 .62 .42 C.58 .66 .36 .72 .24 .6 C.12 .5 .05 .3 .03 .1Z'
    );
    const fore = new Path2D(
      'M.03 -.12 C.2 -.42 .62 -.64 1.02 -.6 C1.05 -.36 .9 -.02 .62 .16 C.4 .24 .12 .14 .03 .04Z'
    );
    [
      [hind, 0.35, 0.4],
      [fore, 0.55, -0.25],
    ].forEach(([p, gx, gy]) => {
      const g = c.createRadialGradient(0, 0, 0.05, gx, gy, 0.75);
      g.addColorStop(0, dark);
      g.addColorStop(0.55, light);
      g.addColorStop(1, dark);
      c.fillStyle = g;
      c.fill(p);
      if (!detailed) return;
      c.save();
      c.clip(p);
      c.strokeStyle = 'rgba(255,222,170,.55)';
      c.lineWidth = 0.012;
      for (let i = 0; i < 7; i++) {
        c.beginPath();
        c.moveTo(0.02, 0);
        const a = p === fore ? -0.85 + i * 0.16 : 0.15 + i * 0.2;
        c.lineTo(Math.cos(a) * 1.3, Math.sin(a) * 1.3);
        c.stroke();
      }
      [0.36, 0.4, 0.72, 0.8].forEach((q, i) => {
        c.strokeStyle = i % 2 ? 'rgba(255,214,160,.6)' : 'rgba(40,14,18,.6)';
        c.lineWidth = i < 2 ? 0.02 : 0.035;
        c.beginPath();
        for (let t = 0; t <= 40; t++) {
          const a = -1.2 + (t / 40) * 2.7,
            rr = q + Math.sin(t * 1.7) * 0.018;
          c.lineTo(Math.cos(a) * rr, Math.sin(a) * rr);
        }
        c.stroke();
      });
      c.restore();
      const [ex, ey, er] = p === fore ? [0.56, -0.26, 0.1] : [0.36, 0.38, 0.085];
      [
        ['#2a1018', 1.25],
        ['#f6c98a', 1],
        ['#b4502f', 0.74],
        ['#1a0a12', 0.5],
      ].forEach(([col, k]) => {
        c.fillStyle = col;
        c.beginPath();
        c.arc(ex, ey, er * k, 0, TAU);
        c.fill();
      });
      c.fillStyle = '#fff';
      c.beginPath();
      c.arc(ex - er * 0.15, ey - er * 0.18, er * 0.13, 0, TAU);
      c.fill();
      c.strokeStyle = 'rgba(30,10,16,.8)';
      c.lineWidth = 0.016;
      c.stroke(p);
    });
    c.strokeStyle = dark;
    c.lineWidth = detailed ? 0.022 : 0.05;
    c.beginPath();
    c.moveTo(0.02, -0.24);
    c.quadraticCurveTo(0.08, -0.48, 0.26, -0.54);
    c.stroke();
    if (detailed)
      for (let i = 1; i < 9; i++) {
        const t = i / 9,
          px = lerp(0.03, 0.26, t),
          py = lerp(-0.3, -0.54, Math.sqrt(t));
        c.lineWidth = 0.009;
        c.beginPath();
        c.moveTo(px - 0.03, py - 0.05);
        c.lineTo(px, py);
        c.lineTo(px + 0.04, py + 0.035);
        c.stroke();
      }
    c.restore();
  });
  c.fillStyle = dark;
  c.beginPath();
  c.ellipse(0, 0.1, 0.07, 0.32, 0, 0, TAU);
  c.fill();
  c.beginPath();
  c.ellipse(0, -0.14, 0.085, 0.13, 0, 0, TAU);
  c.fill();
  if (detailed) {
    c.strokeStyle = 'rgba(255,214,160,.5)';
    c.lineWidth = 0.014;
    for (let i = 0; i < 6; i++) {
      c.beginPath();
      c.moveTo(-0.055, 0.08 + i * 0.05);
      c.lineTo(0.055, 0.08 + i * 0.05);
      c.stroke();
    }
  }
  c.restore();
}

/** Paints every `<canvas data-art="scene" data-fx="0.7">` at the size it is laid out. */
function paintAll() {
  document.querySelectorAll('canvas[data-art]').forEach((el) => {
    const box = [el.offsetWidth, el.offsetHeight];
    const W = Math.round(box[0] * devicePixelRatio),
      H = Math.round(box[1] * devicePixelRatio);
    el.width = W;
    el.height = H;
    const c = el.getContext('2d');
    scenes[el.dataset.art](
      c,
      W,
      H,
      Number(el.dataset.fx ?? 0.5),
      Math.min(H, W * 1.15) * Number(el.dataset.zoom ?? 1)
    );
    grain(c, W, H, 1);
  });
}

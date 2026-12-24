/* eslint-disable -- sketch source: plain browser scripts that share their globals through sketches.html */
// Shared parts of the sketches: titles, icons, cards, navigation. Sizes and colours live in sketches.css.
const DODO =
  'M567 188.960 C 538.772 192.590,515.586 203.708,495.150 223.413 C 477.029 240.886,465.839 260.642,459.229 286.833 C 456.809 296.422,456.539 299.268,456.558 315 C 456.575 329.360,456.976 334.283,458.795 342.436 C 462.753 360.182,471.354 383.847,481.436 404.734 C 492.848 428.378,496.938 439.773,497.685 450 C 498.425 460.139,496.939 465.114,491.564 470.489 C 485.255 476.797,480.417 477.664,460.245 476.099 C 411.154 472.289,364.456 489.176,329.832 523.258 C 315.385 537.479,305.983 550.203,297.311 567.267 C 292.269 577.188,290.879 577.116,293.482 567.069 C 295.719 558.438,301.642 545.186,308.493 533.487 C 318.187 516.935,319.395 514.166,319.817 507.534 C 320.522 496.455,314.217 487.693,301.335 481.852 C 290.725 477.042,283.127 475.722,269.500 476.323 C 256.556 476.893,252.395 477.909,240.519 483.396 C 220.162 492.801,207.665 506.616,200.369 527.779 C 197.291 536.708,197.018 538.478,197.025 549.500 C 197.034 565.853,200.166 578,204.375 578 C 205.106 578,207.171 574.737,208.964 570.750 C 216.567 553.840,220.469 547.519,226.879 541.728 C 233.880 535.403,244.610 531.001,256.750 529.473 C 262.965 528.691,263.865 530.241,258.250 532.059 C 247.494 535.541,237.061 543.537,231.096 552.868 C 222.821 565.815,220.583 583.382,225.317 598.244 C 230.008 612.969,237.736 621.582,253.500 629.652 C 271.776 639.008,273.332 641.351,274.987 662 C 276.394 679.570,278.082 688.855,282.541 703.565 C 286.592 716.931,291.957 729.384,298.720 741.122 C 303.947 750.194,316.767 767.514,321.839 772.356 L 324.832 775.213 321.379 764.356 C 315.932 747.226,314.542 737.846,314.584 718.500 C 314.613 704.895,315.056 699.482,316.799 691.396 C 319.749 677.719,323.268 667.310,328.710 656.171 C 339.810 633.448,353.646 618.139,379 600.523 C 384.775 596.510,394.214 589.100,399.975 584.056 C 412.304 573.261,421.347 567.113,432.774 561.759 C 440.717 558.037,459.758 552.425,460.826 553.492 C 461.456 554.122,462.107 553.684,452 559.425 C 440.023 566.228,432.588 571.681,424.462 579.622 C 415.701 588.184,410.949 594.587,402.995 608.549 C 389.300 632.588,387.332 635.740,382.111 642 C 379.129 645.575,372.774 652.550,367.988 657.500 C 358.760 667.044,356.328 671.604,357.404 677.341 C 359.495 688.486,382.465 701.513,411.929 708.262 C 424.888 711.231,454.055 711.452,467 708.679 C 493.907 702.917,516.083 690.880,534.205 672.203 C 539.543 666.701,546.013 658.951,548.582 654.979 C 558.548 639.573,566.550 618.677,568.869 602 L 569.634 596.500 570.882 600.500 C 571.568 602.700,572.374 610.350,572.673 617.500 C 574.123 652.206,563.676 686.503,543.281 714 C 535.977 723.847,518.757 740.824,507.573 749.203 C 502.664 752.881,490.994 760.078,481.641 765.195 C 461.168 776.397,452.490 783.879,449.522 792.888 C 445.072 806.398,452.032 822.024,465.269 828.240 C 477.236 833.860,493.400 835.988,524 835.972 C 565.461 835.950,592.767 829.536,629 811.308 C 649.495 800.996,666.310 789.289,681.684 774.625 C 701.639 755.593,714.818 738.230,725.612 716.753 C 736.550 694.990,741.820 678.958,745.921 654.964 C 752.530 616.300,747.098 575.997,730.186 538.219 C 719.333 513.976,707.095 497.152,683.673 474.278 C 652.483 443.817,651.413 442.659,649.647 437.478 C 643.719 420.080,655.503 405.980,678.339 403.145 C 689.350 401.778,704.406 403.281,723 407.605 C 738.311 411.165,740.617 411.443,755 411.471 C 766.911 411.493,772.237 411.065,778 409.622 C 782.125 408.589,785.906 407.373,786.403 406.919 C 787.650 405.780,781.821 398.441,775.453 393.134 C 760.041 380.289,738.772 373.529,696.372 367.998 C 658.469 363.055,643.678 359.157,627.937 349.963 C 620.553 345.651,609 335.610,609 333.504 C 609 332.739,612.114 331.456,616.750 330.312 C 621.013 329.261,624.450 327.973,624.389 327.450 C 623.882 323.111,604.928 322.016,596.500 325.839 C 587.056 330.123,581.663 337.646,581.857 346.266 C 582.032 354.036,583.233 354.984,586.291 349.767 C 589.091 344.988,596.208 338,598.275 338 C 598.973 338,603.584 341.938,608.522 346.750 C 618.105 356.089,624.165 360.130,636.753 365.572 C 651.688 372.029,677.671 377.559,704.500 379.990 C 711.100 380.588,720.088 381.785,724.473 382.650 C 738.240 385.365,762 394.462,762 397.017 C 762 398.491,744.929 398.205,734 396.548 C 728.775 395.755,720.682 394.191,716.015 393.071 C 693.679 387.713,671.981 388.181,641 394.688 C 614.320 400.291,606.761 401.258,594.500 400.634 C 581.481 399.971,575.125 398.388,565 393.288 C 551.486 386.480,540.139 372.648,536.999 359.156 C 535.146 351.192,535.530 339.572,537.896 332 C 540.273 324.396,543.797 318.588,550.583 311.085 L 555.482 305.670 549.738 306.263 C 541.474 307.116,533.885 310.989,526.310 318.220 L 519.731 324.500 520.289 313.500 C 521.265 294.285,526.827 279.315,538.984 263.182 C 548.383 250.709,560.167 240.963,574.717 233.629 C 580.879 230.523,582.511 230.311,581.460 232.750 C 579.992 236.160,578.195 246.030,578.695 247.940 C 579.106 249.515,580.283 248.516,584.983 242.603 C 604.419 218.144,629.711 213.227,648.538 230.249 C 654.979 236.072,658.044 241.832,661.966 255.480 C 666.654 271.796,671.587 278.961,683.808 287.208 C 696.460 295.745,715.692 302.259,734.790 304.476 C 738.205 304.872,740.994 305.490,740.988 305.848 C 740.981 306.207,739.421 307.507,737.521 308.737 C 733.370 311.426,727.031 319.238,724.118 325.256 C 719.583 334.625,719.139 346.757,723.005 355.666 C 725.288 360.926,727.456 362.247,738.055 364.833 C 756.404 369.310,772.917 378.221,784.535 389.914 C 792.010 397.437,796.370 404.528,800.391 415.701 C 802.101 420.452,804.108 424.541,804.852 424.787 C 806.984 425.493,816.671 414.478,819.902 407.675 C 830.761 384.814,831.827 362.385,823.091 340.569 C 815.585 321.823,802.449 308.110,783.840 299.594 C 773.600 294.908,765.511 293.131,746.745 291.443 C 722.230 289.238,713.511 287.222,700.021 280.638 C 690.590 276.035,681.550 267.958,677.966 260.933 C 676.801 258.650,674.050 251.544,671.852 245.141 C 667.052 231.161,664.724 226.976,657.264 218.919 C 644.890 205.554,623.514 194.496,602.121 190.393 C 592.559 188.559,575.524 187.864,567 188.960 M603.500 252.871 C 598.637 255.092,593.547 260.123,590.722 265.500 C 588.005 270.674,587.794 281.948,590.326 286.737 C 594.923 295.430,602.454 300.781,611.378 301.696 C 634.599 304.074,647.987 276.302,632.109 258.690 C 630.124 256.489,626.700 253.868,624.500 252.866 C 619.149 250.429,608.841 250.431,603.500 252.871 M621.401 266.394 C 628.135 269.208,629.897 275.592,625.411 280.923 C 623.323 283.404,622.056 284,618.866 284 C 607.621 284,606.680 267.558,617.782 265.063 C 617.937 265.029,619.566 265.627,621.401 266.394 M673.923 308.923 C 672.205 310.641,671 312.908,671 314.423 C 671 316.953,671.132 317,678.250 317.024 C 682.237 317.037,687.188 317.440,689.250 317.919 C 693.646 318.939,693.910 318.208,690.899 313.337 C 688.695 309.770,682.561 306,678.963 306 C 677.799 306,675.531 307.315,673.923 308.923';

const ICONS = {
  home: '<path d="M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8"/><path d="M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
  search: '<circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/>',
  library: '<path d="m16 6 4 14"/><path d="M12 6v14"/><path d="M8 8v12"/><path d="M4 4v16"/>',
  user: '<path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
  play: '<polygon points="6 3 20 12 6 21 6 3"/>',
  plus: '<path d="M5 12h14"/><path d="M12 5v14"/>',
  info: '<circle cx="12" cy="12" r="10"/><path d="M12 16v-4"/><path d="M12 8h.01"/>',
  left: '<path d="m15 18-6-6 6-6"/>',
  right: '<path d="m9 18 6-6-6-6"/>',
  down: '<path d="m6 9 6 6 6-6"/>',
  star: '<path d="M11.5 2.6a.55.55 0 0 1 1 0l2.6 5.3 5.8.85a.55.55 0 0 1 .3.94l-4.2 4.1 1 5.8a.55.55 0 0 1-.8.58L12 17.4l-5.2 2.77a.55.55 0 0 1-.8-.58l1-5.8-4.2-4.1a.55.55 0 0 1 .3-.94l5.8-.85z"/>',
  mute: '<path d="M11 4.7a.7.7 0 0 0-1.2-.5L6.4 7.6A1.4 1.4 0 0 1 5.4 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.4a1.4 1.4 0 0 1 1 .4l3.4 3.4a.7.7 0 0 0 1.2-.5z"/><path d="m22 9-6 6"/><path d="m16 9 6 6"/>',
};
const icon = (name, size = 18) =>
  `<svg class="icon" width="${size}" height="${size}" viewBox="0 0 24 24">${ICONS[name]}</svg>`;

// Invented titles.
const T = {
  salt: {
    name: 'Salt & Static',
    facts: ['2026', '2 seasons', 'Mystery, Drama'],
    rate: '8.3',
    color: '#12374a',
    text: 'A night host at a coastal station answers a caller who describes tomorrow’s storm. Then the ships he names begin to go missing.',
  },
  carto: {
    name: 'The Last Cartographer',
    facts: ['2025', '2 h 11 min', 'Adventure'],
    rate: '7.9',
    color: '#6f3327',
    text: 'When the mountains start to move, the only person who still draws maps by hand sets out to find where the old roads went.',
  },
  neon: {
    name: 'Neon Monsoon',
    facts: ['2026', '1 h 54 min', 'Crime'],
    rate: '7.4',
    color: '#481a5c',
    text: 'Forty days of rain, one missing witness, and a detective who can no longer read the signs of the city she grew up in.',
  },
  moth: {
    name: 'Moth Season',
    facts: ['2024', '1 season', 'Drama'],
    rate: '8.0',
    color: '#582a35',
    text: 'Three sisters return to the house their mother never left the lights off in.',
  },
  ferry: { name: 'Small Hours Ferry', color: '#174a41' },
  thunder: { name: 'A Field Guide to Thunder', color: '#343a60' },
  glasshouse: { name: 'Glasshouse Nine', color: '#25396b' },
  orchard: { name: 'Copper Orchard', color: '#7a3325' },
  engine: { name: 'The Quiet Engine', color: '#2c363d' },
  kite: { name: 'Kite Weather', color: '#1f5a6c' },
};

// Title logos as an add-on would supply them, drawn with the app's own fonts.
const text = (s, x, y, size, more = '') =>
  `<text x="${x}" y="${y}" font-size="${size}" ${more}>${s}</text>`;
let clip = 0;
const WORDMARKS = {
  salt: () => {
    const id = `s${clip++}`,
      body =
        text('SALT', 0, 0, 100, 'font-family="Outfit" font-weight="700" letter-spacing="22"') +
        text(
          '&amp; STATIC',
          2,
          84,
          74,
          'font-family="Outfit" font-weight="700" letter-spacing="6.5"'
        );
    const bands = [
      [-90, 31, 0],
      [-59, 6, 9],
      [-53, 17, 0],
      [-36, 4, -7],
      [-32, 46, 0],
      [14, 26, 0],
      [40, 4, -7],
      [44, 16, 0],
      [60, 5, 9],
      [65, 40, 0],
    ];
    return `<g fill="#f2f0df"><defs>${bands.map(([y, h], i) => `<clipPath id="${id}${i}"><rect x="-40" y="${y}" width="600" height="${h}"/></clipPath>`).join('')}</defs>${bands.map(([, , dx], i) => `<g transform="translate(${dx})"><g clip-path="url(#${id}${i})">${body}</g></g>`).join('')}</g>`;
  },
  carto: () =>
    `<g fill="#fff1d2" font-family="Outfit" font-weight="700">${text('THE LAST', 146, -62, 34, 'letter-spacing="14"')}${text('CARTOGRAPHER', 0, 0, 66, 'letter-spacing="3.5"')}<path d="M2 -74H128M434 -74H566" stroke="#fff1d2" stroke-width="3"/><path d="M4 26C120 6 190 44 300 26S470 12 536 25" fill="none" stroke="#ff8a62" stroke-width="5" stroke-dasharray="14 12" stroke-linecap="round"/><path d="M548 16l18 18m0-18l-18 18" stroke="#ff8a62" stroke-width="6" stroke-linecap="round"/></g>`,
  neon: () =>
    `<g font-family="Outfit" fill="none" stroke-linejoin="round" font-weight="600"><g stroke="#ff3f9a" stroke-width="13" opacity=".28">${text('NEON', 0, 0, 104, 'letter-spacing="12"')}</g><g stroke="#ff5aa8" stroke-width="7" opacity=".9">${text('NEON', 0, 0, 104, 'letter-spacing="12"')}</g><g stroke="#ffe3f0" stroke-width="2.6">${text('NEON', 0, 0, 104, 'letter-spacing="12"')}</g><g fill="#7df0f2" stroke="none">${text('MONSOON', 3, 62, 56, 'letter-spacing="10"')}</g></g>`,
  moth: () =>
    `<g fill="#ffdca6" font-family="Poppins" font-weight="700" letter-spacing="-3">${text('m<tspan fill="none" class="o">o</tspan>th', 0, 0, 112)}${text('season', 2, 82, 86)}<g class="disc"><circle r="31" fill="#ffdca6"/><path d="M0-5C7-15 19-21 28-19C28-8 18 1 7 2C16 5 17 15 9 19C4 18 2 12 0 6C-2 12-4 18-9 19C-17 15-16 5-7 2C-18 1-28-8-28-19C-19-21-7-15 0-5Z" fill="#7c3427"/></g></g>`,
  ferry: () =>
    `<g fill="#f0f6dc" font-family="Outfit" font-weight="600" letter-spacing="10">${text('SMALL HOURS', 0, 0, 40)}${text('FERRY', 0, 80, 100, 'font-weight="700"')}</g>`,
  thunder: () =>
    `<g fill="#fff6e4" font-family="Poppins" font-weight="700">${text('A Field Guide', 0, 0, 44)}${text('to Thunder', 0, 52, 57)}</g>`,
  glasshouse: () =>
    `<g fill="#ecf6b8" font-family="Outfit" font-weight="400" letter-spacing="6">${text('GLASSHOUSE', 0, 0, 54)}${text('NINE', 0, 48, 42, 'font-weight="700" letter-spacing="86"')}</g>`,
  orchard: () =>
    `<g fill="#8a2417" font-family="Outfit" font-weight="700">${text('Copper', 0, 0, 92)}${text('Orchard', 0, 78, 87)}</g>`,
  engine: () =>
    `<g fill="#f6efdf" font-family="Outfit" font-weight="700" letter-spacing="8">${text('THE QUIET', 0, 0, 44)}${text('ENGINE', 0, 64, 72)}</g>`,
  kite: () =>
    `<g fill="#17404f" font-family="Poppins" font-weight="700" letter-spacing="-2">${text('Kite', 0, 0, 100)}${text('Weather', 0, 66, 66)}</g>`,
};
const wordmark = (id, w, h, align = 'xMinYMid') =>
  `<svg class="wordmark" role="img" aria-label="${T[id].name}" width="${w}" height="${h}" preserveAspectRatio="${align} meet">${WORDMARKS[id]()}</svg>`;
function fitLogos() {
  document.querySelectorAll('svg.wordmark').forEach((svg) => {
    const o = svg.querySelector('.o');
    if (o) {
      const e = svg.querySelector('text').getExtentOfChar(1);
      svg
        .querySelector('.disc')
        .setAttribute('transform', `translate(${e.x + e.width / 2 - 1} -30)`);
    }
    // getBBox counts the empty line height, so the ink is measured per line with the cap height.
    let x0 = 1e9,
      y0 = 1e9,
      x1 = -1e9,
      y1 = -1e9;
    svg.querySelectorAll('text').forEach((t) => {
      const b = t.getBBox(),
        size = Number(t.getAttribute('font-size')),
        y = Number(t.getAttribute('y')),
        low = /[gpqy]/.test(t.textContent) ? 0.22 : 0.02;
      x0 = Math.min(x0, b.x);
      x1 = Math.max(x1, b.x + b.width - 2);
      y0 = Math.min(y0, y - size * 0.74);
      y1 = Math.max(y1, y + size * low);
    });
    svg.querySelectorAll('path').forEach((p) => {
      if (!p.closest('.disc')) y1 = Math.max(y1, p.getBBox().y + p.getBBox().height + 3);
    });
    svg.setAttribute('viewBox', `${x0} ${y0} ${x1 - x0} ${y1 - y0}`);
  });
}
/** Titles we set ourselves: the largest size from `data-sizes` that needs at most `data-lines` lines and breaks no word. */
function fitTitles() {
  document.querySelectorAll('[data-sizes]').forEach((el) => {
    const lines = Number(el.dataset.lines);
    for (const size of el.dataset.sizes.split(',').map(Number)) {
      const line = Math.round(size * 1.12);
      el.style.fontSize = `${size}px`;
      el.style.lineHeight = `${line}px`;
      el.style.maxHeight = 'none';
      el.style.overflow = 'visible';
      if (el.scrollWidth <= el.clientWidth + 1 && el.scrollHeight <= line * lines + 4) return;
    }
    Object.assign(el.style, {
      display: '-webkit-box',
      webkitBoxOrient: 'vertical',
      webkitLineClamp: lines,
      overflow: 'hidden',
    });
  });
}
/** Cut-off or overlapping text, reported by render.mjs. Text that may run off is in `.cards` or clamped. */
function findProblems() {
  const boxes = [...document.querySelectorAll('.check')].map((el) => [
    el,
    el.getBoundingClientRect(),
  ]);
  boxes.forEach(([el, b], i) => {
    const what = el.textContent.trim().slice(0, 30) || el.className.baseVal || el.className;
    if (el.scrollWidth > el.clientWidth + 1 && el.clientWidth && !el.querySelector('.focus'))
      problems.push(`too wide: ${what}`);
    if (b.left < 0 || b.top < 0 || b.right > innerWidth || b.bottom > innerHeight)
      problems.push(`off screen: ${what}`);
    boxes.slice(i + 1).forEach(([other, o]) => {
      if (el.contains(other) || other.contains(el)) return;
      if (
        Math.min(b.right, o.right) - Math.max(b.left, o.left) > 1 &&
        Math.min(b.bottom, o.bottom) - Math.max(b.top, o.top) > 1
      )
        problems.push(
          `overlap: ${what} / ${other.textContent.trim().slice(0, 30) || other.className.baseVal || other.className}`
        );
    });
  });
}

const at = (x, y, w, html, more = '', cls = '') =>
  `<div class="abs check ${cls}" style="left:${x}px;top:${y}px;${w ? `width:${w}px;` : ''}${more}">${html}</div>`;
const art = (id, x, y, w, h, fx = 0.72, more = '', zoom = 1) =>
  `<div class="art" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px;${more}"><canvas data-art="${id}" data-fx="${fx}" data-zoom="${zoom}"></canvas></div>`;
const facts = (id, badge = '') => {
  const t = T[id];
  return `<div class="facts"><span class="rate">${icon('star', 14)}${t.rate}</span>${t.facts.map((f) => `<i></i><span>${f}</span>`).join('')}${badge && `<span class="badge">${badge}</span>`}</div>`;
};
const button = (label, { focus = false, ic = 'play', cls = '', style = '' } = {}) =>
  `<div class="btn ${cls} ${focus ? 'focus' : ''}" style="${style}">${icon(ic)}${label}</div>`;
const round = (ic) => `<div class="btn tonal round">${icon(ic, 24)}</div>`;
const pager = (now, count, arrows) =>
  `<div class="pager">${arrows ? icon('left', 20) : ''}${Array.from({ length: count }, (_, i) => `<b class="${i === now ? 'now' : ''}"></b>`).join('')}${arrows ? icon('right', 20) : ''}</div>`;

const BOTTOM = new Set(['thunder', 'glasshouse', 'engine', 'neon', 'salt', 'moth']);
function poster(id, { focus = false, badge = '' } = {}) {
  return `<div class="card ${focus ? 'focus' : ''}"><div class="in"><canvas data-art="${id}" data-fx=".5"></canvas>${BOTTOM.has(id) && id !== 'neon' ? '<div class="layer" style="background:linear-gradient(#0000 60%,#000a)"></div>' : ''}<div class="pt ${BOTTOM.has(id) ? 'bottom' : 'top'}">${wordmark(id, '100%', '22%', 'xMidYMid').replace('height="22%"', 'style="height:auto"')}</div></div>${badge && `<span class="badge art-badge abs" style="left:8px;top:8px">${badge}</span>`}</div>`;
}
const wide = (id, title, sub, progress, { focus = false, fx = 0.6 } = {}) =>
  `<div class="cap"><div class="card wide ${focus ? 'focus' : ''}" style="padding:0"><div class="in"><canvas data-art="${id}" data-fx="${fx}"></canvas><div class="bar"><u style="width:${progress * 100}%"></u></div></div></div><div>${title}</div><div>${sub}</div></div>`;
const row = (title, x, y, cards, { left = 0, more = '' } = {}) =>
  `<div class="row" style="left:${left}px;top:${y}px;${more}"><div class="title" style="margin-left:${x}px">${title}</div><div class="cards" style="margin-left:${x}px">${cards.join('')}</div></div>`;
const CONTINUE = () => [
  wide('moth', 'Moth Season', 'S1 E3 · Paper Wings', 0.62),
  wide('ferry', 'Small Hours Ferry', '41 min left', 0.35),
  wide('engine', 'The Quiet Engine', 'S3 E1 · Whistle Stop', 0.12),
  wide('thunder', 'A Field Guide to Thunder', '1 h 02 min left', 0.4),
];

const nav = [
  ['home', 'Home'],
  ['search', 'Search'],
  ['library', 'Library'],
];
const items = () =>
  nav
    .map(
      ([i, l], k) => `<div class="nav-item ${k ? '' : 'sel'}">${icon(i, 24)}<span>${l}</span></div>`
    )
    .join('');
const rail = () =>
  `<div class="rail"><svg class="logo" viewBox="0 0 1024 1024"><defs><linearGradient id="dodo" gradientUnits="userSpaceOnUse" x1="1024" y1="1024" x2="0" y2="0"><stop stop-color="#7C3AED"/><stop offset=".7" stop-color="#10B943"/></linearGradient></defs><path fill-rule="evenodd" fill="url(#dodo)" d="${DODO}"/></svg><nav>${items()}</nav><div class="avatar">${icon('user', 20)}</div></div>`;
const phoneChrome = () =>
  `<div class="status"><span>9:41</span><u></u></div><div class="avatar phone-avatar">${icon('user', 20)}</div><div class="tabbar">${items()}</div><div class="home-bar"></div>`;

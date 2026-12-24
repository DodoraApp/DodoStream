/* eslint-disable -- sketch source: plain browser scripts that share their globals through sketches.html */
// The screens. Positions are dp; TV 960 x 540, tablet 1280 x 800, phone 412 x 915.
const params = new URLSearchParams(location.search);
const say = (id, w, x, y, cls = 'clamp3') => at(x, y, w, T[id].text, '', cls);
const own = (id, x, y, w, sizes, lines, more = '') =>
  at(
    x,
    y,
    w,
    T[id]?.name ?? id,
    `font-family:Outfit;font-weight:700;letter-spacing:-.01em;text-wrap:balance;${more}`,
    'own'
  ).replace('class=', `data-sizes="${sizes}" data-lines="${lines}" class=`);

/* A · Stage: one picture behind everything. It steps back when a row has focus. */
const stageFade =
  'mask-image:linear-gradient(90deg,#0000 22%,#000 58%),linear-gradient(#000 60%,#0000 96%);mask-composite:intersect;';
const stageCard = (inner) =>
  inner +
  row('Popular films', 160, 242, [
    poster('kite'),
    poster('carto', { focus: true }),
    poster('glasshouse', { badge: 'New' }),
    poster('neon'),
    poster('orchard'),
    poster('thunder'),
  ]) +
  rail();
const aText = (id) =>
  at(160, 26, 330, wordmark(id, 330, 62)) +
  at(160, 98, 340, facts(id)) +
  say(id, 350, 160, 124, 'clamp3');

/* A with a lower stage and smaller cards: the next row is visible and names itself. */
const stageRows = (id, rows) =>
  art(id, 480, 0, 480, 270, 0.62, stageFade) +
  at(160, 22, 300, wordmark(id, 300, 48)) +
  at(160, 80, 340, facts(id)) +
  say(id, 430, 160, 106, 'clamp2') +
  `<div class="dense">${rows}</div>` +
  rail();
const FILMS = (focus) =>
  ['kite', 'carto', 'glasshouse', 'neon', 'orchard', 'thunder', 'ferry'].map((p) =>
    poster(p, { focus: p === focus, badge: p === 'glasshouse' ? 'New' : '' })
  );
const SERIES = () =>
  ['salt', 'moth', 'engine', 'ferry', 'thunder', 'kite', 'neon'].map((p) => poster(p));

/* B · Film strip: pictures above, words on a ledge below. */
const panel = (id, x, y, w, h, { focus = false, fx = 0.5, inner = '', zoom = 1 } = {}) =>
  `<div class="abs ${focus ? 'focus' : ''}" style="left:${x}px;top:${y}px;width:${w}px;height:${h}px;border-radius:16px"><div class="layer" style="border-radius:16px;overflow:hidden">${art(id, 0, 0, w, h, fx, '', zoom)}</div>${inner}</div>`;
const ledge = (inner) =>
  `<div class="abs" style="left:136px;right:0;top:392px;bottom:0;background:var(--c);border-radius:24px 0 0 0"></div>${inner}`;

/* C · Title page: a flat field of the title's colour, large type, artwork with a hard edge. */
const field = (id, w, h = '100%') =>
  `<div class="abs" style="left:0;top:0;width:${w}px;height:${h};background:${T[id].color}"></div>`;
const cNav =
  '<style>.rail .nav-item.sel{background:#ffffff26;color:var(--on)}.rail .nav-item,.rail .avatar{color:#dfe8e2}.rail .avatar{background:#ffffff26}.rail .logo path{fill:#dfe8e2}</style>';

const LONG = 'The Extraordinary and Mostly True Account of the Night the Orchard Caught Fire';
const shot = (n, caption) =>
  `<figure><img src="file://${params.get('out')}/${n}.png"><figcaption>${caption}</figcaption></figure>`;
const words = (list) => `<aside>${list.map(([a, b]) => `<b>${a}</b><p>${b}</p>`).join('')}</aside>`;
const overview = (d, name, idea, notes, extra = '') =>
  `<div class="overview"><h1>${name}</h1><p>${idea}</p><div class="line">${shot(`${d}-tv-hero`, 'TV, hero focused')}${shot(`${d}-tv-card`, 'TV, a card focused for 700 ms')}</div>${extra}<div class="line">${shot(`${d}-tablet`, 'Tablet, at rest')}${shot(`${d}-phone`, 'Phone, at rest')}${words(notes)}</div></div>`;

const screens = {
  'a-tv-hero': () =>
    art('salt', 0, 0, 960, 540, 0.77) +
    '<div class="layer scrim-x"></div><div class="layer scrim-y"></div>' +
    at(
      160,
      56,
      0,
      '<span>Popular series</span><span class="badge">New episode</span>',
      'color:var(--on)',
      'label tagline'
    ) +
    at(160, 94, 340, wordmark('salt', 340, 124)) +
    at(160, 236, 420, facts('salt')) +
    say('salt', 365, 160, 266, 'clamp3') +
    at(160, 360, 0, button('Resume S2 E4', { focus: true })) +
    at(352, 374, 0, '18 min left', 'color:var(--on)', 'hint') +
    at(456, 374, 0, pager(0, 7, true)) +
    row('Continue Watching', 160, 444, CONTINUE()) +
    rail(),
  'a-tv-card': () => stageCard(art('carto', 340, 0, 620, 349, 0.62, stageFade) + aText('carto')),
  'a-tv-rows-continue': () => {
    const cards = CONTINUE();
    cards[0] = wide('moth', 'Moth Season', 'S1 E3 · Paper Wings', 0.62, { focus: true });
    return stageRows(
      'moth',
      row('Continue Watching', 160, 160, cards) + row('Popular films', 160, 392, FILMS())
    );
  },
  'a-tv-rows': () =>
    stageRows(
      'carto',
      row('Popular films', 160, 160, FILMS('carto')) + row('Popular series', 160, 396, SERIES())
    ),
  'a-tv-trailer': () =>
    stageCard(
      at(
        536,
        26,
        384,
        `${art('carto', 0, 0, 384, 216, 0.4, 'border-radius:16px', 1.75)}`,
        'height:216px'
      ) +
        aText('carto') +
        at(
          368,
          250,
          0,
          `${icon('mute', 16)}<span>Trailer, muted</span>`,
          'left:auto;right:40px',
          'tagline small'
        )
    ),
  'a-tv-poor-data': () =>
    `<div class="layer" style="background:${T.orchard.color}"></div><div class="layer scrim-y"></div>` +
    `<div class="abs" style="left:664px;top:40px;width:256px;height:384px;border-radius:16px;overflow:hidden">${art('orchard', 0, 0, 256, 384, 0.5)}<div class="abs" style="left:18px;right:18px;top:18px;font:700 23px/25px Outfit;color:#8a2417;text-align:center;text-wrap:balance">${LONG}</div></div>` +
    at(160, 60, 0, 'Popular films', 'color:var(--on)', 'label') +
    own(LONG, 160, 92, 460, '48,40,34', 4) +
    at(
      160,
      280,
      0,
      '<div class="facts"><span>2023</span><i></i><span>Film</span></div>',
      '',
      'poor-facts'
    ) +
    at(160, 322, 0, button('Play', { focus: true })) +
    at(300, 336, 0, pager(3, 7, true)) +
    row('Continue Watching', 160, 444, CONTINUE()) +
    rail(),
  'a-tv-bright': () =>
    art('kite', 0, 0, 960, 540, 0.77) +
    '<div class="layer scrim-x"></div><div class="layer scrim-y"></div>' +
    at(160, 56, 0, 'Popular films', 'color:var(--on)', 'label') +
    own('kite', 160, 88, 410, '64,56,48', 2) +
    at(
      160,
      170,
      0,
      '<div class="facts"><span>2024</span><i></i><span>1 h 38 min</span><i></i><span>Family</span></div>'
    ) +
    at(
      160,
      202,
      365,
      'A village without wind builds the largest kite in the world, just in case.',
      '',
      'clamp3'
    ) +
    at(160, 360, 0, button('Play', { focus: true })) +
    at(300, 374, 0, pager(4, 7, true)) +
    row('Continue Watching', 160, 444, CONTINUE()) +
    rail(),
  'a-tablet': () =>
    art('salt', 0, 0, 1280, 720, 0.74) +
    '<div class="layer scrim-x" style="height:720px"></div><div class="layer" style="height:721px;background:linear-gradient(#0000 45%,#101512b3 70%,#101512 100%)"></div>' +
    at(
      160,
      92,
      0,
      '<span>Popular series</span><span class="badge">New episode</span>',
      'color:var(--on)',
      'label tagline'
    ) +
    at(160, 128, 420, wordmark('salt', 420, 156)) +
    at(160, 308, 480, facts('salt')) +
    say('salt', 460, 160, 340) +
    at(
      160,
      432,
      0,
      `<div style="display:flex;gap:12px">${button('Resume S2 E4')}${round('plus')}${round('info')}</div>`
    ) +
    at(1120, 452, 0, pager(0, 7)) +
    row('Continue Watching', 160, 540, CONTINUE()) +
    rail(),
  'a-phone': () =>
    art('salt', 0, 0, 412, 600, 0.56, '', 1.05) +
    '<div class="layer" style="height:601px;background:linear-gradient(#1015128c 0,#0000 18%,#0000 42%,#101512b3 72%,#101512 100%)"></div>' +
    at(76, 384, 260, wordmark('salt', 260, 100, 'xMidYMid')) +
    at(16, 498, 380, facts('salt'), 'display:flex;justify-content:center') +
    at(
      16,
      534,
      380,
      `<div style="display:flex;gap:12px">${button('Resume S2 E4', { style: 'flex:1' })}${round('plus')}${round('info')}</div>`
    ) +
    at(16, 606, 380, pager(0, 7), 'display:flex;justify-content:center') +
    `<div class="compact">${row('Continue Watching', 16, 644, CONTINUE())}</div>` +
    phoneChrome(),

  'b-tv-hero': () =>
    panel('moth', 160, 40, 72, 300, { fx: 0.5 }) +
    panel('salt', 248, 40, 533, 300, {
      focus: true,
      fx: 0.62,
      inner: `<div class="abs" style="left:16px;bottom:16px">${button('Resume S2 E4')}</div>`,
    }) +
    panel('neon', 797, 40, 72, 300, { fx: 0.45 }) +
    panel('carto', 885, 40, 72, 300) +
    at(160, 356, 0, 'Continue Watching', '', 'title') +
    at(906, 360, 0, icon('down', 20), 'color:var(--on-var)') +
    ledge(
      at(160, 408, 300, wordmark('salt', 220, 64)) +
        at(160, 486, 320, facts('salt')) +
        say('salt', 420, 500, 406) +
        at(496, 488, 0, pager(1, 7, true)) +
        at(820, 488, 100, '18 min left', 'text-align:right', 'small')
    ) +
    rail(),
  'b-tv-card': () =>
    row('Popular films', 160, 40, [
      poster('kite'),
      poster('carto', { focus: true }),
      poster('glasshouse', { badge: 'New' }),
      poster('neon'),
      poster('orchard'),
      poster('thunder'),
    ]) +
    row(
      'Popular series',
      160,
      324,
      ['salt', 'moth', 'engine', 'ferry', 'thunder', 'kite'].map((p) => poster(p))
    ) +
    ledge(
      panel('carto', 160, 408, 206, 116, { fx: 0.6 }) +
        own('carto', 390, 406, 530, '22', 1) +
        at(390, 434, 530, facts('carto')) +
        say('carto', 530, 390, 460, 'clamp3')
    ) +
    rail(),
  'b-tablet': () =>
    panel('moth', 160, 32, 96, 405, { fx: 0.5 }) +
    panel('salt', 272, 32, 720, 405, { fx: 0.62 }) +
    panel('neon', 1008, 32, 96, 405, { fx: 0.45 }) +
    panel('carto', 1120, 32, 96, 405) +
    panel('kite', 1232, 32, 96, 405) +
    at(272, 456, 200, wordmark('salt', 200, 72)) +
    at(
      490,
      452,
      490,
      `${facts('salt')}<div class="small clamp2" style="margin-top:4px">${T.salt.text}</div>`
    ) +
    at(1008, 462, 0, `<div style="display:flex;gap:12px">${button('Resume S2 E4')}</div>`) +
    row('Continue Watching', 160, 556, CONTINUE()) +
    rail(),
  'b-phone': () =>
    panel('moth', -260, 108, 300, 366) +
    panel('salt', 56, 108, 300, 366, { fx: 0.56 }) +
    panel('neon', 372, 108, 300, 366, { fx: 0.1 }) +
    at(56, 488, 300, wordmark('salt', 300, 56, 'xMidYMid')) +
    at(16, 554, 380, facts('salt'), 'display:flex;justify-content:center') +
    at(
      56,
      584,
      300,
      `<div style="display:flex;gap:12px">${button('Resume S2 E4', { style: 'flex:1' })}${round('info')}</div>`
    ) +
    `<div class="compact">${row('Continue Watching', 16, 644, CONTINUE())}</div>` +
    phoneChrome(),

  'c-tv-hero': () =>
    cNav +
    field('neon', 448) +
    art('neon', 448, 0, 512, 440, 0.5) +
    at(160, 60, 0, 'Popular films', 'color:var(--on)', 'label') +
    own('neon', 160, 86, 272, '64,56,48,40', 3) +
    at(160, 244, 272, facts('neon')) +
    at(160, 276, 264, T.neon.text, '', 'clamp4') +
    at(160, 392, 0, button('Play', { focus: true })) +
    at(160, 470, 0, pager(2, 7, true)) +
    row('Continue Watching', 24, 456, CONTINUE(), { left: 448 }) +
    rail(),
  'c-tv-card': () =>
    cNav +
    field('carto', 448) +
    own('carto', 160, 40, 272, '64,56,48,42,36', 4) +
    at(160, 154, 275, facts('carto')) +
    at(160, 190, 264, T.carto.text, '', 'clamp6') +
    panel('carto', 160, 388, 212, 119, { fx: 0.6 }) +
    row(
      'Popular films',
      24,
      40,
      [
        poster('kite'),
        poster('carto', { focus: true }),
        poster('glasshouse', { badge: 'New' }),
        poster('neon'),
      ],
      { left: 448 }
    ) +
    row(
      'Popular series',
      24,
      340,
      ['salt', 'moth', 'engine', 'ferry'].map((p) => poster(p)),
      { left: 448 }
    ) +
    rail(),
  'c-tablet': () =>
    cNav +
    field('neon', 560, '520px') +
    art('neon', 560, 0, 720, 520, 0.5) +
    at(160, 72, 0, 'Popular films', 'color:var(--on)', 'label') +
    own('neon', 160, 104, 380, '80,72', 2) +
    at(160, 282, 380, facts('neon')) +
    at(160, 316, 370, T.neon.text, '', 'clamp3') +
    at(
      160,
      412,
      0,
      `<div style="display:flex;gap:12px">${button('Play')}<div class="btn round" style="background:#ffffff26;color:var(--on)">${icon('plus', 24)}</div><div class="btn round" style="background:#ffffff26;color:var(--on)">${icon('info', 24)}</div></div>`
    ) +
    at(408, 432, 0, pager(2, 7)) +
    row('Continue Watching', 160, 552, CONTINUE()) +
    rail(),
  'c-phone': () =>
    art('neon', 0, 0, 412, 344, 0.5) +
    `<div class="abs" style="left:0;top:344px;width:412px;height:284px;background:${T.neon.color}"></div>` +
    own('neon', 16, 358, 380, '64,56', 2, 'text-wrap:wrap') +
    at(16, 512, 380, facts('neon')) +
    at(
      16,
      556,
      380,
      `<div style="display:flex;gap:12px">${button('Play', { style: 'flex:1' })}<div class="btn round" style="background:#ffffff26;color:var(--on)">${icon('plus', 24)}</div><div class="btn round" style="background:#ffffff26;color:var(--on)">${icon('info', 24)}</div></div>`
    ) +
    `<div class="compact">${row('Continue Watching', 16, 644, CONTINUE())}</div>` +
    phoneChrome(),

  art: () =>
    `<div style="display:flex;flex-wrap:wrap;gap:16px;padding:16px;width:1600px">${['salt', 'carto', 'neon', 'moth'].map((s) => `<div style="position:relative;width:776px;height:436px">${art(s, 0, 0, 776, 436, 0.72)}<div class="abs" style="left:24px;top:24px">${wordmark(s, 260, 90)}</div></div>`).join('')}${Object.keys(
      scenes
    )
      .map((s) => poster(s))
      .join('')}</div>`,
  'a-overview': () =>
    overview(
      'a',
      'A · Stage',
      'One picture carries the whole screen. When a row gets focus, the picture steps back into the upper right corner and shows the focused title.',
      [
        ['Left / Right', 'Changes title and picture; the button stays where it is.'],
        ['Down', 'Rows rise once, the stage stays pinned above them.'],
        ['Staying', 'Details fade in on the left, then the trailer beside them.'],
        ['Weakness', 'Only one row fits below the stage.'],
      ],
      `<div class="line">${shot('a-tv-trailer', 'TV, trailer running')}${shot('a-tv-poor-data', 'TV, no logo, no background, no description, long title')}</div>`
    ),
  'b-overview': () =>
    overview(
      'b',
      'B · Film strip',
      'Pictures above, words below. The hero is a row of large pictures; one ledge at the bottom carries the words for whatever has focus.',
      [
        ['Left / Right', 'The strip moves; the open picture stays in second place.'],
        ['Down', 'The strip scrolls away, the ledge stays.'],
        ['Staying', 'The ledge fills in; a trailer would run in its small picture.'],
        ['Weakness', 'Eyes travel far from picture to words; the trailer is small.'],
      ]
    ),
  'c-overview': () =>
    overview(
      'c',
      'C · Title page',
      'Like the cover of a magazine: a flat field in the colour of the title, large type set by the app, artwork with a hard edge.',
      [
        ['Left / Right', 'Colour, type and picture change together.'],
        ['Down', 'Rows replace the picture; the column stays.'],
        ['Staying', 'The column takes the colour and words of the card.'],
        ['Weakness', 'Only three posters per row; title logos are not used.'],
      ]
    ),
};

/* Artwork of the sample titles in the Dev channel, one picture per file; see render.mjs. */
const SUBJECT = { salt: 0.77, kite: 0.77, neon: 0.72, glasshouse: 0.7 };
Object.keys(scenes).forEach((id) => {
  screens[`sample-backdrop-${id}`] = () => art(id, 0, 0, 960, 540, SUBJECT[id] ?? 0.62);
  screens[`sample-poster-${id}`] = () =>
    poster(id).replace(
      'class="card "',
      'class="card" style="width:240px;height:360px;border-radius:0"'
    );
  screens[`sample-logo-${id}`] = () =>
    `<style>body{background:none}</style>${at(0, 0, 0, wordmark(id, 680, 300, 'xMinYMin'))}`;
});
screens['sample-poster-account'] = () =>
  `${art('orchard', 0, 0, 256, 384, 0.5)}<div class="abs" style="left:18px;right:18px;top:18px;font:700 23px/25px Outfit;color:#8a2417;text-align:center;text-wrap:balance">${LONG}</div>`;
/** The ink of the logo on the page, with room at its end for letters that lean out. */
const logoClip = () => {
  const svg = document.querySelector('svg.wordmark');
  const { width, height } = svg.viewBox.baseVal;
  const scale = Math.min(680 / width, 300 / height);
  return {
    x: 0,
    y: 0,
    width: Math.ceil(width * scale) + 6,
    height: Math.ceil(height * scale) + 1,
    scale: 1,
  };
};

import { clock, Options } from '../cast';
import { languages } from '../media/languages';
import { PASS } from '../media/routes';
import { buildAddon, Manifest, Route, routeOf, Stream, Subtitle } from '../protocol';
import { blockById, RAMEN_REAL } from '../world/anime';
import { subjectOf } from '../world/subjects';
import { addonIdentity } from './identity';
import { videoIsOut } from './main';
import { sampleStream } from './sample';

const manifest: Manifest = {
  ...addonIdentity(
    'streams',
    'Back Channel',
    'No catalogs, only streams and dozens of subtitles: good ones, guarded ones, odd ones and dead ones, with the free text real sources write.'
  ),
  resources: [
    {
      name: 'stream',
      types: ['movie', 'series'],
      idPrefixes: ['dodo:', 'tt99999', 'dodoanime:', 'dodolarge:'],
    },
    {
      name: 'subtitles',
      types: ['movie', 'series'],
      idPrefixes: ['dodo:', 'tt99999', 'dodoanime:'],
    },
  ],
  types: ['movie', 'series'],
  catalogs: [],
  // The streams below include torrents and a magnet link; the app refuses them and warns about this add-on.
  behaviorHints: { p2p: true },
};
export const streamsManifest = manifest;

/** The names of files with their resolution; sizes in the text are what a real file would have. */
const fileName = (
  title: string,
  episode: string | undefined,
  quality: string,
  ending: string
): string => {
  const code = /^S(\d+) E(\d+)/.exec(episode ?? '');
  const tag = code ? ` S${code[1].padStart(2, '0')}E${code[2].padStart(2, '0')}` : '';
  return `${title.replace(/[^\p{L}\p{N}]+/gu, ' ').trim()}${tag} ${quality}.${ending}`;
};

const listFor = (id: string, now: number): Stream[] => {
  const subject = subjectOf(id);
  if (!subject || subject.live) return [];
  const base = `{self}/media/${id}`;
  const guarded = `{self}/guarded/${id}`;
  const named = (quality: string, ending: string) =>
    fileName(subject.title, subject.episode, quality, ending);
  const proxyHeaders = {
    request: { [PASS.name]: PASS.value, Referer: 'https://example.com/harbour/' },
    response: { 'Content-Type': 'video/mp4' },
  };
  // What extended add-ons say about a stream, on the first three; the others say nothing.
  const facts = (service: string, cached: boolean, indexer: string, daysAgo: number) => ({
    service,
    cached,
    indexer,
    publishDate: new Date(now - daysAgo * 86_400_000).toISOString(),
    duration: subject.minutes * 60,
  });
  return [
    {
      name: 'Back Channel\n4K HDR',
      description: `${named('2160p HEVC', 'mp4')}\n💾 18.4 GB  🔊 English\n⚡ harbour-2`,
      url: `${base}/clip-2160p-hevc.mp4`,
      behaviorHints: {
        bingeGroup: 'back-2160p-hevc',
        notWebReady: true,
        filename: named('2160p HEVC', 'mp4'),
        ...facts('Kelp', true, 'Lighthouse Index', 2),
      },
    },
    {
      name: 'Back Channel\n1080p',
      description: `${named('1080p', 'mkv')}\n💾 9.71 GB  🔊 EN / DE / JA / FR (DTS) + commentary\n💬 EN DE ES JA AR FR  🔖 chapters`,
      url: `${base}/clip-1080p.mkv`,
      behaviorHints: {
        bingeGroup: 'back-1080p-mkv',
        notWebReady: true,
        filename: named('1080p', 'mkv'),
        ...facts('Harbour', false, 'Tide Archive', 20),
      },
      subtitles: [
        { id: 'back-spa', lang: 'spa', url: `{self}/subs/${id}/spa.srt` },
        { id: 'back-fra', lang: 'French (forced)', url: `{self}/subs/${id}/fra.srt` },
      ],
    },
    // The older field `title` instead of `description`, still widely used.
    {
      name: 'Back Channel\n1080p',
      title: `${named('1080p', 'mp4')}\n💾 4.2 GB  🔊 English, German`,
      url: `${base}/clip-1080p.mp4`,
      behaviorHints: { bingeGroup: 'back-1080p-mp4', ...facts('Kelp', true, 'Tide Archive', 200) },
    },
    {
      name: 'Back Channel\n1080p',
      description: `${named('1080p Styled', 'mkv')}\n💾 2.1 GB  🔊 Japanese\n💬 EN, EN with signs and a font`,
      url: `${base}/clip-styled.mkv`,
      behaviorHints: { bingeGroup: 'back-styled', notWebReady: true },
    },
    {
      name: 'Back Channel\n720p',
      description: `${named('720p Disc', 'm2ts')}\n💾 6.3 GB  🔊 English, German`,
      url: `${base}/clip-disc.m2ts`,
      behaviorHints: { bingeGroup: 'back-disc', notWebReady: true },
    },
    {
      name: 'Back Channel\nHLS',
      description: `Adaptive · full length · ${subject.minutes} min\n🔊 EN DE ES  💬 EN DE JA`,
      url: `${base}/master.m3u8`,
      behaviorHints: { bingeGroup: 'back-hls' },
    },
    {
      name: 'Back Channel 🔒\n720p',
      description: `${named('720p.WEB', 'mp4')}\n💾 1.4 GB · needs its own request headers`,
      url: `${guarded}/clip-720p.mp4`,
      behaviorHints: { bingeGroup: 'back-guarded-720p', notWebReady: true, proxyHeaders },
    },
    {
      name: 'Back Channel 🔒\nHLS',
      description: 'Adaptive · every segment needs the headers',
      url: `${guarded}/master.m3u8`,
      behaviorHints: {
        bingeGroup: 'back-guarded-hls',
        notWebReady: true,
        proxyHeaders: { request: proxyHeaders.request },
      },
    },
    {
      name: 'Back Channel\n480p',
      description: 'Behind a redirect · 640 MB',
      url: `{self}/odd/moved/${id}/clip-480p.mp4`,
      behaviorHints: { bingeGroup: 'back-480p' },
    },
    {
      name: 'Back Channel\n360p',
      description: `One file, ${subject.minutes} min · slow to start the first time`,
      url: `${base}/full-360p.mp4`,
      behaviorHints: { bingeGroup: 'back-360p-full' },
    },
    sampleStream(id),
    {
      name: 'Back Channel 🇩🇪\n720p',
      description: 'Only for Germany, Austria and Switzerland',
      url: `${base}/clip-720p.mp4`,
      behaviorHints: { countryWhitelist: ['deu', 'aut', 'che'], bingeGroup: 'back-dach' },
    },
    {
      name: 'Back Channel ⚠️',
      description: 'Too short: a notice instead of the film',
      url: `${base}/notice.mp4`,
    },
    { name: 'Back Channel ⚠️', description: 'Gone: answers 404', url: '{self}/odd/gone.mp4' },
    { name: 'Back Channel ⚠️', description: 'Silent: never answers', url: '{self}/odd/silent' },
    {
      name: 'Back Channel ⚠️',
      description: 'A web page instead of a video',
      url: '{self}/odd/page.mp4',
    },
    { name: 'Back Channel ⚠️', description: 'Breaks off in the middle', url: '{self}/odd/cut.mp4' },
    {
      name: 'Back Channel ⚠️',
      description: 'Guarded, but the headers are not mentioned: answers 403',
      url: `${guarded}/clip-720p.mp4`,
    },
    {
      name: 'Back Channel ⚠️',
      description: 'MKV, damaged in the middle',
      url: `${base}/clip-damaged.mkv`,
    },
    // Belongs to a channel, but nobody says so.
    {
      name: 'Back Channel ⚠️',
      description: 'Length unknown: an endless line',
      url: '{self}/media/dodo:tv:moss/line.ts',
    },
    // Forty zeros are no torrent anybody could have. It checks how the app shows and refuses it.
    {
      name: 'Back Channel\nUnsupported',
      description: 'Not a real torrent',
      infoHash: '0'.repeat(40),
      fileIdx: 0,
      sources: ['dht:0000000000000000000000000000000000000000'],
      behaviorHints: { bingeGroup: 'back-unsupported' },
    },
    {
      name: 'Back Channel\nUnsupported',
      description: 'Not a real magnet link',
      url: 'magnet:?xt=urn:btih:0000000000000000000000000000000000000000',
    },
    { name: 'Website', description: 'Opens in the browser', externalUrl: 'https://example.com/' },
  ];
};

/** Every language eight times, as the large sources answer, and what goes wrong with single files. */
const captionsFor = (id: string): Subtitle[] => {
  const subject = subjectOf(id);
  if (!subject || subject.live) return [];
  const base = `{self}/subs/${id}`;
  const dozens = Array.from({ length: 8 }, (_, i) =>
    languages.map(({ code }) => ({
      id: `${code}-${i + 1}`,
      lang: code,
      url: `${base}/${code}.srt?copy=${i + 1}`,
    }))
  ).flat();
  return [
    ...dozens,
    { id: 'forced', lang: 'German (forced)', url: `${base}/deu.srt?forced` },
    { id: 'damaged', lang: 'ger', url: `${base}/deu-damaged.srt` },
    { id: 'utf16', lang: 'fre', url: `${base}/fra-utf16.srt` },
    { id: 'nameless', lang: 'Unknown', url: `${base}/eng.srt?nameless` },
    { id: 'gone', lang: 'ita', url: '{self}/odd/gone.mp4' },
    { id: 'silent', lang: 'nld', url: '{self}/odd/silent' },
    { id: 'page', lang: 'pol', url: '{self}/odd/page.mp4' },
  ];
};

export const streamsAddon = (options: Options): Route =>
  routeOf(
    buildAddon(manifest, {
      stream: async ({ id }) => {
        const [prefix, block, episode] = id.split(':');
        const placeholder =
          prefix === 'dodoanime' &&
          blockById.get(block)?.art === 'captain-comet-ramen' &&
          Number(episode) > RAMEN_REAL;
        return {
          streams:
            placeholder || !videoIsOut(id, clock(options)) ? [] : listFor(id, clock(options)),
          cacheMaxAge: 60,
        };
      },
      subtitles: async ({ id }) => ({ subtitles: captionsFor(id), cacheMaxAge: 3600 }),
    })
  );

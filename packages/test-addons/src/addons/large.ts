import type { ServerResponse } from 'node:http';

import sharp from 'sharp';

import { escapeXml } from '../art/draw';
import { buildAddon, Manifest, MetaPreview, NotFound, Route, routeOf } from '../protocol';
import { STACK_SIZE, stackName, STACKS, StackTitle, stackTitle, stackType } from '../world/stacks';
import { addonIdentity } from './identity';
import { pageOf } from './shape';

const PAGE = 100;

const manifest: Manifest = {
  ...addonIdentity(
    'large',
    'The Stacks',
    'Twenty catalogs with a thousand titles each. Every poster is drawn on request and has its own address.'
  ),
  resources: ['catalog', 'meta', 'stream'],
  types: ['movie', 'series'],
  idPrefixes: ['dodolarge:'],
  catalogs: Array.from({ length: STACKS }, (_, stack) => ({
    type: stackType(stack),
    id: `stack-${stack}`,
    name: stackName(stack),
    extra: [{ name: 'skip' as const }],
  })),
};
export const largeManifest = manifest;

const preview = (stack: number, title: StackTitle): MetaPreview => ({
  id: title.id,
  type: stackType(stack),
  name: title.name,
  releaseInfo: String(title.year),
  poster: `{self}/drawn/${title.id.split(':').slice(1).join('/')}.jpg`,
});

const find = (id: string): [number, StackTitle] => {
  const [, stack, index] = id.split(':').map(Number);
  if (!(stack >= 0 && stack < STACKS && index >= 0 && index < STACK_SIZE))
    throw new NotFound(`No title ${id}`);
  return [stack, stackTitle(stack, index)];
};

/** A plain but distinct poster: two colours, one shape and the name. Takes a few milliseconds. */
const drawPoster = (stack: number, title: StackTitle): Promise<Buffer> => {
  const { hue, name, year } = title;
  const index = Number(title.id.split(':')[2]);
  const shapes = [
    `<circle cx="150" cy="190" r="${70 + (index % 40)}"/>`,
    `<path d="M20 330L150 ${80 + (index % 60)}L280 330Z"/>`,
    `<path d="M0 250Q75 ${150 + (index % 80)} 150 250T300 250V340H0Z"/>`,
    `<rect x="${60 + (index % 30)}" y="90" width="150" height="220" transform="rotate(${(index % 50) - 25} 150 200)"/>`,
  ];
  const [one, two] = name.split(' ');
  return sharp(
    Buffer.from(
      `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="450"><defs><linearGradient id="g" x2="0" y2="1"><stop stop-color="hsl(${hue},55%,42%)"/><stop offset="1" stop-color="hsl(${(hue + 40) % 360},60%,14%)"/></linearGradient></defs><rect width="300" height="450" fill="url(#g)"/><g fill="hsl(${(hue + 180) % 360},70%,72%)">${shapes[(index + stack) % 4]}</g><rect y="330" width="300" height="120" fill="hsl(${(hue + 40) % 360},60%,12%)"/><g fill="#fff" font-family="Helvetica Neue, Arial" font-weight="700" font-size="34"><text x="22" y="375">${escapeXml(one)}</text><text x="22" y="410">${escapeXml(two)}</text></g><text x="22" y="434" fill="#fff" opacity="0.6" font-family="Arial" font-size="14">${year} · ${stack + 1}/${index + 1}</text></svg>`
    )
  )
    .jpeg({ quality: 70 })
    .toBuffer();
};

const sendPoster = async (path: string, response: ServerResponse): Promise<boolean> => {
  const match = /^\/drawn\/(\d{1,2})\/(\d{1,3})\.jpg$/.exec(path);
  if (!match || Number(match[1]) >= STACKS) return false;
  const picture = await drawPoster(
    Number(match[1]),
    stackTitle(Number(match[1]), Number(match[2]))
  );
  response.writeHead(200, {
    'Content-Type': 'image/jpeg',
    'Content-Length': picture.length,
    'Cache-Control': 'public, max-age=86400',
  });
  response.end(picture);
  return true;
};

export const largeAddon = (): Route => {
  const route = routeOf(
    buildAddon(manifest, {
      catalog: async ({ id, extra }) => {
        const stack = Number(/^stack-(\d+)$/.exec(id)?.[1] ?? -1);
        if (!(stack >= 0 && stack < STACKS)) throw new NotFound(`No catalog ${id}`);
        const numbers = pageOf(
          Array.from({ length: STACK_SIZE }, (_, i) => i),
          extra.skip,
          PAGE
        );
        return {
          metas: numbers.map((index) => preview(stack, stackTitle(stack, index))),
          cacheMaxAge: 3600,
        };
      },
      meta: async ({ id }) => {
        const [stack, title] = find(id);
        const base = preview(stack, title);
        const description = `Number ${id.split(':')[2]} of ${stackName(stack)}. There are 19,999 more.`;
        return {
          meta:
            base.type === 'movie'
              ? { ...base, description, runtime: '95 min' }
              : {
                  ...base,
                  description,
                  videos: Array.from({ length: 6 }, (_, i) => ({
                    id: `${id}:1:${i + 1}`,
                    title: `Part ${i + 1}`,
                    season: 1,
                    episode: i + 1,
                    released: `${title.year}-0${i + 1}-01T00:00:00.000Z`,
                  })),
                },
          cacheMaxAge: 3600,
        };
      },
      stream: async ({ id }) => {
        find(id);
        return {
          streams: [
            {
              name: 'The Stacks',
              description: 'Test clip of 26 seconds',
              url: '{self}/assets/media/skerry-signal.mp4',
            },
          ],
        };
      },
    })
  );
  return (request, response, next) => {
    void sendPoster(request.url ?? '', response).then((sent) => {
      if (!sent) route(request, response, next);
    }, next);
  };
};

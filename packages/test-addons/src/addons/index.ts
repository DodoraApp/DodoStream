import { Options, Role } from '../cast';
import { configurePage } from '../configure';
import { Manifest, Route } from '../protocol';
import { animeAddon, animeManifest } from './anime';
import { brokenAddon, brokenManifest } from './broken';
import { collectionsAddon, collectionsManifest } from './collections';
import { largeAddon, largeManifest } from './large';
import { liveAddon, liveManifest } from './live';
import { mainAddon, mainManifest } from './main';
import { overlapAddon, overlapManifest } from './overlap';
import {
  downAddon,
  flakyAddon,
  shelfManifest,
  slowAddon,
  twinAddon,
  twinManifest,
} from './shelves';
import { streamsAddon, streamsManifest } from './streams';

const MANIFESTS: Record<Role, Manifest> = {
  main: mainManifest,
  overlap: overlapManifest,
  streams: streamsManifest,
  'twin-a': twinManifest,
  'twin-b': twinManifest,
  slow: shelfManifest('slow'),
  flaky: shelfManifest('flaky'),
  down: shelfManifest('down'),
  broken: brokenManifest,
  large: largeManifest,
  live: liveManifest,
  anime: animeManifest,
  collections: collectionsManifest,
};
export const manifestOf = (role: Role): Manifest => MANIFESTS[role];

const routes: Record<Role, (options: Options) => Route> = {
  main: (options) => mainAddon(options, manifestOf),
  overlap: overlapAddon,
  streams: streamsAddon,
  'twin-a': twinAddon,
  'twin-b': twinAddon,
  slow: slowAddon,
  flaky: flakyAddon,
  down: downAddon,
  broken: brokenAddon,
  large: largeAddon,
  live: liveAddon,
  anime: animeAddon,
  collections: collectionsAddon,
};

/** The add-on of a role, with a page for its settings if it has any. */
export const addonOf = (role: Role, options: Options): Route => {
  const route = routes[role](options);
  const manifest = manifestOf(role);
  return (request, response, next) => {
    const url = request.url ?? '/';
    if (url === '/' || (manifest.config && /^\/([^/]+\/)?configure$/.test(url))) {
      response
        .writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' })
        .end(configurePage(manifest));
      return;
    }
    route(request, response, next);
  };
};

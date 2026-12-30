import { once } from 'node:events';
import { createReadStream } from 'node:fs';
import { readFile, stat } from 'node:fs/promises';
import { createServer, IncomingMessage, Server, ServerResponse } from 'node:http';
import { extname, join, normalize } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';

import { addonOf } from './addons';
import { ASSETS } from './assets';
import { clock, DEFAULTS, Options, PORTS, Role } from './cast';
import { NoEncoder, SEGMENT } from './media/clips';
import { mediaAnswer, newestSegment, PASS } from './media/routes';

const TYPES: Record<string, string> = {
  '.jpg': 'image/jpeg',
  '.png': 'image/png',
  '.gif': 'image/gif',
  '.webp': 'image/webp',
  '.mp4': 'video/mp4',
  '.mkv': 'video/x-matroska',
  '.m2ts': 'video/mp2t',
  '.mpegts': 'video/mp2t',
};

export interface LogEntry {
  role: Role;
  /** Number of this request at this add-on, starting at 1. */
  count: number;
  path: string;
  /** Requests this add-on was working on at the moment, this one included. */
  open: number;
  /** 0: the connection ended without an answer. */
  status: number;
  milliseconds: number;
}

export interface LineUpServer {
  address: (role: Role) => string;
  log: LogEntry[];
  close: () => Promise<void>;
}

const sendFile = async (
  request: IncomingMessage,
  response: ServerResponse,
  file: string,
  cache: string
): Promise<void> => {
  const { size } = await stat(file);
  const headers: Record<string, string | number> = {
    'Content-Type': TYPES[extname(file)] ?? 'application/octet-stream',
    'Accept-Ranges': 'bytes',
    'Cache-Control': cache,
  };
  const range = /^bytes=(\d*)-(\d*)$/.exec(request.headers.range ?? '');
  let [from, to] = [0, size - 1];
  if (range && (range[1] || range[2])) {
    from = range[1] ? Number(range[1]) : Math.max(0, size - Number(range[2]));
    to = range[1] && range[2] ? Math.min(Number(range[2]), size - 1) : size - 1;
    if (from > to || from >= size) {
      response.writeHead(416, { 'Content-Range': `bytes */${size}` }).end();
      return;
    }
    headers['Content-Range'] = `bytes ${from}-${to}/${size}`;
  }
  headers['Content-Length'] = to - from + 1;
  response.writeHead(headers['Content-Range'] ? 206 : 200, headers);
  if (request.method === 'HEAD') response.end();
  else
    createReadStream(file, { start: from, end: to })
      .on('error', () => response.destroy())
      .pipe(response);
};

/**
 * A moving picture of 9 MB, sent in pieces without announcing its length: the app must break off and keep nothing. It is
 * made here, so that no large file is in the repository.
 */
const sendOversized = async (response: ServerResponse): Promise<void> => {
  const filler = Buffer.alloc(64 * 1024);
  response.writeHead(200, { 'Content-Type': 'image/gif', 'Cache-Control': 'no-store' });
  response.write(await readFile(join(ASSETS, 'animated/the-last-cartographer.gif')));
  for (let sent = 0; sent < OVERSIZED && !response.destroyed; sent += filler.length) {
    if (!response.write(filler))
      await Promise.race([once(response, 'drain'), once(response, 'close')]);
  }
  response.end();
};

const OVERSIZED = 9_000_000;

/** Begins with the last finished segment and goes on with each new one, until somebody hangs up. */
const sendLine = async (
  response: ServerResponse,
  segment: (sequence: number) => Promise<string>,
  now: () => number,
  lastsMs = Number.POSITIVE_INFINITY
): Promise<void> => {
  const end = now() + lastsMs;
  let sequence = newestSegment(now());
  response.writeHead(200, { 'Content-Type': 'video/mp2t', 'Cache-Control': 'no-store' });
  while (!response.destroyed && now() < end) {
    if (sequence > newestSegment(now())) {
      const wait = (sequence + 1) * SEGMENT * 1000 - now();
      await sleep(Math.max(10, Math.min(wait, end - now())), undefined, { ref: false });
      continue;
    }
    const file = createReadStream(await segment(sequence));
    for await (const chunk of file) {
      if (response.destroyed) return;
      if (!response.write(chunk))
        await Promise.race([once(response, 'drain'), once(response, 'close')]);
    }
    sequence += 1;
  }
  response.destroy();
};

const plain = (response: ServerResponse, status: number, text: string, headers = {}): void => {
  response
    .writeHead(status, { 'Content-Type': 'text/plain; charset=utf-8', ...headers })
    .end(`${text}\n`);
};

/** Pictures and media are the same at every add-on. Answers whether the path was one of them. */
const serveShared = async (
  request: IncomingMessage,
  response: ServerResponse,
  path: string[],
  options: Options
): Promise<boolean> => {
  if (path[0] === 'assets') {
    const file = normalize(join(ASSETS, ...path.slice(1)));
    const known =
      file.startsWith(`${ASSETS}/`) && (await stat(file).catch(() => undefined))?.isFile();
    if (known) await sendFile(request, response, file, 'public, max-age=86400');
    else plain(response, 404, 'No such picture');
    return true;
  }
  if (path[0] === 'oversized.gif') {
    await sendOversized(response);
    return true;
  }
  let inside = path;
  if (path[0] === 'guarded') {
    if (request.headers[PASS.name.toLowerCase()] !== PASS.value) {
      plain(response, 403, `The header ${PASS.name} is missing or wrong`);
      return true;
    }
    inside = ['media', ...path.slice(1)];
  }
  if (!['media', 'subs', 'odd'].includes(inside[0])) return false;
  try {
    const answer = await mediaAnswer(inside, clock(options));
    if (!answer) plain(response, 404, 'No such clip');
    else if ('file' in answer && !('odd' in answer))
      await sendFile(request, response, answer.file, 'public, max-age=3600');
    else if ('redirect' in answer) response.writeHead(302, { Location: answer.redirect }).end();
    else if ('text' in answer) {
      const body = Buffer.from(answer.text);
      response.writeHead(200, {
        'Content-Type': answer.type,
        'Content-Length': body.length,
        'Cache-Control': answer.cache ?? 'public, max-age=3600',
      });
      response.end(request.method === 'HEAD' ? undefined : body);
    } else if (answer.odd === 'line') {
      await sendLine(response, answer.segment, () => clock(options), answer.lastsMs);
    } else if (answer.odd === 'cut') {
      const { size } = await stat(answer.file);
      response.writeHead(200, { 'Content-Type': 'video/mp4', 'Content-Length': size });
      createReadStream(answer.file, { end: Math.floor(size / 2) })
        .on('close', () => response.destroy())
        .pipe(response, { end: false });
    }
    // `silent` is left open on purpose.
  } catch (error) {
    if (response.headersSent) response.destroy();
    else if (error instanceof NoEncoder)
      plain(response, 503, 'This clip is made with ffmpeg, and ffmpeg was not found');
    else {
      console.error(error);
      plain(response, 500, 'The clip could not be made');
    }
  }
  return true;
};

/** Host names a device may use to reach this computer; anything else in the header is not repeated. */
const ownAddress = (request: IncomingMessage, port: number): string => {
  const host = request.headers.host ?? '';
  return /^[a-z0-9.-]+(:\d+)?$/i.test(host) ? host : `127.0.0.1:${port}`;
};

/**
 * Data contains `{self}` and `{at:<role>}` instead of addresses. They are filled in from the address
 * the device used, so the same data works on this computer and in an emulator.
 */
const fillAddresses = (response: ServerResponse, host: string, offset: number): void => {
  const name = host.replace(/:\d+$/, '');
  const end = response.end.bind(response);
  const fill = (text: string): string =>
    text
      .replaceAll('{self}', `http://${host}`)
      .replace(/\{at:([a-z-]+)\}/g, (whole, role: string) =>
        role in PORTS ? `http://${name}:${PORTS[role as Role] + offset}` : whole
      )
      .replaceAll('{self-encoded}', encodeURIComponent(`http://${host}`));
  response.end = ((chunk?: unknown, ...rest: []) =>
    typeof chunk === 'string'
      ? end(fill(chunk), ...rest)
      : end(chunk, ...rest)) as typeof response.end;
};

export interface StartOptions extends Partial<Options> {
  host?: string;
  /** Added to every port, so tests can run beside a started line-up. */
  portOffset?: number;
  onRequest?: (entry: LogEntry) => void;
}

export const startLineUp = async (
  roles: Role[],
  start: StartOptions = {}
): Promise<LineUpServer> => {
  const { host = '127.0.0.1', portOffset = 0, onRequest, ...rest } = start;
  const options: Options = { ...DEFAULTS, ...rest };
  const log: LogEntry[] = [];
  const servers: Server[] = [];

  for (const role of roles) {
    const addon = addonOf(role, options);
    const port = PORTS[role] + portOffset;
    let [count, open] = [0, 0];
    const server = createServer((request, response) => {
      const started = performance.now();
      const path = (request.url ?? '/').split('?')[0];
      open += 1;
      count += 1;
      const entry: LogEntry = { role, count, path, open, status: 0, milliseconds: 0 };
      response.on('close', () => {
        open -= 1;
        entry.status = response.writableFinished ? response.statusCode : 0;
        entry.milliseconds = Math.round(performance.now() - started);
        onRequest?.(entry);
      });
      log.push(entry);
      response.setHeader('Access-Control-Allow-Origin', '*');
      void (async () => {
        let parts: string[];
        try {
          parts = path.split('/').slice(1).map(decodeURIComponent);
        } catch {
          plain(response, 400, 'Bad address');
          return;
        }
        if (request.method !== 'GET' && request.method !== 'HEAD')
          return plain(response, 405, 'Only GET');
        if (await serveShared(request, response, parts, options)) return undefined;
        // The SDK reads `extra` from the raw address and does not expect a query in it.
        request.url = path;
        fillAddresses(response, ownAddress(request, port), portOffset);
        return addon(request, response, () => plain(response, 404, 'Not found'));
      })().catch((error: unknown) => {
        console.error(error);
        if (response.headersSent) response.destroy();
        else plain(response, 500, 'Server error');
      });
    });
    // A live stream asks every 6.4 s; Node would hang up after 5 s and make each request a new one.
    server.keepAliveTimeout = 60_000;
    await new Promise<void>((resolve, reject) => {
      server.once('error', reject);
      server.listen(port, host, resolve);
    }).catch(async (error: unknown) => {
      servers.forEach((one) => one.close());
      throw error;
    });
    servers.push(server);
  }
  return {
    address: (role) => `http://127.0.0.1:${PORTS[role] + portOffset}`,
    log,
    close: async () => {
      await Promise.all(
        servers.map(
          (server) =>
            new Promise<void>((resolve) => {
              server.close(() => resolve());
              server.closeAllConnections();
            })
        )
      );
    },
  };
};

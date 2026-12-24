import { appendFileSync, writeFileSync } from 'node:fs';
import { networkInterfaces } from 'node:os';
import { parseArgs } from 'node:util';

import { TWIN_SETTINGS } from './addons/shelves';
import { DEFAULTS, JOBS, LINE_UPS, LineUp, Options, PORTS, Role, ROLES } from './cast';
import { startLineUp } from './http';

const USAGE = `pnpm --filter @dodostream/test-addons start [line-up] [options]

Line-ups   normal   ${LINE_UPS.normal.join(', ')}
           rough    normal + slow, flaky, down, broken
           many     rough + twin-a, twin-b, large, live, anime (default)

--only a,b         only these add-ons
--slow-ms 8000     delay of slow
--down silent      silent: never answers · reset: cuts the connection
                   For a refused connection install down, then restart without it (--without down)
--without a,b      leave these out of the line-up
--renumber off     Iron Kettle Knights in main: off: two seasons · complete: one long season
                   · partial: one long season that cannot be matched completely
--now <ISO time>   the servers' clock starts here
--network          listen on the whole network instead of this computer only
--log <file>       write every request as a line of JSON
--quiet            do not print requests
`;

const write = (text: string): void => void process.stdout.write(`${text}\n`);
const fail = (text: string): never => {
  console.error(`${text}\n\n${USAGE}`);
  process.exit(2);
};
const isRole = (name: string): name is Role => name in PORTS;
const isLineUp = (name: string): name is LineUp => Object.hasOwn(LINE_UPS, name);
const roleList = (text: string): Role[] =>
  text
    .split(',')
    .map((name) =>
      isRole(name) ? name : fail(`Unknown add-on ${name}. Known: ${ROLES.join(', ')}`)
    );

const { values, positionals } = parseArgs({
  allowPositionals: true,
  options: {
    only: { type: 'string' },
    without: { type: 'string' },
    'slow-ms': { type: 'string' },
    down: { type: 'string' },
    renumber: { type: 'string' },
    now: { type: 'string' },
    network: { type: 'boolean' },
    log: { type: 'string' },
    quiet: { type: 'boolean' },
    help: { type: 'boolean', short: 'h' },
  },
});
if (values.help) {
  write(USAGE);
  process.exit(0);
}

const lineUp = positionals[0] ?? 'many';
if (!isLineUp(lineUp)) fail(`Unknown line-up ${lineUp}`);
const without = values.without ? roleList(values.without) : [];
const roles = (
  values.only ? roleList(values.only) : isLineUp(lineUp) ? LINE_UPS[lineUp] : []
).filter((role) => !without.includes(role));

const options: Options = { ...DEFAULTS };
if (values['slow-ms']) options.slowMs = Number(values['slow-ms']);
if (!(options.slowMs >= 0)) fail('--slow-ms needs a number');
if (values.down)
  options.down =
    values.down === 'silent' || values.down === 'reset'
      ? values.down
      : fail('--down is silent or reset');
if (values.renumber)
  options.renumber =
    values.renumber === 'off' || values.renumber === 'complete' || values.renumber === 'partial'
      ? values.renumber
      : fail('--renumber is off, complete or partial');
if (values.now) options.clockOffset = Date.parse(values.now) - Date.now();
if (Number.isNaN(options.clockOffset)) fail('--now needs an ISO time such as 2026-12-24T20:15:00Z');

if (values.log) writeFileSync(values.log, '');
const server = await startLineUp(roles, {
  ...options,
  host: values.network ? '0.0.0.0' : '127.0.0.1',
  onRequest: (entry) => {
    // Settings in an address can hold secrets, so the output shows only that there are some.
    const path = entry.path.replace(/^\/(%7B|\{)[^/]*/i, '/{settings}');
    if (values.log) appendFileSync(values.log, `${JSON.stringify({ ...entry, path })}\n`);
    if (!values.quiet)
      write(
        `${entry.role.padEnd(8)} #${String(entry.count).padEnd(4)} ${String(entry.status || 'cut').padEnd(4)} ${String(entry.milliseconds).padStart(6)} ms  ${path}`
      );
  },
}).catch((error: Error) => fail(`Could not start: ${error.message}`));

const settings = (role: Role): string => {
  const chosen = TWIN_SETTINGS[role];
  return chosen ? `/${encodeURIComponent(JSON.stringify(chosen))}` : '';
};
const hosts = ['127.0.0.1', '10.0.2.2'];
if (values.network)
  hosts.push(
    ...Object.values(networkInterfaces())
      .flatMap((list) => list ?? [])
      .filter((one) => one.family === 'IPv4' && !one.internal)
      .map((one) => one.address)
  );

write(
  `${values.only ? 'Selection' : `Line-up ${lineUp}`}: ${roles.length} add-ons, clock ${new Date(Date.now() + options.clockOffset).toISOString()}\n`
);
for (const role of roles) {
  write(`${role}: ${JOBS[role]}`);
  for (const host of hosts)
    write(`  stremio://${host}:${PORTS[role]}${settings(role)}/manifest.json`);
}
write(
  '\n127.0.0.1 is this computer, 10.0.2.2 the same computer seen from an Android emulator.\nIn a browser use http:// instead of stremio://. Ready. Ctrl+C stops everything.\n'
);

const stop = async (): Promise<void> => {
  await server.close();
  write('\nRequests and most at the same time:');
  for (const role of roles) {
    const own = server.log.filter((entry) => entry.role === role);
    write(
      `  ${role.padEnd(8)} ${String(own.length).padStart(5)}  ${Math.max(0, ...own.map((entry) => entry.open))}`
    );
  }
  process.exit(0);
};
process.on('SIGINT', () => void stop());
process.on('SIGTERM', () => void stop());

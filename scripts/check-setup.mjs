#!/usr/bin/env node
// Says which tools for building and testing DodoStream are missing on this computer.
//
// pnpm check:setup

import { execFileSync, spawnSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

const major = (version) => Number(version?.split('.')[0]);

// The oldest Java that the Gradle of this repository runs with.
const GRADLE_JAVA = 17;

/** The major versions the repository asks for, from `.tool-versions` and `package.json`. */
export const wanted = (toolVersions, packageJson) => ({
  java: Number(/^java\s+(?:\S*-)?(\d+)/m.exec(toolVersions)?.[1]),
  node: Number(/^nodejs\s+(\d+)/m.exec(toolVersions)?.[1]),
  pnpm: Number(/^pnpm@(\d+)/.exec(JSON.parse(packageJson).packageManager)?.[1]),
});

/**
 * One entry for each tool. `found` holds what the computer has: the versions of its JDKs, of Node and pnpm, the folder
 * of the Android SDK and whether ffmpeg runs.
 */
export const check = (needs, found) => [
  {
    name: `JDK ${needs.java}`,
    ok: found.java.some((version) => major(version) === needs.java),
    // Any Java that can run Gradle will do: it then downloads the right one for the build.
    optional: found.java.some((version) => major(version) >= GRADLE_JAVA),
    hint: `Install Temurin ${needs.java} (https://adoptium.net), or let Gradle download it on the first build.`,
  },
  {
    name: 'Android SDK',
    ok: Boolean(found.androidSdk),
    hint: 'Install Android Studio, or set ANDROID_HOME or sdk.dir in local.properties.',
  },
  {
    name: `Node.js ${needs.node} or newer`,
    ok: major(found.node) >= needs.node,
    hint: `Install Node.js ${needs.node}.`,
  },
  {
    name: `pnpm ${needs.pnpm}`,
    ok: major(found.pnpm) === needs.pnpm,
    hint: 'Run "corepack enable", or see https://pnpm.io/installation.',
  },
  {
    name: 'ffmpeg',
    ok: found.ffmpeg,
    optional: true,
    hint: 'Only for the clips of the test add-ons and their tests.',
  },
];

export const report = (results) =>
  results
    .map(({ name, ok, optional, hint }) => {
      if (ok) return `✓ ${name}`;
      return `${optional ? '○' : '✗'} ${name} is missing${optional ? ' (optional)' : ''}. ${hint}`;
    })
    .join('\n');

/** What a command prints to either stream, or `''` when it does not run. */
const output = (command, args) => {
  const result = spawnSync(command, args, { encoding: 'utf8' });
  return result.status === 0 ? `${result.stdout}${result.stderr}` : '';
};

const javaVersions = () => {
  const homes = [process.env.JAVA_HOME].filter(Boolean);
  if (process.platform === 'darwin') {
    try {
      homes.push(
        execFileSync('/usr/libexec/java_home', ['-v', '21'], {
          encoding: 'utf8',
          stdio: ['ignore', 'pipe', 'ignore'],
        }).trim()
      );
    } catch {
      // No such JDK is registered with macOS.
    }
  }
  return [...homes.map((home) => path.join(home, 'bin', 'java')), 'java']
    .map((java) => /version "([^"]+)"/.exec(output(java, ['-version']))?.[1])
    .filter(Boolean);
};

const androidSdk = () => {
  const properties = path.join(ROOT, 'local.properties');
  const fromProperties = existsSync(properties)
    ? /^sdk\.dir=(.+)$/m.exec(readFileSync(properties, 'utf8'))?.[1].trim()
    : undefined;
  // Java's properties files escape the colon and the backslashes of a Windows path.
  return [
    fromProperties?.replace(/\\(.)/g, '$1'),
    process.env.ANDROID_HOME,
    process.env.ANDROID_SDK_ROOT,
  ].find((folder) => folder && existsSync(folder));
};

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const read = (file) => readFileSync(path.join(ROOT, file), 'utf8');
  const results = check(wanted(read('.tool-versions'), read('package.json')), {
    java: javaVersions(),
    androidSdk: androidSdk(),
    node: process.versions.node,
    pnpm: output('pnpm', ['--version']).trim(),
    ffmpeg: output('ffmpeg', ['-version']) !== '',
  });
  process.stdout.write(`${report(results)}\n`);
  process.exitCode = results.some(({ ok, optional }) => !ok && !optional) ? 1 : 0;
}

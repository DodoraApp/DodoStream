#!/usr/bin/env node
// Checks a signed APK and copies it under the names of a release.
//
// node scripts/release-files.mjs <apk> <target folder> [tag]

import { execFileSync } from 'node:child_process';
import { copyFileSync, mkdirSync, readdirSync, readFileSync } from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

export const APP_ID = 'app.dodora.dodostream';
// The key of every release so far. Android refuses an update that is signed with another one.
export const FINGERPRINT = 'e2783e3ee7292aa37bfb8cc5d670e5cbd036b68641480a213ed5ec71e7166faf';

const ABIS = ['arm64-v8a', 'armeabi-v7a', 'x86_64', 'x86'];

export const readVersion = (properties) => {
  const version = /^version=(\d+\.\d+\.\d+)$/m.exec(properties)?.[1];
  if (!version) throw new Error('version.properties has no version.');
  return version;
};

/** Versions up to 0.12 look for a file of their own for each device. The first versions of the new app keep these names, so that they can still update. */
export const releaseNames = (version) => {
  const names = [`DodoStream-${version}-universal.apk`];
  if (/^(0|1\.[0-2])\./.test(version)) {
    for (const variant of ['production', 'production_tv']) {
      for (const abi of ABIS) names.push(`DodoStream-${version}-${variant}-${abi}.apk`);
    }
  }
  return names;
};

export const checkRelease = ({ badging, certificates, tag, version }) => {
  const [, id, name] = /^package: name='([^']+)'.* versionName='([^']+)'/m.exec(badging) ?? [];
  if (id !== APP_ID) throw new Error(`The app ID is ${id}, not ${APP_ID}.`);
  if (name !== version) throw new Error(`The file has version ${name}, not ${version}.`);
  if (tag && tag !== `v${version}`) throw new Error(`The tag is ${tag}, not v${version}.`);
  const fingerprints = [...certificates.matchAll(/certificate SHA-256 digest: ([0-9a-f]+)/g)];
  if (fingerprints.length === 0 || fingerprints.some(([, digest]) => digest !== FINGERPRINT)) {
    throw new Error('The file is not signed with the release key.');
  }
};

const buildTool = (name) => {
  const root = path.join(
    process.env.ANDROID_HOME ?? process.env.ANDROID_SDK_ROOT ?? '',
    'build-tools'
  );
  const newest = readdirSync(root)
    .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
    .at(-1);
  return path.join(root, newest, name);
};

const main = ([apk, target, tag]) => {
  if (!apk || !target) throw new Error('Usage: release-files.mjs <apk> <target folder> [tag]');
  const run = (tool, ...args) => execFileSync(buildTool(tool), args, { encoding: 'utf8' });
  const version = readVersion(readFileSync('version.properties', 'utf8'));
  checkRelease({
    badging: run('aapt2', 'dump', 'badging', apk),
    certificates: run('apksigner', 'verify', '--print-certs', apk),
    tag,
    version,
  });
  mkdirSync(target, { recursive: true });
  for (const name of releaseNames(version)) {
    copyFileSync(apk, path.join(target, name));
    process.stdout.write(`${name}\n`);
  }
};

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    main(process.argv.slice(2));
  } catch (error) {
    process.stderr.write(`${error.message}\n`);
    process.exitCode = 1;
  }
}

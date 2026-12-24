#!/usr/bin/env node
/**
 * Build the Android E2E release APK as a device-free artifact.
 *
 * Usage:
 *   node scripts/e2e/build-release.mjs --profile <phone|tablet|tv> [--abi <abi>] [--app rn|native]
 *
 * Applies the profile's build environment, runs the Expo prebuild and the
 * release Gradle build (or the native `e2e` build type), then prints the
 * selected APK and records artifacts/e2e/<profile>/artifact.json for the
 * agent-device MCP install step. No Metro bundle and no device interaction.
 */
import { spawnSync } from 'node:child_process';
import { mkdirSync, readdirSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

import { createBuildConfig } from './android-build.mjs';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
const APPS = new Set(['rn', 'native']);

export const parseBuildArgs = (argv, env = process.env) => {
  const option = (name) => {
    const index = argv.indexOf(name);
    if (index === -1) return undefined;
    const value = argv[index + 1];
    if (!value || value.startsWith('--')) throw new Error(`missing value for ${name}`);
    return value;
  };

  const abi = option('--abi');
  const profile = option('--profile') ?? 'phone';
  const app = option('--app') ?? 'rn';
  if (!APPS.has(app)) throw new Error(`unknown app: ${app} (expected rn|native)`);
  return {
    profile,
    abi,
    app,
    skipLint: (env.E2E_LINT ?? '0') !== '1',
    addonManifestUrl: env.ADDON_MANIFEST_URL,
  };
};

/** File name parts of each app's release-like APKs; the native ones come from its `e2e` build type. */
const ARTIFACT_NAMES = {
  rn: { prefix: 'app-', suffix: 'release.apk' },
  native: { prefix: 'androidApp-', suffix: 'e2e.apk' },
};

export const selectReleaseArtifact = (apkFiles, abi, app = 'rn') => {
  const { prefix, suffix } = ARTIFACT_NAMES[app];
  if (!abi && apkFiles.includes(`${prefix}universal-${suffix}`)) {
    return `${prefix}universal-${suffix}`;
  }
  const wanted = abi ? `${prefix}${abi}-${suffix}` : `${prefix}${suffix}`;
  if (apkFiles.includes(wanted)) return wanted;
  throw new Error(
    `no matching ${app} release APK (wanted ${wanted}); available: ${apkFiles.sort().join(', ') || 'none'}`
  );
};

const resolveArtifactAbi = (apkFile, app) => {
  const { prefix, suffix } = ARTIFACT_NAMES[app];
  if (apkFile === `${prefix}universal-${suffix}`) return 'universal';
  if (apkFile === `${prefix}${suffix}`) return 'device';
  return apkFile.slice(prefix.length, -`-${suffix}`.length);
};

const runChecked = (command, args, options) => {
  const result = spawnSync(command, args, { stdio: 'inherit', ...options });
  if (result.error) throw result.error;
  if (result.status !== 0) {
    throw new Error(`${command} exited ${result.status ?? 'with an unknown status'}`);
  }
};

const main = () => {
  const { profile, abi, app, skipLint, addonManifestUrl } = parseBuildArgs(process.argv.slice(2));
  const config = createBuildConfig({ profile, addonManifestUrl, app });
  const env = { ...process.env, ...config.environment };

  let apkDirectory;
  if (app === 'native') {
    runChecked('./native/gradlew', ['-p', 'native', ':androidApp:assembleE2e'], { cwd: ROOT, env });
    apkDirectory = path.join(ROOT, 'native', 'androidApp', 'build', 'outputs', 'apk', 'e2e');
  } else {
    runChecked('pnpm', ['exec', 'expo', 'prebuild', '--platform', 'android', '--no-install'], {
      cwd: ROOT,
      env,
    });

    const gradleArgs = ['assembleRelease'];
    if (skipLint) gradleArgs.push('-x', 'lintVitalRelease');
    runChecked('./gradlew', gradleArgs, { cwd: path.join(ROOT, 'android'), env });
    apkDirectory = path.join(ROOT, 'android', 'app', 'build', 'outputs', 'apk', 'release');
  }

  const apkFile = selectReleaseArtifact(readdirSync(apkDirectory), abi, app);
  const apk = path.join(apkDirectory, apkFile);

  const outputDirectory = path.join(ROOT, 'artifacts', 'e2e', profile);
  mkdirSync(outputDirectory, { recursive: true });
  const artifact = {
    app,
    profile,
    abi: resolveArtifactAbi(apkFile, app),
    apk,
    addonManifestUrl: config.addonManifestUrl,
    orientation: config.orientation,
    builtAt: new Date().toISOString(),
  };
  writeFileSync(
    path.join(outputDirectory, 'artifact.json'),
    `${JSON.stringify(artifact, null, 2)}\n`
  );

  process.stdout.write(
    `[e2e:build] ${profile} ${app} release APK: ${apk} (abi: ${artifact.abi})\n`
  );
};

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main();
}

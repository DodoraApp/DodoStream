import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

import { APP_ID, checkRelease, FINGERPRINT, readVersion, releaseNames } from '../release-files.mjs';

const release = {
  badging: `package: name='${APP_ID}' versionCode='100000' versionName='1.0.0' platformBuildVersionName='16'\n`,
  certificates: `Signer #1 certificate SHA-256 digest: ${FINGERPRINT}\n`,
  tag: 'v1.0.0',
  version: '1.0.0',
};

test('reads the version of the repository', () => {
  assert.match(readVersion(readFileSync('version.properties', 'utf8')), /^\d+\.\d+\.\d+$/);
});

test('up to the last 1.2 the file also has the eight old names', () => {
  assert.equal(releaseNames('1.0.0').length, 9);
  assert.ok(releaseNames('1.2.12').includes('DodoStream-1.2.12-production_tv-armeabi-v7a.apk'));
  assert.deepEqual(releaseNames('1.3.0'), ['DodoStream-1.3.0-universal.apk']);
  assert.deepEqual(releaseNames('1.10.0'), ['DodoStream-1.10.0-universal.apk']);
});

test('accepts the right file', () => {
  checkRelease(release);
  checkRelease({ ...release, tag: '' });
});

test('refuses another app, version, tag or key', () => {
  const refused = [
    { badging: release.badging.replace(APP_ID, `${APP_ID}.next`) },
    { version: '1.0.1' },
    { tag: 'v1.0.1' },
    { certificates: release.certificates.replace(FINGERPRINT, 'ab'.repeat(32)) },
    { certificates: '' },
  ];
  for (const change of refused) assert.throws(() => checkRelease({ ...release, ...change }));
});

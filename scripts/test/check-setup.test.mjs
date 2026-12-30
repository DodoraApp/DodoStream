import assert from 'node:assert/strict';
import { test } from 'node:test';

import { check, report, wanted } from '../check-setup.mjs';

const needs = wanted(
  'java temurin-21.0.13+9.0.LTS\nnodejs 22.24.0\n',
  '{"packageManager":"pnpm@10.28.0"}'
);
const complete = {
  java: ['17.0.1', '21.0.13'],
  androidSdk: '/sdk',
  node: '24.0.0',
  pnpm: '10.1.0',
  ffmpeg: true,
};
const missing = (found) =>
  check(needs, { ...complete, ...found })
    .filter(({ ok }) => !ok)
    .map(({ name }) => name);

test('reads the wanted versions from the files of the repository', () => {
  assert.deepEqual(needs, { java: 21, node: 22, pnpm: 10 });
});

test('says which tool is missing or too old', () => {
  assert.deepEqual(missing({}), []);
  assert.deepEqual(missing({ java: [] }), ['JDK 21']);
  assert.deepEqual(missing({ androidSdk: undefined }), ['Android SDK']);
  assert.deepEqual(missing({ node: '20.1.0' }), ['Node.js 22 or newer']);
  assert.deepEqual(missing({ pnpm: '' }), ['pnpm 10']);
});

test('asks for a JDK only where Gradle cannot run without it', () => {
  assert.equal(check(needs, { ...complete, java: ['17.0.1'] })[0].optional, true);
  assert.equal(check(needs, { ...complete, java: ['11.0.2'] })[0].optional, false);
});

test('reports a missing ffmpeg as optional', () => {
  const results = check(needs, { ...complete, ffmpeg: false });
  assert.match(report(results), /○ ffmpeg is missing \(optional\)/);
});

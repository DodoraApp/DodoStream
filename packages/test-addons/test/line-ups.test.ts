import assert from 'node:assert/strict';
import { access } from 'node:fs/promises';
import { join } from 'node:path';
import { describe, it } from 'node:test';

import sdk from 'stremio-addon-sdk';

import { assetJobs, ASSETS } from '../src/assets';
import { LINE_UPS, LineUp, PORTS, Role } from '../src/cast';
import { MetaDetail, MetaPreview } from '../src/protocol';
import { unique, withLineUp } from './helpers';

const offsets: Record<LineUp, number> = { normal: 11000, rough: 12000, many: 13000 };

for (const name of ['normal', 'rough', 'many'] as const) {
  describe(`line-up ${name}`, () => {
    const roles = LINE_UPS[name];
    const line = withLineUp(roles, offsets[name], { slowMs: 50 });

    it('gives every add-on its own port and a manifest the SDK accepts', async () => {
      unique(
        roles.map((role) => String(PORTS[role])),
        'Ports'
      );
      const ids: string[] = [];
      for (const role of roles) {
        const manifest = await line.manifest(role);
        // The constructor runs the linter of the SDK and checks the size limit of 8 KB.
        assert.doesNotThrow(
          () => new sdk.addonBuilder(manifest as ConstructorParameters<typeof sdk.addonBuilder>[0]),
          role
        );
        if (role !== 'twin-b') ids.push(manifest.id);
        unique(
          manifest.catalogs.map((catalog) => `${catalog.type}/${catalog.id}`),
          `Catalogs of ${role}`
        );
        for (const url of [manifest.logo, manifest.background])
          assert.equal((await fetch(url ?? '', { method: 'HEAD' })).status, 200, url);
      }
      unique(ids, 'Manifest IDs');
    });

    it('has no other probe than the manifest', async () => {
      for (const role of roles.filter((one) => one !== 'down' && one !== 'flaky'))
        for (const path of ['/health', '/ready', '/status'])
          assert.equal((await fetch(line.at(role, path))).status, 404, `${role}${path}`);
    });

    it('numbers the requests of each add-on', () => {
      for (const role of roles) {
        const own = line.log().filter((entry) => entry.role === role);
        assert.deepEqual(
          own.map((entry) => entry.count),
          own.map((_, i) => i + 1)
        );
        assert.ok(own.length > 0);
      }
    });
  });
}

describe('everything that is listed', () => {
  // The add-ons whose answers have to be right; broken, flaky and down have tests of their own.
  const sound: Role[] = ['main', 'overlap', 'live', 'anime', 'slow', 'collections'];
  const line = withLineUp(sound, 14000, { slowMs: 0 });
  const pictures = new Set<string>();
  const local = (url: string | undefined, where: string): void => {
    if (!url) return;
    assert.match(url, /^http:\/\/127\.0\.0\.1:\d+\/(assets|media|subs|odd|guarded)\//, where);
    if (url.includes('/assets/')) pictures.add(new URL(url).pathname.slice('/assets/'.length));
  };
  const localEntry = (entry: MetaPreview | MetaDetail): void => {
    for (const url of [entry.poster, entry.background, entry.logo]) local(url, entry.id);
    // Two are broken on purpose, see the README; `main.test.ts` holds them.
    if (!/missing\.webp$|oversized\.gif$/.test(entry.animatedPoster ?? ''))
      local(entry.animatedPoster, entry.id);
    for (const item of entry.collection?.items ?? []) localEntry(item);
  };

  const listOf = async (role: Role): Promise<MetaPreview[]> => {
    const all: MetaPreview[] = [];
    for (const { type, id, extra = [] } of (await line.manifest(role)).catalogs) {
      const required = extra.find((one) => one.isRequired);
      const fixed =
        required?.name === 'genre'
          ? `genre=${required.options?.[0]}`
          : required?.name === 'similar'
            ? 'similar=dodo%3Aneon-monsoon'
            : required
              ? 'search=a'
              : '';
      const page = (skip: number) =>
        line.catalog(
          role,
          [type, id, [fixed, skip ? `skip=${skip}` : ''].filter(Boolean).join('&')]
            .filter(Boolean)
            .join('/')
        );
      const list = await page(0);
      if (extra.some((one) => one.name === 'skip'))
        for (let next = await page(list.length); next.length; next = await page(list.length))
          list.push(...next);
      assert.ok(list.length > 0, `${role}/${id} is empty`);
      unique(
        list.map((entry) => entry.id),
        `Titles in ${role}/${id}`
      );
      all.push(...list);
    }
    return all;
  };

  for (const role of sound) {
    it(`${role}: every title opens, with existing pictures and unique episodes`, async () => {
      const listed = await listOf(role);
      // The same title may show another picture in another row.
      for (const entry of listed) local(entry.poster, entry.id);
      const titles = new Map(listed.map((entry) => [entry.id, entry]));
      for (const entry of titles.values()) {
        assert.ok(entry.id && entry.type && entry.name, JSON.stringify(entry).slice(0, 200));
        const meta: MetaDetail = await line.meta(role, entry.type, encodeURIComponent(entry.id));
        assert.equal(meta.id, entry.id);
        assert.equal(meta.type, entry.type);
        for (const one of [entry, meta]) localEntry(one);
        for (const trailer of meta.trailerStreams ?? [])
          if (!trailer.ytId) local(trailer.url, entry.id);
        const videos = meta.videos ?? [];
        assert.equal(
          new Set(videos.map((video) => video.id)).size,
          videos.length,
          `Episodes of ${entry.id} occur twice`
        );
        for (const video of videos) {
          assert.ok(video.title && !Number.isNaN(Date.parse(video.released)), video.id);
          local(video.thumbnail, video.id);
        }
      }
    });
  }

  it('refers only to pictures that exist, and leaves none unused', async () => {
    const known = new Set(assetJobs().map((job) => job.file));
    for (const file of pictures)
      assert.ok(known.has(file), `${file} is not drawn by the artwork script`);
    for (const file of known) {
      await assert.doesNotReject(access(join(ASSETS, file)), file);
      // Logos and backgrounds of the add-ons belong to the manifests, channel tiles partly to the Home rows.
      if (!file.startsWith('addon/')) assert.ok(pictures.has(file), `${file} is never shown`);
    }
  });
});

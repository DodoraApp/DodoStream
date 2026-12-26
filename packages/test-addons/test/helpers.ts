import assert from 'node:assert/strict';
import { after, before } from 'node:test';

import { Role } from '../src/cast';
import { LineUpServer, startLineUp, StartOptions } from '../src/http';
import {
  CatalogResponse,
  Manifest,
  MetaDetail,
  MetaPreview,
  MetaResponse,
  Stream,
  StreamResponse,
} from '../src/protocol';

/** Every test file has its own ports, so the files can run side by side and beside a started line-up. */
export const withLineUp = (roles: Role[], portOffset: number, options: StartOptions = {}) => {
  let server: LineUpServer;
  before(async () => {
    server = await startLineUp(roles, { ...options, portOffset });
  });
  after(() => server.close());

  const at = (role: Role, path: string): string => `${server.address(role)}${path}`;
  const json = async <T>(role: Role, path: string): Promise<T> => {
    const response = await fetch(at(role, path));
    assert.equal(response.status, 200, `${role} ${path}`);
    assert.match(response.headers.get('content-type') ?? '', /^application\/json/);
    return (await response.json()) as T;
  };
  return {
    at,
    json,
    log: () => server.log,
    manifest: (role: Role, settings = '') => json<Manifest>(role, `${settings}/manifest.json`),
    catalog: async (role: Role, path: string): Promise<MetaPreview[]> =>
      (await json<CatalogResponse>(role, `/catalog/${path}.json`)).metas,
    meta: async (role: Role, type: string, id: string): Promise<MetaDetail> =>
      (await json<MetaResponse>(role, `/meta/${type}/${id}.json`)).meta,
    streams: async (role: Role, type: string, id: string): Promise<Stream[]> =>
      (await json<StreamResponse>(role, `/stream/${type}/${id}.json`)).streams,
  };
};

export const unique = (values: string[], what: string): void =>
  assert.deepEqual(
    values.filter((value, i) => values.indexOf(value) !== i),
    [],
    `${what} occur twice`
  );

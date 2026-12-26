import { addonArt } from '../art/channels';
import { Manifest } from '../protocol';

type Identity = Pick<
  Manifest,
  'id' | 'name' | 'description' | 'version' | 'logo' | 'background' | 'idPrefixes'
>;

export const addonIdentity = (
  look: keyof typeof addonArt,
  name: string,
  description: string
): Identity => ({
  id: `dev.dodostream.test.${look}`,
  version: '1.0.0',
  name,
  description,
  logo: `{self}/assets/addon/${look}.png`,
  background: `{self}/assets/addon/${look}-wide.jpg`,
});

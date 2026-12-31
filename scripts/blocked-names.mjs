#!/usr/bin/env node
/**
 * Keeps the names of services, add-ons and sites that stand for piracy out of files, commits and pull requests.
 * The list holds only hashes, so that this file does not name them either. To add a name:
 *
 *   printf 'thename' | shasum -a 256
 *
 * in lower case, without spaces and punctuation. As a command it reads a text from stdin and exits 1 when it holds one.
 */
import { createHash } from 'node:crypto';
import { text } from 'node:stream/consumers';
import { pathToFileURL } from 'node:url';

export const BLOCKED = new Set([
  '02c4d249a6a134c4f9e3cf0befee257307a0364f36253f29df9638559d00dbb4',
  '0805febed88ee3f114f11b596db509d807297b6b97325446638ae97df6701b3d',
  '0ed80614304d49d468706678f6384a1f9e3674af35fb4ae8d2222082c1dc8091',
  '127ba9077a9784f9c1bb2b78ca17126163ce4a8a5f9f9e6e1e5f5e3074c46913',
  '12bca801aa7c890f225e9fb9434e900312bdc12476d7e030c1ff9eda6ff24f54',
  '19e15df04c07a773a9a396fcf994f87ad8ff586267499ad1d48e9f27a6950a56',
  '1a64dc87773f1a4a0b1539dc09915b37e14ae954102f606c0d50a80916746040',
  '1cc2510c2b75d7bf7f91340f27d22e2240e411c239796fb0cc74cc119da4d41c',
  '2156e911290c8e4d4fc7739ad60fc4d3bc8a4d02466f54e48210230e07d8e5cf',
  '25f0b0f6fd8b832340f28872ace03293471dd296d81d8aca6578e040cf628c93',
  '2a4dff4f5891b49f1a7d526bb4b56d1efb12d4527346e8d304473431953def41',
  '3626232b1fe64d1030c8a4f8ff324005b6822326fc0b09a08c20c3c6352bba41',
  '39a0be6d6589d78d28dde15fe6d6de95fa18a1d7cd323cfe6a72e700333c35c5',
  '3cce3ac362674cf915d8dd3dc8def9fcde8b02b09d3af028f545fbe58c2942ec',
  '3d07a4f91e7bb145e7ab64f7be4bcdb40c7932e07cd6601a576e31292df3de81',
  '42b6f8e1b5af9c30401df26b1c1777a1cfd1dd986712c7a8344da8b5224de22b',
  '45e711f01d164ef0218c1d4bad38819ba16000aa7f5aca95fe62ef4996bd7e1a',
  '45fd02f87d93af5ec3a1bcbfa0d1c1a3718b9d3f49c7669a69d322c6562e2dc3',
  '5099941fc6e5440244a41b3f6e466d8933f73ea1647f042bf051b380a43acdcc',
  '5c2ab8243d9ec30102f07c501c1a7142ce64d053922853718f981de1f8588edc',
  '5eb24a659b8bfd91d73f4b1a97c87d54711db9e6cefda766a2fbecda10a46c1b',
  '5edb0843e2dab078d17806732b123c7bd304d87c7141d9d856b6fd5a05c242db',
  '68d849a81d3e02a3984403c45dcd1cbea6e44bcd816248deea8bcbc4ea12a807',
  '6babfe62a4cd0baad445fb5a8142974713170fa17a9866cf8e92ad39fd1e5bf7',
  '6e06eee56c3114c726b37818219ecfeb40cb792854d8226cea6cd7dadc455c14',
  '7da0324ce46c55f7dcfee581bb13cd5bc66cc4d514dcd1cd03bb9008b8b2f517',
  '7f3332ef0817c6b82557711eb7b84261ce06e711b5bc6e4af1d21defb354dc58',
  '807a010d5a28cee94377528f44d75df81e32566f3dc26d7b201414f551d43ec5',
  '832c6dcc80dafdbe6c8fe80e61c05eed33bbc67ba00069deb46fff9b54d392d1',
  '8769787ad10945a2b7d28e3c36cf2f2428df2951cf7d20bb374f9f90f81c3d06',
  '94c0cc6dc8f49e58598fe7a2d177e4a21c4942f6207dfa506b8f2eb344da2420',
  'a0abbc80d88e6b58f38ef9b387b6878e3fa998f37ba5de3dd8e91e023cb552bc',
  'a906a5700a7d8b9016045a47382f5072d7cfd47d0089bce2ee97f4b97c7f50fa',
  'bd0de08e1c5b69ca401ad34141477ed4e696d5a5b65a91040261c2b667e81564',
  'bd8e8ca88e9bc0221f0f55f3a2d6915d06ea982d67023dfb163a5b7de058c8c0',
  'cca58bb2b4de76508ea992fab6b3a754ec3ab532711c20d76e9c833550b67225',
  'd2235c0714eef19682f3cad544cd10a3c578e5b71d90e94f068cf42bcc01b1f9',
  'd377d500e1e178f39b6ca8c57b3e702bef1c167d98f86ecddb0d418e78b0efb4',
  'd82ab53b59a9549611243c909654df27cffd766f80e36c0dd6b92b710b3edd32',
  'dd68b7f1c775f8fef8b09382f5dafcaa3b571f726455c483dda41a471a20c728',
  'dde4f2aa5e32417e1db5be1b0309017c6c7175dda56bfb842e797468e27156cf',
  'e023c5d43e4d0ada0c20b29adc6e9d998f168a0e635e300ba30094b5212e8c7a',
  'e788d1d5b7ecdb3dfba7440f3dc691d4162882dd1cad2320a8343ebec37b25a0',
  'f1aab97078cd5470026932b4045a37ada5ded054b13ff4d63333e063468d9b2d',
  'f5e69b706bfb30c72c870d30fac07459f8db036f5e36cfbb82c739d40f8b6fc2',
  'fb5a9df39bac227cc2140c9d2afbbfd042df6a26b567482dc4190c0b157ff467',
  'fbb39ecb135507af2bb1deccbc24c643362f2cef8315745591034e203f27a486',
  'fce275929c2ce4554e8c3d0326b6b718667a6b4ddffbdafbe7bc56d0a16d88b3',
  'fd57ecdfefa49ed695e003019af33aa00f22f95845a8df45f51cabf2e8ae3ed3',
  'fd87fc0d77b52acc1c4fd1cdb05416d99dedd25e4e922e616e46dc7f51cd8079',
  'fd890438dda51f8c89c7f02aa08f7e3b2348771172e799fbce34e6cfe05b19d8',
]);

/** "SomeName", "some-name" and "SOMEName" are the words some and name. */
const WORD = /[A-Z]+(?![a-z])|[A-Z]?[a-z]+|\d+/g;
const LONGEST_NAME_IN_WORDS = 4;
/** Checksums of a lock file are random letters, which spell a short name now and then. */
const CHECKSUM = /\bsha\d+-[A-Za-z\d+/]+=*/g;

export const hashOf = (name) => createHash('sha256').update(name).digest('hex');

const known = new Map();
const isBlocked = (name, blocked) => {
  if (!known.has(name)) known.set(name, hashOf(name));
  return blocked.has(known.get(name));
};

const holdsName = (chunk, blocked) => {
  if (isBlocked(chunk.replace(/[^A-Za-z\d]/g, '').toLowerCase(), blocked)) return true;
  const words = (chunk.match(WORD) ?? []).map((word) => word.toLowerCase());
  return words.some((_, start) =>
    words
      .slice(start, start + LONGEST_NAME_IN_WORDS)
      .some((_word, length) => isBlocked(words.slice(start, start + length + 1).join(''), blocked))
  );
};

/** The numbers of the lines that hold a blocked name, whatever its case and however it is joined. */
export const linesWithBlockedNames = (content, blocked = BLOCKED) => {
  const seen = new Map();
  return content.split('\n').flatMap((line, index) => {
    const found = (
      line.replace(CHECKSUM, '').match(/[A-Za-z\d]+(?:[-_.][A-Za-z\d]+)*/g) ?? []
    ).some((chunk) => {
      if (!seen.has(chunk)) seen.set(chunk, holdsName(chunk, blocked));
      return seen.get(chunk);
    });
    return found ? [index + 1] : [];
  });
};

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const lines = linesWithBlockedNames(await text(process.stdin));
  // The name itself stays out of the log, which is public too.
  for (const line of lines)
    console.error(
      `line ${line}: names a service, add-on or site that stands for piracy (AGENTS.md).`
    );
  process.exitCode = lines.length > 0 ? 1 : 0;
}

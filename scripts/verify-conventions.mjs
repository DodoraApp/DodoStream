#!/usr/bin/env node
/**
 * Checks the repository rules (AGENTS.md) that ktlint and Android Lint
 * cannot express. Prints `path:line [rule] message` for each violation and exits 1 when there is any.
 *
 *   node scripts/verify-conventions.mjs
 */
import { execFileSync } from 'node:child_process';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { dirname, join, relative, resolve, sep } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

import { linesWithBlockedNames } from './blocked-names.mjs';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const SKIPPED_DIRECTORIES = new Set(['build', 'composeResources', 'node_modules', 'packages']);
const SCANNED_FILE = /\.(kt|kts|toml|xml)$/;

const inDesignSystem = (path) => path.startsWith('core/designsystem/src/');
const isDesignSystemBuild = (path) => path === 'core/designsystem/build.gradle.kts';
const inDesignSystemTheme = (path) =>
  /^core\/designsystem\/src\/commonMain\/kotlin\/.*\/theme\//.test(path);
const inTests = (path) => /\/src\/[A-Za-z]*Test\//.test(path);
const inKmpAndroidMain = (path) => /^(core\/[^/]+|shared)\/src\/androidMain\//.test(path);
const isKotlin = (path) => path.endsWith('.kt');

/** Line rules: `pattern` is tested against each line of files that `applies` to. */
export const RULES = [
  {
    id: 'no-material',
    message: 'Material 2 is not used; the design system is built on Material 3 Expressive.',
    applies: (path) => /\.(kt|kts)$/.test(path),
    pattern: /\b(?:androidx|org\.jetbrains)\.compose\.material[.:]/,
  },
  {
    id: 'material3-import',
    message: 'Material 3 belongs in :core:designsystem; feature code builds on Dodo components.',
    applies: (path) => path.endsWith('.kt') && !inDesignSystem(path),
    pattern: /\b(?:androidx|org\.jetbrains)\.compose\.material3[.:]/,
  },
  {
    id: 'material-alias',
    message:
      'The Material 2 dependency is never used; the design system is built on Material 3 Expressive.',
    applies: (path) => path.endsWith('.gradle.kts'),
    pattern: /\blibs\.(?:compose\.)?material\b/,
  },
  {
    id: 'material3-alias',
    message: 'Material 3 may only be declared by :core:designsystem.',
    applies: (path) => path.endsWith('.gradle.kts') && !isDesignSystemBuild(path),
    pattern: /\blibs\.(?:compose\.)?material3\b/,
  },
  {
    id: 'color-literal',
    message:
      'Colors come from DodoTheme.colors; literal colors belong in core/designsystem theme files.',
    applies: (path) => isKotlin(path) && !inDesignSystemTheme(path),
    pattern: /\bColor\(\s*(?:0x|red\s*=)/,
  },
  {
    id: 'dimension-literal',
    message:
      'Dimensions come from DodoDimens or a design-system component; no dp/sp literals in feature or app code.',
    applies: (path) => isKotlin(path) && !inDesignSystem(path) && !inTests(path),
    pattern: /(?<![\w.])(?!0(?:\.0+)?\.(?:dp|sp)\b)\d+(?:\.\d+)?f?\.(?:dp|sp)\b/,
  },
  {
    id: 'text-literal',
    message:
      'UI copy comes from Compose string resources (composeResources values, values-de, values-pt); never hardcode copy.',
    applies: (path) => isKotlin(path) && !inTests(path),
    pattern: /\b(?:Basic)?Text\(\s*(?:text\s*=\s*)?"/,
  },
  {
    id: 'key-handling',
    message:
      'Feature code never handles keys; focus and D-pad behaviour belongs to core/designsystem.',
    applies: (path) => isKotlin(path) && !inDesignSystem(path) && !inTests(path),
    pattern: /\.on(?:Preview)?KeyEvent\b|\bonInterceptKeyBeforeSoftKeyboard\b/,
  },
  {
    id: 'android-only-api',
    message:
      'Media3, libVLC, WorkManager, Context and UiModeManager belong in :androidApp, not in a KMP module.',
    applies: inKmpAndroidMain,
    pattern:
      /^import\s+(?:androidx\.media3\.|org\.videolan\.|androidx\.work\.|android\.content\.Context\b|android\.app\.UiModeManager\b)/,
  },
  // Magnet addresses are recognised only to be refused or redacted from a log.
  {
    id: 'magnet-handling',
    message:
      'Peer-to-peer is refused in PeerToPeer.kt and redacted in BugLog.kt; no other code may mention magnet links.',
    applies: (path) =>
      isKotlin(path) &&
      !inTests(path) &&
      path !==
        'core/model/src/commonMain/kotlin/app/dodora/dodostream/core/model/streams/PeerToPeer.kt' &&
      path !== 'core/data/src/commonMain/kotlin/app/dodora/dodostream/core/data/log/BugLog.kt',
    pattern: /\bmagnet:/i,
  },
  {
    id: 'magnet-scheme',
    message: 'The app never registers a magnet handler; magnet links are refused, not opened.',
    applies: (path) => path.endsWith('.xml'),
    pattern: /android:scheme\s*=\s*"magnet"/i,
  },
  {
    id: 'torrent-dependency',
    message: 'The app contains no BitTorrent engine; torrent libraries never enter the build.',
    applies: (path) => path.endsWith('.toml') || path.endsWith('.gradle.kts'),
    pattern: /\b(?:bittorrent|libtorrent|torrent4j|jlibtorrent|webtorrent|anitorrent)\b/i,
  },
  {
    id: 'version-literal',
    message: 'Versions live only in gradle/libs.versions.toml.',
    applies: (path) => path.endsWith('.gradle.kts') && path !== 'settings.gradle.kts',
    pattern: /"[\w.-]+:[\w.-]+:\d[^"]*"|\bversion\s*\(?\s*"\d/,
  },
  {
    id: 'lint-baseline',
    message: 'Fix lint findings instead of baselining them.',
    applies: (path) => path.endsWith('.gradle.kts'),
    pattern: /\bbaseline\s*=/,
  },
];

const SUPPRESSION = /@(?:file:)?Suppress(?:Lint)?\(|\btools:ignore=/;
const COMMENT_LINE = /^\s*(?:\/\/|\/\*|\*|<!--)/;

/** Violations in one file; `path` is relative to the repository with `/` separators. */
export const checkFile = (path, content) => {
  if (path.endsWith('lint-baseline.xml')) {
    return [
      {
        path,
        line: 1,
        rule: 'lint-baseline',
        message: 'Fix lint findings instead of baselining them.',
      },
    ];
  }
  const lines = content.split('\n');
  const violations = [];
  lines.forEach((text, index) => {
    for (const rule of RULES) {
      if (rule.applies(path) && rule.pattern.test(text)) {
        violations.push({ path, line: index + 1, rule: rule.id, message: rule.message });
      }
    }
    if (SUPPRESSION.test(text)) {
      const previous =
        lines
          .slice(0, index)
          .reverse()
          .find((line) => line.trim() !== '') ?? '';
      if (!COMMENT_LINE.test(previous) && !/\/\/|<!--/.test(text)) {
        violations.push({
          path,
          line: index + 1,
          rule: 'suppression-reason',
          message: 'A suppression needs a comment on the line above that states the reason.',
        });
      }
    }
  });
  return violations;
};

const sourceFiles = (dir) =>
  readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    if (entry.isDirectory())
      return entry.name.startsWith('.') || SKIPPED_DIRECTORIES.has(entry.name)
        ? []
        : sourceFiles(join(dir, entry.name));
    return SCANNED_FILE.test(entry.name) ? [join(dir, entry.name)] : [];
  });

/** `.tool-versions` sets up the CI, the version catalog the build: both name the same Java. */
export const checkJavaVersion = (toolVersions, catalog) => {
  const tool = /^java\s+(?:\S*-)?(\d+)/m.exec(toolVersions)?.[1];
  const jdk = /^jdk\s*=\s*"(\d+)"/m.exec(catalog)?.[1];
  if (tool && tool === jdk) return [];
  return [
    {
      path: '.tool-versions',
      line: 1,
      rule: 'java-version',
      message: `Java ${tool ?? '(none)'} here, but jdk is ${jdk ?? '(none)'} in gradle/libs.versions.toml.`,
    },
  ];
};

/** Every language of the app has its link in README.md; `folders` are those next to the English `values`. */
export const checkLanguageTable = (readme, folders) =>
  folders
    .filter((folder) => folder.startsWith('values-'))
    .filter((folder) => !readme.includes(`/composeResources/${folder}/strings.xml`))
    .map((folder) => ({
      path: 'README.md',
      line: 1,
      rule: 'language-table',
      message: `The table of languages lacks a link to ${folder}/strings.xml.`,
    }));

const NEWS = 'shared/src/commonMain/kotlin/app/dodora/dodostream/shared/feature/about/News.kt';

/**
 * A minor or major version has its entry in What's New. The release pull request raises the version, so it stays red
 * until somebody has written one.
 */
export const checkNews = (versionProperties, news) => {
  const [, major, minor] = /^version=(\d+)\.(\d+)\./m.exec(versionProperties) ?? [];
  if (major && new RegExp(`\\bAppVersion\\(${major}, ${minor}, 0\\)`).test(news)) return [];
  return [
    {
      path: NEWS,
      line: 1,
      rule: 'news-entry',
      message: `AllNews has no entry for ${major ? `${major}.${minor}` : 'the version'}, see docs/releases.md.`,
    },
  ];
};

/** Names that stand for piracy, in the path or the text of a file. The message leaves the name out: logs are public. */
export const checkNames = (path, content, blocked) =>
  [
    ...linesWithBlockedNames(path, blocked),
    // A binary file has no lines to read.
    ...(content.includes('\0') ? [] : linesWithBlockedNames(content, blocked)),
  ].map((line) => ({
    path,
    line,
    rule: 'blocked-name',
    message: 'Names a service, add-on or site that stands for piracy; use an invented name.',
  }));

/** Every file that is or could be committed. */
const publicFiles = (root) =>
  execFileSync('git', ['ls-files', '-z', '--cached', '--others', '--exclude-standard'], {
    cwd: root,
    encoding: 'utf8',
  })
    .split('\0')
    .filter((path) => path && existsSync(join(root, path)));

/** Violations across the repository, sorted by path and line. */
export const checkRepository = (root = ROOT) => {
  const read = (path) => readFileSync(join(root, path), 'utf8');
  return [
    ...checkJavaVersion(read('.tool-versions'), read('gradle/libs.versions.toml')),
    ...checkLanguageTable(
      read('README.md'),
      readdirSync(join(root, 'core/designsystem/src/commonMain/composeResources'))
    ),
    ...checkNews(read('version.properties'), read(NEWS)),
    ...sourceFiles(root).flatMap((file) =>
      checkFile(relative(root, file).split(sep).join('/'), readFileSync(file, 'utf8'))
    ),
    ...publicFiles(root).flatMap((path) => checkNames(path, read(path))),
  ];
};

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const violations = checkRepository();
  for (const { path, line, rule, message } of violations) {
    console.error(`${path}:${line} [${rule}] ${message}`);
  }
  process.exitCode = violations.length > 0 ? 1 : 0;
}

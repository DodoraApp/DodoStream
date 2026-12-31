import assert from 'node:assert/strict';
import { test } from 'node:test';

import { hashOf, linesWithBlockedNames } from '../blocked-names.mjs';
import {
  checkFile,
  checkJavaVersion,
  checkLanguageTable,
  checkNames,
  checkNews,
} from '../verify-conventions.mjs';

const FEATURE = 'shared/src/commonMain/kotlin/app/dodora/dodostream/feature/home/Home.kt';
const THEME =
  'core/designsystem/src/commonMain/kotlin/app/dodora/dodostream/core/designsystem/theme/DodoColors.kt';
const COMPONENT =
  'core/designsystem/src/commonMain/kotlin/app/dodora/dodostream/core/designsystem/component/Hero.kt';
const TEST = 'shared/src/commonTest/kotlin/app/dodora/dodostream/feature/home/HomeTest.kt';
const DESIGN_SYSTEM_BUILD = 'core/designsystem/build.gradle.kts';
const PEER_TO_PEER =
  'core/model/src/commonMain/kotlin/app/dodora/dodostream/core/model/streams/PeerToPeer.kt';
const BUG_LOG = 'core/data/src/commonMain/kotlin/app/dodora/dodostream/core/data/log/BugLog.kt';

const rules = (path, content) => checkFile(path, content).map(({ rule }) => rule);

test('confines Material 3 to the design system and rejects Material 2', () => {
  assert.deepEqual(rules(FEATURE, 'import androidx.compose.material3.Text'), ['material3-import']);
  assert.deepEqual(rules(THEME, 'import androidx.compose.material3.darkColorScheme'), []);
  assert.deepEqual(rules(TEST, 'import androidx.compose.material3.MaterialTheme'), [
    'material3-import',
  ]);
  assert.deepEqual(rules(FEATURE, 'import androidx.compose.material.Text'), ['no-material']);
  assert.deepEqual(rules(THEME, 'import androidx.compose.material.Text'), ['no-material']);
  assert.deepEqual(
    rules(
      'gradle/libs.versions.toml',
      'm = { module = "org.jetbrains.compose.material3:material3" }'
    ),
    []
  );
  assert.deepEqual(rules('shared/build.gradle.kts', 'implementation(libs.compose.material3)'), [
    'material3-alias',
  ]);
  assert.deepEqual(rules(DESIGN_SYSTEM_BUILD, 'implementation(libs.compose.material3)'), []);
  assert.deepEqual(rules('shared/build.gradle.kts', 'implementation(libs.compose.material)'), [
    'material-alias',
  ]);
  assert.deepEqual(rules(FEATURE, 'import androidx.compose.foundation.text.BasicText'), []);
});

test('allows color literals only in design-system theme files', () => {
  assert.deepEqual(rules(FEATURE, 'val accent = Color(0xFF10B943)'), ['color-literal']);
  assert.deepEqual(rules(COMPONENT, 'val accent = Color(red = 1f, green = 0f, blue = 0f)'), [
    'color-literal',
  ]);
  assert.deepEqual(rules(THEME, 'val greenPrimary = Color(0xFF10B943)'), []);
});

test('allows dp and sp literals in the design system and tests, and zero anywhere', () => {
  assert.deepEqual(rules(FEATURE, 'Modifier.height(500.dp)'), ['dimension-literal']);
  assert.deepEqual(rules(FEATURE, 'fontSize = 12.5.sp'), ['dimension-literal']);
  assert.deepEqual(rules(FEATURE, 'Modifier.padding(0.dp)'), []);
  assert.deepEqual(rules(FEATURE, 'Modifier.padding(DodoDimens.spacing.m)'), []);
  assert.deepEqual(rules(COMPONENT, 'private val HeroHeight = 500.dp'), []);
  assert.deepEqual(rules(TEST, 'Modifier.size(100.dp)'), []);
});

test('rejects literal UI text outside tests', () => {
  assert.deepEqual(rules(FEATURE, 'BasicText("Welcome")'), ['text-literal']);
  assert.deepEqual(rules(FEATURE, 'Text(text = "Welcome")'), ['text-literal']);
  assert.deepEqual(rules(FEATURE, 'BasicText(stringResource(Res.string.setup_welcome_title))'), []);
  assert.deepEqual(rules(TEST, 'BasicText("fixture")'), []);
});

test('allows key handling only in the design system', () => {
  assert.deepEqual(rules(FEATURE, 'Modifier.onPreviewKeyEvent { true }'), ['key-handling']);
  assert.deepEqual(rules(COMPONENT, 'Modifier.onKeyEvent { false }'), []);
});

test('rejects Android-only APIs in KMP androidMain source sets', () => {
  assert.deepEqual(
    rules(
      'core/data/src/androidMain/kotlin/Player.kt',
      'import androidx.media3.exoplayer.ExoPlayer'
    ),
    ['android-only-api']
  );
  assert.deepEqual(
    rules('shared/src/androidMain/kotlin/Env.kt', 'import android.content.Context'),
    ['android-only-api']
  );
  assert.deepEqual(
    rules('androidApp/src/main/kotlin/Player.kt', 'import androidx.media3.exoplayer.ExoPlayer'),
    []
  );
});

test('allows magnet addresses only in tests, the refusal helper and the log redaction', () => {
  assert.deepEqual(rules(FEATURE, 'val url = "magnet:?xt=urn:btih:example"'), ['magnet-handling']);
  assert.deepEqual(rules(FEATURE, 'val scheme = "magnet"'), []);
  assert.deepEqual(rules(TEST, 'val url = "magnet:?xt=urn:btih:example"'), []);
  assert.deepEqual(rules(PEER_TO_PEER, 'val url = "magnet:?xt=urn:btih:example"'), []);
  assert.deepEqual(rules(BUG_LOG, 'val pattern = Regex("magnet:?\\\\S+")'), []);
});

test('rejects magnet handlers in XML', () => {
  assert.deepEqual(
    rules('androidApp/src/main/AndroidManifest.xml', '<data android:scheme="magnet" />'),
    ['magnet-scheme']
  );
  assert.deepEqual(
    rules('androidApp/src/main/AndroidManifest.xml', '<data android:scheme="https" />'),
    []
  );
});

test('rejects torrent dependencies', () => {
  assert.deepEqual(
    rules('gradle/libs.versions.toml', 'bittorrent = { module = "org.example:bittorrent:1.0.0" }'),
    ['torrent-dependency']
  );
  assert.deepEqual(
    rules('gradle/libs.versions.toml', 'client = { module = "org.example:torrents:1.0.0" }'),
    []
  );
});

test('rejects versions outside the catalog and lint baselines', () => {
  assert.deepEqual(
    rules('shared/build.gradle.kts', 'implementation("io.ktor:ktor-client-core:3.0.0")'),
    ['version-literal']
  );
  assert.deepEqual(rules('build.gradle.kts', 'id("com.diffplug.spotless") version "8.12.0"'), [
    'version-literal',
  ]);
  assert.deepEqual(
    rules(
      'settings.gradle.kts',
      'id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"'
    ),
    []
  );
  assert.deepEqual(
    rules('androidApp/build.gradle.kts', 'lint { baseline = file("lint-baseline.xml") }'),
    ['lint-baseline']
  );
  assert.deepEqual(rules('androidApp/lint-baseline.xml', '<issues/>'), ['lint-baseline']);
});

test('keeps design-system components free of literal copy and undocumented suppressions', () => {
  assert.deepEqual(rules(COMPONENT, 'Text("Playback settings")'), ['text-literal']);
  assert.deepEqual(rules(COMPONENT, 'val x = 1\n@Suppress("DEPRECATION")'), ['suppression-reason']);
});

test('requires a reason comment above every suppression', () => {
  assert.deepEqual(rules(FEATURE, '@Suppress("UNUSED")\nval x = 1'), ['suppression-reason']);
  assert.deepEqual(
    rules(FEATURE, '// Kept for the legacy import.\n@Suppress("UNUSED")\nval x = 1'),
    []
  );
  assert.deepEqual(
    rules(
      'androidApp/src/main/AndroidManifest.xml',
      '<activity tools:ignore="LockedOrientationActivity" />'
    ),
    ['suppression-reason']
  );
  assert.deepEqual(
    rules(
      'androidApp/src/main/AndroidManifest.xml',
      '<!-- E2E builds lock the orientation. -->\n<activity tools:ignore="X" />'
    ),
    []
  );
});

test('keeps the Java of .tool-versions and of the version catalog the same', () => {
  const catalog = '[versions]\njdk = "21"\n';
  assert.deepEqual(checkJavaVersion('java temurin-21.0.13+9.0.LTS\nnodejs 22.24.0\n', catalog), []);
  assert.equal(checkJavaVersion('java temurin-25.0.1+8.0.LTS\n', catalog)[0].rule, 'java-version');
  assert.equal(checkJavaVersion('nodejs 22.24.0\n', catalog)[0].rule, 'java-version');
});

test('wants every language of the app in the table of the README', () => {
  const readme = '[Edit](https://example.test/composeResources/values-de/strings.xml)';
  assert.deepEqual(checkLanguageTable(readme, ['values', 'values-de', 'font']), []);
  assert.equal(checkLanguageTable(readme, ['values-de', 'values-fr'])[0].rule, 'language-table');
});

test('wants an entry in What is New for every minor version, not for a patch', () => {
  const news = 'VersionNews(AppVersion(1, 3, 0), listOf(Novelty.Home))';
  assert.deepEqual(checkNews('# comment\nversion=1.3.0\n', news), []);
  assert.deepEqual(checkNews('version=1.3.2\n', news), []);
  assert.equal(checkNews('version=1.4.0\n', news)[0].rule, 'news-entry');
  assert.equal(checkNews('version=11.3.0\n', news)[0].rule, 'news-entry');
  assert.equal(checkNews('', news)[0].rule, 'news-entry');
});

test('finds a blocked name however it is written, and only as whole words', () => {
  const blocked = new Set([hashOf('tidebox')]);
  const lines = (content) => linesWithBlockedNames(content, blocked);
  for (const name of [
    'tidebox',
    'TideBox',
    'TIDEBOX',
    'tide-box',
    'tide_box',
    'aTideBoxClient',
    'my-tidebox.test',
  ])
    assert.deepEqual(lines(`first\n"${name}", last`), [2], name);
  assert.deepEqual(lines('integrity: sha512-ab+tidebox/9A=='), []);
  assert.deepEqual(lines('tide box\nriptideboxes\nRiptideBox'), []);
});

test('looks for blocked names in paths and texts, not in pictures', () => {
  const blocked = new Set([hashOf('tidebox')]);
  const found = (path, content) => checkNames(path, content, blocked).map(({ line }) => line);
  assert.deepEqual(found('docs/tidebox.md', 'text'), [1]);
  assert.deepEqual(found('docs/a.md', 'text\nTideBox'), [2]);
  assert.deepEqual(found('media/a.png', '\0 tidebox'), []);
});

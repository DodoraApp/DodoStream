# M0: bootstrap (infrastructure, no product behaviour)

**Status:** complete. The [implementation log](../implementation-log.md) records what landed and the refinements applied (desktop app removed, Lucide icons, test-only JVM target); where the log differs from this plan, the log wins.

1. **Gradle skeleton.**
   - `native/settings.gradle.kts` with the product modules and `includeBuild("build-logic")`.
   - The version catalog and convention plugins.
   - Flavors, ABI splits, versioning and signing per **Decisions**.
   - Spotless, the Gradle wrapper, and `native/.gitignore` (`.gradle/`, `**/build/`, `local.properties`, `.kotlin/`).
   - Root task `dodoVerify`, depending on `spotlessCheck`, every module's `desktopTest`, `:androidApp:testDevDebugUnitTest`, `:androidApp:lintDevDebug`, `:androidApp:assembleDevDebug` and `:desktopApp:compileKotlin`. Add `verifySqlDelightMigration` in M4.

   Verify: `./gradlew -p native dodoVerify`.

2. **Repo gates and CI.**
   - Append to `scripts/agent-verify.mjs` `checks`:

     | Key              | Command                                            |
     | ---------------- | -------------------------------------------------- |
     | `native-strings` | `node scripts/native/generate-strings.mjs --check` |
     | `native-icons`   | `node scripts/native/import-icons.mjs --check`     |
     | `native`         | `./gradlew -p native dodoVerify --console=plain`   |

   - In `.github/workflows/main.yaml` job `test`, add SHA-pinned `actions/setup-java` (temurin 21), `android-actions/setup-android` and `gradle/actions/setup-gradle` before `pnpm verify:ci`.
   - Add `native/**/build` and `native/.gradle` to `.prettierignore`.
   - Add the Dependabot entry.

   Verify: `pnpm --silent verify:agent --only native`, then `pnpm verify:workflows`.

3. **Asset pipelines.**
   - `scripts/native/generate-strings.mjs`: for each language in `src/i18n/{en,de,pt}/<ns>.json` it writes `composeResources/values{,-de,-pt}/strings_<ns>.xml`.
     - Key: `<ns>_<path joined by _>`. The script fails if a key isn't a valid identifier or two keys collide.
     - `_one`/`_other` pairs become `<plurals>`.
     - `{{var}}` becomes `%N$s`, with N from the order of first appearance in English, reused by name in every language. `{{count}}` in plurals becomes `%N$d`.
     - XML-escape `&`, `<` and `>`; escape `'` and `"` per the Compose resources format.
     - `--check` fails on drift; `--report-unused` is used in M9.
   - `scripts/native/test/generate-strings.test.mjs` covers placeholders, plurals, escaping and collisions; add it to `test:e2e:tools`.
   - The icon importer, fonts and OFL text.

   Verify: both `--check` commands, then `pnpm test:e2e:tools`.

4. **Theme core and an empty app on both targets.**
   - `DodoTheme`: tokens, presets, scaling, motion tokens, `DodoFocusIndication`, focus helpers.
   - `PlatformEnvironment` plus Koin platform modules.
   - `:desktopApp` and `:androidApp` render a `DodoTheme` background with one Outfit text, using foundation only.

   Verify: the desktop window renders; the dev debug APK launches on a TV emulator through agent-device (screenshot).

**Steering review M0:** module layout, the library list, the desktop demo, the CI run. Decide whether to approve the stack.

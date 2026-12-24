# Volume measurement on the Chromecast HD

**Status:** prepared, not run on a device. It needs the maintainer's device and go-ahead.

**Question:** with 20,000 viewings and 1,000 titles in one profile, do Continue Watching and the first page of History answer within 50 ms ([data architecture](redesign/data-architecture.md#what-is-computed))?

The debug build has a hidden `VolumeActivity`. It copies the library of the volume test into its cache directory, runs the queries of the screens through the real stores, shows the times and deletes the copy. The library of the user is in another directory and is not opened. It needs Android 9.

## Steps

1. Write the library (about 11 MB, always the same rows) and build. The file is ignored by Git.

   ```bash
   DODO_VOLUME_FILE="$PWD/native/androidApp/src/debug/assets/volume/user.db" native/gradlew -p native :core:data:desktopTest --tests '*VolumeTest*' --rerun
   ```

   ```bash
   native/gradlew -p native :androidApp:assembleDebug
   ```

2. Through the agent-device MCP tools: `install` `native/androidApp/build/outputs/apk/debug/androidApp-universal-debug.apk`, then `open` with app `app.dodora.dodostream.next` and activity `app.dodora.dodostream.VolumeActivity`.
3. Wait until the text appears, then take a `snapshot` or `screenshot`. The same text is in the log under the tag `Volume`.
4. Repeat twice with `relaunch`. Write model, Android and SQLite version and all three results into the implementation log.
5. Delete `native/androidApp/src/debug/assets/volume/`, so that later debug builds stay small.

## Reading the result

- Each line shows rows, first run, median and slowest of 15 further runs. The median of "Continue Watching" and "History, first page" is compared with 50 ms; the first run shows what a cold start costs.
- A debug build runs Kotlin code more slowly than a release. A result within the target is therefore safe; one slightly above it says little about a release.
- Clearly above the target: first limit Continue Watching to the titles with the newest activity, and only then store a result ([data format](redesign/data-format.md#2-queries)).

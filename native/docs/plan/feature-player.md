# Feature: Player

**Status:** active. Built: slices 2, 4, 6, 7 and 8, and slice 5 with FFmpeg as the other way to decode. Slices 1 and 3 wait for measured values from the maintainer's device; after trying the build of 2026-12-23 the maintainer calls its performance excellent, so buffer, renderers and decoders stay as they are. Slice 9 (libVLC) is left out by maintainer decision and is an optional idea on the [roadmap](../roadmap.md#later); the [facts](#libvlc-the-facts-for-the-decision) stay here. **Order:** see the [milestone index](../migration-plan.md#milestone-index). **Depends on:** Data foundation, Stream selection, Media details.

Follow the [per-feature milestone procedure](../migration-plan.md#per-feature-milestone-procedure).

## Audit inputs

- RN: `src/components/video/{VideoPlayerSession,PlayerControls,TVSeekBar,PlayerStatisticsOverlay,SubtitlePickerModal,ChapterLabel,SkipChapterButton,CustomSubtitles,VLCPlayer,RNVideoPlayer}.tsx`, `UpNextPopup`, hooks `usePlayerSeek`, `useControlsVisibility`, `usePlayerMenuController`, `usePlaybackDiagnostics`, `useSubtitleCues`, `useSubtitleStyle` and their tests, flows `player.yaml`, `tv-navigation.yaml`. See [RN inventory](../rn-feature-inventory.md#player).
- Resume, throttled progress persistence, last stream target, audio/subtitle auto-selection, fit mode, skip targets (chapters + IntroDB), error classification, Media3 config parity target `DodoraApp/react-native-video#77549e6`, ExoPlayer→VLC fallback.

## Maintainer direction

- Keep the general player UI, but chapter markers are currently horrible: redesign them (chapter segments on the seek bar, clear chapter labels/skip affordances, focus/hover previews).
- Use overflow "…" menus for secondary player actions where they fit.

## Implementation plan

**Goal:** The controls answer at once even with large files, the next episode follows without leaving the player, and live TV looks like live TV.

Binding spec: blueprint [player](../redesign/blueprint.md#player), [playing large files](../redesign/blueprint.md#playing-large-files), [live tv](../redesign/blueprint.md#live-tv), [automatic rules](../redesign/blueprint.md#automatic-rules); data rules in [data-architecture.md](../redesign/data-architecture.md).

**Scope**

- Session above the screen: attempts, engine, recorder, reports
- Media3 with request headers; FFmpeg as the second way to decode
- Kinds of playback: on demand, live, unknown length
- Controls prepared in advance and independent of the video load
- Buffer by bytes, memory released during playback, statistics
- Controls, chapters, seeking, audio and subtitles, choices per series
- Skip intro, credits, next episode

**Not in this feature**

- libVLC, picture in picture, casting, sleep timer, preview images

**Slices**, each one commit with its own proof

1. Measuring first: statistics view, key press to visible controls, and the fixed set of files
2. Session, headers, errors by kind
3. Buffer and memory
4. Kinds of playback and live controls
5. Attempts and engine change in the player
6. Controls, key map, chapters
7. Audio and subtitles
8. Skip, credits, next episode
9. libVLC: moved to the [roadmap](../roadmap.md#later)

### What the RN player fork does

The RN app plays through a fork, `DodoraApp/react-native-video#77549e6`. Each of its additions, read in the source on 2026-12-23, and what becomes of it here:

State on 2026-12-23. "Built" means code and tests; what only a real device can prove is named in the last column.

| In the fork                                                                                                   | In Next                                                                                                                                                                                                                | Needs a device                       |
| ------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------ |
| **Dolby Vision profile 7** plays as HDR10 with the HEVC decoder if the device has no decoder for the profile. | Built, always on. The format is rewritten while the file is read, unless a decoder reports the profile. The fork compares the _level_ of the decoder with the number of the _profile_, so its fallback can be missing. | A profile 7 file                     |
| **Chapters**, read by FFmpeg with a second connection.                                                        | Built. Media3 reads those of Matroska and MP4 while it opens the file.                                                                                                                                                 |                                      |
| **Kinds of chapters** by title, position and length.                                                          | Built as a rule in `core/model`: skip intro, recap and preview; credits decide when the next episode is offered.                                                                                                       |                                      |
| **FFmpeg audio** (`nextlib`): DTS, TrueHD and others.                                                         | Built. Device decoders first.                                                                                                                                                                                          |                                      |
| **FFmpeg video**, off by default.                                                                             | Built as the step after a decoder error, up to 1920×1200.                                                                                                                                                              | Speed on a weak TV                   |
| **Match frame rate** through the display mode.                                                                | Built: the exact rate or a multiple, never "the closest". Matroska's rate comes from the file, without a second connection. Playback waits for the screen, which returns to its mode at the end.                       | A TV with several modes              |
| **Tunneling.**                                                                                                | Built as a setting, off by default.                                                                                                                                                                                    | A TV that supports it                |
| **Audio passthrough.**                                                                                        | Media3 follows what the output reports. No switch.                                                                                                                                                                     | A receiver                           |
| **Memory limit** of the buffer.                                                                               | Built: a quarter of the app heap, between 32 and 144 MB; 5 s of buffer after a stall.                                                                                                                                  | waipu box, Chromecast with Google TV |
| **Picture subtitles** decoded only for the chosen track.                                                      | Built: they are unpacked when shown.                                                                                                                                                                                   | Effect on memory                     |
| **Statistics.**                                                                                               | Built, with buffer, stalls, slow frames of the interface and memory.                                                                                                                                                   | Values of real decoders              |
| Asynchronous decoder queue forced on.                                                                         | Not taken over: Media3 decides, until a measurement asks for more.                                                                                                                                                     |                                      |

**Proof:** Measured values for the [file set](../redesign/blueprint.md#playing-large-files) on real devices, before and after. Live streams with and without a window: no position in the database. The maintainer's slow devices are the waipu box and the Chromecast with Google TV.

### libVLC: the facts for the decision

Checked on 2026-12-23 with a trial build (R8, `e2e`), which was not committed.

| Question      | Answer                                                                                                                                                           |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Version       | `org.videolan.android:libvlc-all` 3.7.8 of 2026-11-23 is the newest stable one. 4.0.0 exists only as a preview (`eap29`), which the RN app uses.                 |
| Licence       | LGPL 2.1 according to its package. It fits this repository, which is under GPL 3.                                                                                |
| 16 KB pages   | The arm64 libraries are aligned for them.                                                                                                                        |
| Size, arm64   | 11.7 MB → 67.1 MB                                                                                                                                                |
| Size, armv7   | 11.0 MB → 51.6 MB                                                                                                                                                |
| Compressed    | The libraries alone are about 24 MB (arm64) and 20 MB (armv7) to download, if the APK stores them compressed. Installing then takes longer and needs more space. |
| What it adds  | A second reader for damaged or rare files, and software decoding above 1920×1200. After a decoder error FFmpeg inside Media3 already takes over up to that size. |
| What it lacks | Its own subtitles, sound choice, statistics and live window have to be mapped to `PlayerEngine`, and behave differently from Media3.                             |

The rules are ready: `StreamAttempts` changes the engine only after a decoder error, never after a network error. An engine choice under "…" makes sense only with a second engine, so it is not there yet.

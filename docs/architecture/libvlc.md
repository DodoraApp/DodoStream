# libVLC as a second player engine

Not built in. What a trial build (R8) showed on 2026-12-23, for the idea of a [second engine](../roadmap.md#later):

| Question      | Answer                                                                                                                                                                    |
| ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Version       | `org.videolan.android:libvlc-all` 3.7.8 is the newest stable one.                                                                                                         |
| Licence       | LGPL 2.1 according to its package. It fits this repository, which is under GPL 3.                                                                                         |
| 16 KB pages   | The arm64 libraries are aligned for them.                                                                                                                                 |
| Size          | arm64 11.7 MB → 67.1 MB, armv7 11.0 MB → 51.6 MB. Compressed about 24 MB and 20 MB to download; installing then takes longer and needs more space.                        |
| What it adds  | Rare codecs, and software decoding above 1920×1200. Up to that size FFmpeg inside Media3 already takes over after a decoder error, and it reads files that Media3 cannot. |
| What it lacks | Its own subtitles, sound choice, statistics and live window have to be mapped to `PlayerEngine`, and behave differently from Media3.                                      |

`StreamAttempts` is ready for a second engine: it changes the way of decoding only after a decoder error, never after a network error. An engine choice under "…" makes sense only then.

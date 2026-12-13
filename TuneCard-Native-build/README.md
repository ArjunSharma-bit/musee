# TuneCard Native — Android build candidate

A real Android project (not a WebView wrapper) for turning locally available music into animated, synchronized H.264/AAC MP4 music cards. Android 8.0+ (API 26) is the intended minimum. This is an **uncompiled source preview**, not a verified installable APK. The environment used to create it had no Android SDK, Gradle or Android device and could not download them. The native media pipeline and layout have not run on an Android device yet.

## Fastest way to obtain a debug APK without Android Studio

1. Extract the project ZIP. Create a new GitHub repository, preferably private.
2. Add the entire extracted `TuneCard-Native` directory's contents to the repository root, including the hidden `.github/workflows/build.yml` directory. `settings.gradle` and `app/` must be at the root. If your phone's file manager hides `.github`, enable hidden files or create the workflow file through GitHub's web editor.
3. On GitHub, open **Actions → Build Android APK → Run workflow** (enable workflows if prompted). The optional emulator test is enabled by default for manual runs. A push to `main` or `master` automatically builds the APK without the emulator test.
4. Open the completed workflow run. If the APK job passes, download the `TuneCard-Native-APK` artifact, unzip it and locate `TuneCard-Native.apk`. The artifact includes a SHA-256 checksum. The build script checks the APK signature and ZIP alignment before publishing. The separately reported emulator test, when enabled, checks application launch and a real 720p H.264/stereo AAC export. Neither job has run in the creation environment.
5. Transfer the APK to your Android phone if necessary. Install only the APK you built from this project. Android may ask you to allow installation from the app used to open it.

The workflow has not run in this environment. If the Android build fails, consult the compiler log; the project is a starting point, not a release-tested app. A debug build is signed with a development key, not a production release key. Each new GitHub runner may generate a different development key; updates signed by different keys require uninstalling the previous build first, which clears its data. For stable distribution, use a privately managed release keystore.

## Build locally

Open the extracted project in Android Studio (Koala Feature Drop or later supporting AGP 8.7.3). Install Android SDK platform 35 and build tools 35.0.0, use JDK 17 and Gradle 8.9. If Studio requests a Gradle installation, select Gradle 8.9 or generate a wrapper with an existing Gradle installation:

```sh
gradle wrapper --gradle-version 8.9
./gradlew :app:assembleDebug
```

Alternatively, from a machine with Gradle 8.9 already installed:

```sh
bash tools/build-apk.sh
```

The build script places the signature-verified debug APK at `dist/TuneCard-Native.apk`. The underlying Gradle output should be `app/build/outputs/apk/debug/app-debug.apk`. A Gradle wrapper JAR is not included; it could not be downloaded in the creation environment. The GitHub workflow installs Gradle directly.

## Use the app (intended workflow)

- Import an audio file from the Android document picker, share an audio file into TuneCard, or give the app permission to browse your device's music library.
- Artist, title, duration and embedded artwork are read automatically. Replace the cover or edit tags if needed. No online album-art download is required; a generated abstract cover is the fallback.
- Look up synchronized lyrics through LRCLIB, read common ID3v2 MP3 embedded lyrics, import LRC/SRT/VTT, or paste text and tap to mark its timing. The editor can show lyrics before including them in a shared video. Enabling lyric export asks you to confirm permission. No audio is uploaded by the lookup.
- Choose a wide or portrait card, artwork-matched/amber/lavender palette, trim range, and quality preset. Preview playback and seek to lyric lines.
- Create MP4. Keep the app open during export. Save to a location of your choosing, or use the Android share sheet to select WhatsApp.

## Export pipeline and presets

| Preset | Output | Video target | AAC stereo target |
| --- | --- | --- | --- |
| Full HD | 1920x1080 at 30 fps | 6 Mbps | 320 kbps |
| Sharing | 1280x720 at 30 fps | 3 Mbps | 256 kbps |
| Maximum | 1920x1080 at 60 fps | 10 Mbps | 320 kbps |

Portrait reverses the width and height. Mono audio stays mono (up to 160 kbps). Requested bitrates are targets, not guaranteed actual bitrates. Simple graphics can encode sharply at much lower actual bitrates, depending on the encoder. WhatsApp can reduce both audio and video quality after sharing. Sending as a document preserves more quality but sacrifices the inline presentation.

`Exporter.java` uses Android MediaExtractor and MediaCodec to decode selected audio into temporary 16-bit PCM, then AAC-LC. It drives a native Canvas renderer (`Card.java`) using exact per-frame timestamps and real RMS amplitude segments from the PCM. `EglRenderer.java` uploads frames through OpenGL ES to a MediaCodec H.264 input surface. The hardware encoder is preferred when supported on API 29+; other devices use the platform's chosen encoder. MediaMuxer combines the encoded tracks with no re-encoding. There is no WebM or lossy intermediate video. Export may be slower than real time depending on the phone; the Canvas rasterization and texture transfer are not fully GPU-native. 60 fps requires a compatible encoder. Unsupported modes report a failure rather than silently lowering quality. The preview's wave animation is illustrative; actual exported bars use decoded audio amplitude. Background service rendering is not implemented.

The native version uses Java and Android SDK views rather than the originally discussed Kotlin/Compose stack. This minimizes dependencies and keeps the initial build reproducible. Online mainstream metadata/catalog search and online audio downloading from v4/v5 are not ported in this first native version. Local music files are the audio source. Only use music, artwork, and lyrics you have permission to share. The app cannot unlock streaming-service downloads, override WhatsApp's compression, or make an MP4's buttons interactive.

## Verification performed

- Java 17 source parsing: all six Android source files parse (syntax only, not Android SDK type checking).
- JVM tests for LRC timestamps, offsets, SRT/VTT start/end times, active cue selection, LRC round trip and embedded ID3 USLT.
- Android manifest, icon and styles XML parsed successfully.
- Desktop reference MP4 generated separately at 1920x1080, 30 fps with CRF 15 H.264 and a 320 kbps AAC target, and fully decoded by ffmpeg without errors. It contains synthesized original music and sample lines. This reference is **not** output from the native Android app. Its actual bitrate is lower than the target native preset because it uses quality-based encoding on simple visuals.

Run the tests with `bash tests/run.sh` on a machine with JDK 17 or later. `tools/reference_demo.py` recreates the desktop reference using Python, Pillow, NumPy, ffmpeg, and local DejaVu fonts (no bundled font files).

## Build candidate changes

- Build script validates SDK availability, runs source tests, compiles app and instrumentation APKs, verifies the signature and alignment, and creates the final named artifact and checksum.
- Optional emulator smoke test uses a generated two-second stereo WAV and checks the resulting MP4 tracks, dimensions, timestamps, duration, and sample counts. This test has only been syntax-checked locally.
- Loading a new song clears the old export action; lyric export now requires synchronized lyrics before the permission prompt.
- No Android SDK, Gradle, or emulator is available in the current environment; network attempts to obtain the build dependencies failed. No APK has been compiled.

## First device test checklist

1. Build/install a debug APK; import a short non-DRM MP3, M4A or WAV. Confirm tags/artwork and playback.
2. Import a short LRC/SRT, verify lyric seeks, adjust offset and choose a 5–10 second clip. Confirm lyric export is explicitly enabled when permitted.
3. Export at 720p then 1080p. Check H.264 + AAC, resolution, frame count, duration, sound, first/last frames, and subtitle timing. Try portrait and 60 fps only after 30 fps is verified.
4. Share with WhatsApp via the Android share sheet and compare the locally saved MP4 with the received copy. If WhatsApp offers HD, select it.
5. Test cancellation, insufficient storage, screen rotation, encoder errors and reopening the app. Device-specific codec and permission issues may require changes.

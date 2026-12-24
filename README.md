# MOBLIVE+

Android live speech translation prototype for Android 8+.

## Included in this build
- Foreground microphone service
- Continuous speech recognition using the Android speech recognition service
- Online translation to Uzbek through MyMemory's public translation endpoint
- Floating subtitle overlay (requires Android "Display over other apps" permission)
- Uzbek text-to-speech (requires an Uzbek TTS voice installed on the device)
- Source language selection: English, Russian, Turkish, Chinese, Japanese, Korean
- GitHub Actions debug APK build

## Build
JDK 17 + Gradle 8.9:
```bash
gradle assembleDebug --no-daemon
```

## Android limitations and caveats
- Speech recognition availability, language coverage, and network behavior depend on the device's installed recognition provider.
- MyMemory is a public third-party endpoint with usage limits and no uptime guarantee. Do not send confidential speech.
- Uzbek TTS depends on an installed Android TTS voice; if unavailable, speech output may be silent.
- This version listens through the microphone. It does NOT capture arbitrary internal audio from YouTube, games, or other apps.
- Android AudioPlaybackCapture requires MediaProjection consent and the source app must allow playback capture. DRM-protected and restricted audio cannot be captured.
- Full offline speech recognition/translation is not implemented in this version.

## Privacy
Audio is processed by the device's configured speech recognition provider. Recognized text is sent to MyMemory for translation. Use only where you have permission to record and translate speech.

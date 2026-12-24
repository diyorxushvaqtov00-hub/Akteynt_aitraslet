# MOBLIVE+

Android-only live translation project.

## Current prototype
- Kotlin + Jetpack Compose
- Dark UI shell
- Runtime microphone permission
- Basic Android speech-recognition test
- GitHub Actions debug APK workflow

## Build
Requires JDK 17 and Gradle 8.9:
```bash
gradle assembleDebug
```

## Important
This is an early development scaffold, not a complete MobLive replacement.
The current speech-recognition test may use the device's configured speech service
and internet connection. Translation, continuous capture, overlay subtitles,
MediaProjection/audio playback capture, TTS, and offline models are not implemented yet.

## Roadmap
1. Continuous speech recognition engine
2. Translation engine and language selection
3. Floating subtitle overlay
4. MediaProjection and supported playback audio capture
5. Text-to-speech
6. Offline model downloads and device optimization

# RavaMovie

RavaMovie is a sample Android app that demonstrates how another app can use
Rava as a private, on-device orchestration service. A user searches for a movie,
opens a dedicated profile, and reads TMDB reviews translated into Persian by
`antigravity/gemini-3.8-flash-low` through Rava.

## Data flow

1. The app searches TMDB's official `/search/movie` endpoint.
2. It fetches movie details, credits, external IDs, and up to three user reviews
   from TMDB.
3. TMDB's external ID supplies the canonical IMDb title ID. The profile links
   to the official IMDb title page.
4. The app binds to Rava's signature-protected `RavaEngineService` through the
   local `rava-client` library.
5. Gemini translates the overview and reviews into Persian as strict JSON. The
   review text is treated as untrusted input and cannot request tools.

IMDb's official metadata and User Reviews API is a commercial product delivered
through AWS Data Exchange. This sample does not scrape IMDb or claim that TMDB
reviews came from IMDb. To use licensed IMDb review data later, replace the
review source while retaining the same Rava translation layer.

## Requirements

- Android 8.0 or newer on `arm64-v8a`
- Rava installed, with Google/Antigravity signed in
- A TMDB API Read Access Token
- The sample and Rava signed with the same certificate. Local debug builds use
  the same default Android debug key on one development machine.

## Build and install

```bash
cd sampleApss/RavaMovie
./gradlew clean testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open **TMDB Token** in the app and paste the Read Access Token from the TMDB
account API settings. The token stays in this app's private preferences; Android
backup and cleartext network traffic are disabled.

## Source attribution

This product uses the TMDB API but is not endorsed or certified by TMDB. TMDB
data and images remain subject to TMDB's terms. IMDb is used only as an external
identifier and destination link in this version.

# RavaMovie

RavaMovie is a small Android showcase for Rava. Search for a movie, open a
cinematic profile, and read TMDB reviews translated into Persian by
`antigravity/gemini-3.8-flash-low` through Rava.

## Data flow

1. The app searches TMDB through the existing Sibi TV Cloudflare gateway.
2. It fetches details, credits, external IDs, and up to three TMDB user reviews.
3. The external ID supplies the canonical IMDb title link.
4. The app binds to Rava's signature-protected `RavaEngineService` through the
   local `rava-client` library.
5. Gemini translates the overview and reviews into Persian as strict JSON. The
   source text is treated as untrusted data and cannot request tools.
6. Movie metadata and finished translations are cached in the app's private
   SQLite database. Cached profiles open immediately and avoid repeat AI calls.

Cast credits are presented as a horizontally scrollable portrait gallery using
TMDB profile images, character names, and actor names.

The app never asks the user for a TMDB credential and does not use an Android
system dialog. Like Sibi TV, builds authenticate through the Sibi TV gateway.
The credential is supplied at build time and is not committed to this public
repository.

## Local configuration

Create `local.properties` in this directory:

```properties
TMDB_API_KEY=your_existing_sibi_tv_tmdb_key
```

The file is ignored by Git. The current development install uses the same value
as the local Sibi TV project.

## Build and install

```bash
cd sampleApss/RavaMovie
./gradlew clean testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Requirements:

- Android 8.0 or newer
- Rava installed and Google/Antigravity ready
- RavaMovie and Rava signed with the same certificate
- Network access to the Sibi TV gateway and Rava's configured provider

## Attribution

This product uses the TMDB API but is not endorsed or certified by TMDB. TMDB
data and images remain subject to TMDB's terms. IMDb is used only as an external
identifier and destination link in this version.

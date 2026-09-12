# RavaMovie

RavaMovie is a small Android showcase for Rava. Search for a movie, open a
cinematic profile, and read sourced professional criticism translated into Persian by
`antigravity/gemini-3.8-flash-low` through Rava.

## Data flow

1. The app searches TMDB through the existing Sibi TV Cloudflare gateway.
2. It fetches details, credits, and external IDs from TMDB.
3. The external ID supplies the canonical IMDb title link.
4. The app finds a documented critical-response section through Wikipedia's public
   API and gives that untrusted reference material to Gemini.
5. Gemini extracts up to three professional critic viewpoints with critic, outlet,
   a complete multi-paragraph critical account, and a source link. These are faithful
   paraphrases rather than copied publisher articles. Audience comments and aggregator
   scores are excluded.
6. The app binds to Rava's signature-protected `RavaEngineService` through the
   local `rava-client` library.
7. The profile starts in English. Gemini translates it only after the user first
   selects Persian, and returns strict JSON.
8. Movie metadata, sourced criticism, and finished translations are cached in the app's private
   SQLite database. Cached profiles open immediately and avoid repeat AI calls.

Saved films appear on the home screen as a poster library. Opening a saved film
works from the private on-device database, including its criticism and Persian
translation when available.

The profile keeps each criticism card concise. Its `Read full review` button opens
a dedicated page inside RavaMovie; no browser is launched. RavaMovie securely
fetches the public HTTPS article, Gemini creates a comprehensive English reading
edition, and the result is cached locally. Selecting Persian on that page translates
the reading edition once, switches the text to RTL, and stores the translation.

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

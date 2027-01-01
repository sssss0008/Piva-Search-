# Piva Search

Android search and browser app (Kotlin, Jetpack Compose) with a Rust core and an optional Node backend.

## Build

1. Install the Android SDK and NDK, Rust, and `cargo install cargo-ndk`.
2. `./rust/build-android.sh` builds the Rust library into `app/src/main/jniLibs`.
3. Create `debug.keystore` (see `.github/workflows/android.yml`), then `sh gradlew assembleDebug`.

Without step 2 the app keeps its previous result order and uses the Kotlin summarizer.

## Ranking (`rust/piva_core/src/rank.rs`)

Score = 0.45 relevance (BM25 on title and snippet) + 0.30 domain authority (scaled down for
off-topic pages) + 0.20 original position + 0.05 HTTPS, with at most two results per domain at the top.
Authority comes from the bundled top-sites list, with a floor for government and academic domains.
The app's tier ordering still runs afterwards.

## Summary

The top five HTTPS results are read in parallel (3.5 s limit per page). TextRank with a query bias
picks up to five sentences and cites the page for each. It copies sentences; it does not write new ones.

## Backend

`docker compose up`. Set `TYPESENSE_API_KEY`, `SEARXNG_SECRET` and `PIVA_ADMIN_API_KEY` to your own values.
`server.secret_key` in `searxng/settings.yml` also needs changing.

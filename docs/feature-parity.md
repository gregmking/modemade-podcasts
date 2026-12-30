# Feature parity and verification

Reference: [Earnest v1.4.4](https://github.com/gregmking/Earnest/releases/tag/v1.4.4) ([source](https://github.com/gregmking/Earnest/tree/912af6a6726570c2b9c0cd25814bc62f30ea5088)). All listed behavior has been brought across in the pinned source baseline, except skin-specific presentation changes and verification work. Checkboxes below are verification gates, not implementation status; only mark them when the behavior is verified in the new app. No release is implied.

## First verification gates

- [ ] RSS fixture parsing, show subscription, episode persistence and browsing; preserve cache on refresh failure.
- [ ] Select episodes and actually play, pause, seek and resume through one service/session; consistent playback state across both flavors.
- [ ] Now Playing and subscriptions/episode screens use the shared Modemade design system, with visually distinct Material and Nothing-inspired renderers.
- [ ] Tests around stable identities, data preservation, lifecycle, and input limits; no account, unnecessary permission or external search service required.

## Retained feature groups to verify

- [ ] Discover (Apple's charts, suggestions from follows, categories and their topics, new and rising shows), Podcast Index search (optional credentials), direct public and authenticated private HTTPS feed URLs, New list, season/archive filter, OPML import/export and JSON backups.
- [ ] Saved episodes, offline downloads, Wi-Fi auto-download and inactive-show pause, optional per-show new-episode notifications.
- [ ] Audio/video podcasts and HLS, fullscreen and picture-in-picture, background audio.
- [ ] Publisher transcripts, private on-device transcription, transcript search and quote sharing; Podcasting 2.0/Podlove/ID3/notes/inferred chapters and chapter art; optional on-device ad-break detection.
- [ ] Playback speed, trim silence, enhance dialogue, configurable skips, sleep timer, end-of-chapter stop and extend controls, reorderable Up Next and instant resume.
- [ ] Listening stats, saved time, streaks, history and yearly recap.
- [ ] Media3/Android Auto, Cast, launcher widget, media notification, Bluetooth/lockscreen controls, adaptive UI and themed launcher icon.
- [ ] Accessibility, pseudo-locales, font scaling, adaptive layouts and device visual verification; future import from Earnest only through explicit user-approved migration.

## Verified source regression suite (JVM/Robolectric)

- [x] [Earnest #48](https://github.com/gregmking/Earnest/pull/48): bounded decoded transcript/chapter payloads, preserving charset/BOM handling, old cache, fallback, cancellation and exact limit behavior; gzip/chunked/fixed-size tests.
- [x] [Earnest #49](https://github.com/gregmking/Earnest/pull/49): validate resumed Content-Range/total, byte counts and safe restart; prevent truncated offline audio and preserve validator/cancellation behavior.
- [x] [Earnest #51](https://github.com/gregmking/Earnest/pull/51): bound decoded RSS and parser budgets, verify unread trailing bytes, preserve validators/cache on failure and propagate original cancellation even across XML parser wrapping.
- [x] [Earnest #52](https://github.com/gregmking/Earnest/pull/52): independent positive foreground notification IDs and per-work Stop actions; preserve simultaneous transcription progress and safe work rescheduling.
- [ ] Preserve private-feed exact HTTPS origin/realm behavior (no auth leaking on redirects), cache boundaries, no credential backups, storage migrations, queue and position persistence, and audio-file lifecycle shared by download/transcription/playback. Preserve imported regression tests whenever corresponding features change.

Update each checkbox only when working behavior and relevant regression checks are verified in Modemade Podcasts.

## Automated evidence

The reviewed full-source candidate at [eefde3e](https://github.com/gregmking/modemade-podcasts/commit/eefde3ef5a25d63c0da1b1ee5c6fdd4a44d3dc6c) passed the [primary regression workflow](https://github.com/gregmking/modemade-podcasts/actions/runs/52240790371) and independently inspected [managed emulator reports](https://github.com/gregmking/modemade-podcasts/actions/runs/52240790330). These cover both debug skins. The source JVM/Robolectric suite includes feed parsing/refresh/cache preservation, publisher metadata limits, resumed download completeness, notification isolation, database migrations, queue restoration and identity, settings/backup/OPML, UI semantics and actual rendered pages. Host PNGs cover actual Show and Now Playing with generated test-only artwork and chapter/seek fixtures; they are not screenshots of live hardware playback.

The API 34 managed Pixel 6 ran all nine existing instrumented ExpressiveUiTest cases per skin (zero failures/errors/skips, checked from actual testcase XML): transcript search/quote and reading position, secure username/password IME, download failure retry/cancel, prolonged video controls, large-text/RTL reachability, theme switching, split layout and timer announcements. The emulator suite is not a physical playback/notification/Cast/Auto/transcription certification. The current workflow rejects missing, empty or failing per-skin instrumentation XML even if Gradle reports success.

## Known verification limits

- The app has separate storage and application identity. New JSON exports use the Modemade Podcasts format; selecting a compatible Earnest backup explicitly is supported. No silent import occurs.
- Podcast Index search and new and rising shows require independently provisioned build credentials; no credentials ship in generic CI builds. Charts, direct feeds and OPML remain available.
- Android Auto, Cast, native on-device transcription, optional AICore and model downloads, background service/PiP, notifications and signed style switching need suitable hardware and user data before device parity can be claimed.
- JVM/Robolectric, host renders and the managed emulator checks do not substitute for physical hardware execution. The unchecked gates above intentionally remain open when a feature requires real device, network, media, credentials or hardware verification.

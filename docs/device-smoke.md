# Device verification checklist

This checklist is for an actual Android phone. CI JVM tests, host renders and managed emulator UI checks do not execute this physical hardware checklist.

## Build and install

Use JDK 21, Android SDK 37.2, and the pinned submodule (`git submodule update --init --recursive`). Install separate debug variants:

```sh
./gradlew :app:installMaterialDebug :app:installNothingDebug :app:installOneuiDebug
```

The Material, Nothing-inspired and One UI-inspired debug apps coexist with each other and Earnest, and have separate storage. Do not install unsigned release APKs over any signed app. Do not publish artifacts from these verification builds.

## Shared behavior to exercise in every flavor

1. First run: direct public RSS feed, subscription, refresh, follow/unfollow, show/episode detail, search and filter; Podcast Index search and New and rising only with separately supplied credentials. Confirm offline/error states retain cached episodes.
   - Search opens on Discover without the keyboard, and tapping the field brings it up. Back goes from results to Discover to the tab, and from a show or category to where it opened.
   - Leaf through Top shows, follow from each list, open a category and a topic, See all, and play the best match without following it. Turn the network off: each section offers Try again, and the others stay.
   - One copy of each show: import an OPML file, then find the same shows in Top shows, a category and search. Each says Following once its cover is there, or opens and follows the copy already in the library. With copies from an earlier version, check that they join after a background check (within four hours, with the app closed) and keep played episodes, places, saved episodes, downloads and Up next.
   - Pixel: the field grows from the tab into the page and follows the back gesture. Nothing and One UI: the field stays at the bottom, over the keyboard.
2. Play real authorized podcast audio; verify transport, progress/seek, speed, skips, trim silence, sleep timer, queue add/move/remove/Clear and Undo, resume after app restart, background and lockscreen controls, headset and notification actions.
3. Download an episode, continue after interrupted network, play offline, remove the download and verify storage lifecycle. Check notifications and concurrent download/transcription work.
4. Test publisher transcript/chapters, downloaded on-device speech model integrity and transcription, optional AICore availability, and long transcript/large-text control layouts.
5. Try video/HLS and PiP, Cast when compatible hardware is available, Android Auto, and widget playback. Verify return from background/landscape, audio focus interruption and media route changes.
   - Widgets: resize through every size, light and dark. The skip buttons show the seconds from Settings, and chapters show in Nothing's strip. Up next follows changes to the queue, and still plays the episode you tap after the app was closed.
6. Check export/import of a synthetic backup and OPML with no credentials. Restore is explicit, not a migration from installed Earnest.
7. Compare the skins: light/dark, font scale 2, RTL pseudo-locale, narrow phone and landscape/tablet, keyboard, TalkBack and 48dp controls. Check all actual screen routes and error/empty states, not merely fixture screenshots.

Record device/OS, app build commit, flavor, test result and any defect. Device verification status is pending until run.

## Host visual evidence

CI executes the actual ShowScreen and NowPlayingScreen with in-memory Room fixtures in every flavor and light/dark modes, with a generated test-only geometric file cover loaded through the actual image pipeline and a seeded chapter/seek position in the unprepared player. Search captures exercise the actual Discover, recent, results, nothing found, category and all categories pages, also at font scale 2, RTL and tablet width, with offline test fixtures (no network or credentials). The Show, Now Playing and search light/dark PNGs are diagnostic host renders (not device screenshots) in the `podcasts-host-renders` artifact. No synthetic media is packaged or played. Inspect them alongside the approved shared UI showcase.

## Managed emulator checks

The separate Emulator UI tests workflow runs the existing AndroidTest suite on an API 34 managed Pixel 6 emulator for each debug skin, using hardware acceleration when available. It is triggered when introduced or instrumentation sources change and can be dispatched manually thereafter. The first hosted-run attempt (52233750013, Ubuntu 26.04) failed its KVM availability/permissions preflight before either test command; the retry on Ubuntu 24.04 (52235703649, commit 6e1c183) successfully executed nine actual instrumentation tests per skin with zero failures/errors/skips. The final-pin eefde3e candidate (52240790330) also ran all nine tests per skin, independently verified against the actual XML. The workflow rejects a missing or incomplete testcase result even if Gradle succeeds. These remain emulator results and later changes require rerunning. It does not replace hardware playback, notifications, Cast, Auto, native transcription or device-specific accessibility checks.

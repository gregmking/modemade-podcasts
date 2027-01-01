# Architecture and initial decisions

Status: full source baseline imported; builds of every skin, regression and real-device verification are tracked separately.

## App identity and build matrix

One shared Android app with product flavor dimension skin (material, nothing, oneui). Release IDs are all com.gregmking.modemade.podcasts. Debug IDs are com.gregmking.modemade.podcasts.material.debug, com.gregmking.modemade.podcasts.nothing.debug and com.gregmking.modemade.podcasts.oneui.debug, enabling parallel visual inspection and testing with isolated data. Earnest's com.gregmking.earnest is a separate app. Release style switches eventually require the same signing certificate, compatible version code and the same storage schema; release variants cannot coexist. No signing or publication is part of this milestone.

The wrapper, SDK and Kotlin/Compose toolchain are aligned with the Earnest v1.4.4 baseline (JDK 21, JVM 17 bytecode, minSdk 33, compileSdk 37.2, targetSdk 37). Pin the minimum dependencies actually needed.

## Ownership and boundaries

- App owns data: feed subscriptions, episode metadata, caches, downloads, local settings, history, parsing, persistence and network policy.
- App owns playback: Media3 service/session and persisted queue; screen actions go through a common controller. No skin-specific Media3 services.
- App owns presentation state: a skin-independent view model/state/action model for each feature; keep skin selection at composition/navigation boundaries.
- Modemade UI owns primitive design contracts, tokens and implementations, not podcast domain logic. Feature screens use shared semantic contracts. Deviate at selected screen layout boundaries when needed; keep behavior identical.
- No runtime skin chooser in this phase. Build flavors select implementation at compile time without parallel copies of feature code.
- The Nothing OS- and One UI-inspired implementations must use original UI work and appropriately licensed assets; do not ship OEM proprietary resources or imply endorsement.

## Shared library dependency

The app includes the public https://github.com/gregmking/modemade-ui Git repository as a submodule pinned to a reviewed commit, with Gradle includeBuild and explicit dependency substitution. CI and local builds will initialize the same recorded submodule commit with no private credentials. A stable versioned Maven artifact is a future decision, not a current dependency. Do not follow moving branches or publish incomplete dependency artifacts.

## Renderer boundary

Every product flavor still compiles one app implementation of the original repository, ViewModels, workers, playback service and data model. The Material flavor preserves the original expressive design, motion and artwork coloration. The Nothing flavor uses the shared independently implemented Nothing skin for primary navigation/header, text, grouped rows, choice/transport, mini-player, seek controls, dialogs/panels and page composition. Its default palette is monochrome/red and does not follow the wallpaper; the Material flavor always does.

The Nothing and One UI flavors have no Material 3 in them, as in Modemade's other apps: `modemade.foundationOnlySkins` names them, and `checkSkinIsolation` checks what each flavor really resolves. Shared code takes its colors, text styles, corners and spacing from `Modemade.tokens`. The few text styles those don't name are in `SkinText`, and how things move is in `Motion`; each skin has its own of both. Text, icons, surfaces and ordinary controls (buttons, dialogs, chips, loading) come from `core/ui/SkinControls.kt` under Material's own names: import those rather than Material's, which shared code can't reach, so each skin draws its own. Icons keep their `ic_` names, which `app/src/nothing/res/values/icons.xml` points at the Nothing set (One UI has such a file too), including in the widget and notifications.

### Where a skin's parts live

Shared code never asks which skin it is in. What differs is a function or constant with the same name in more than one source folder, and the build picks one:

- `app/src/material`, `app/src/nothing` and `app/src/oneui` hold what only that skin has: its players, rows, Recap, `SelectedSkin`, notices, icons and launch mark.
- `app/src/plain` holds the parts built from Modemade's shared controls alone, such as `SkinControls`, `PlatformSheet` and `SettingRow`. Every skin that isn't Material uses it. Material has its own version of each, with its native components.

A new skin gets a flavor and `src/plain`, and starts with `Platform` functions that may call the shared defaults. It changes only the ones it has a view on.

### Pages

Every page runs from the top edge to the bottom one inside one `AppScaffold`. The shared code decides what a page says and does, and hands it to the skin as a small state holder with no playback state of its own:

| Page | What the skin draws |
| --- | --- |
| Tabs (`TabScaffold`) | `PlatformTabHead`: the name, the count, the sort or filter menu and the tab's one action, and where the lead goes among them |
| New | `PlatformResume`, or a list by day with that episode in its place (`PlatformWays.newByDay`): the episode you left off in. While it is on screen and is the one loaded, the mini player stays away |
| Shows | `PlatformFeaturedShow`, for a skin that leads with one. The wall of covers follows `Modemade.decisions.coverGrid` |
| A show | `PlatformShowHead` and the round buttons over it (`PlatformShowAction`) |
| An episode in a list | `PlatformEpisodeRow`, `PlatformSectionHeading`, and how a swipe moves and what is under it (`PlatformSwipe`) |
| Discover | `PlatformDiscoverPage` and its sections: `PlatformTopShows`, `PlatformSuggestions`, `PlatformCategories`, `PlatformRising` |
| Search | `PlatformBestMatch`, `PlatformShowRow`, `PlatformRecentRow`. The field and the page around them are the design system's `AppSearchField` and `AppSearchPage` |
| A category or a full list | `PlatformListPage` |
| Everything opened from a tab | `PlatformPage`: Back, a name and a few buttons |

Search sits in a bar over the tabs, or beside them in the dock, as `Modemade.decisions.search` says. A skin that keeps it in the dock has Settings in History. A right swipe queues an episode and a left swipe marks it played; holding a row opens everything else.

### Search and Discover

Search opens on Discover, without the keyboard; tapping the field there starts typing. One `AppSearchState` in `AppShell` holds where you are, so Back goes from results to Discover to the tab. A show, category or list opens over search and returns to it.

- `DiscoverRepository` gets popular shows from Apple's charts for the phone's country (`AppleCharts`) and rising ones from Podcast Index. Each section loads, fails and retries on its own. Without a Podcast Index key the charts still work, and what needs the key is left out.
- Suggestions and the order of categories are worked out on the phone from the shows you follow. Nothing about what you follow is sent.
- Private feed addresses never go to a directory, and searching your own episodes sends nothing.
- `FoundShows` follows and opens shows for every list, and `ShowRowParts` holds what a row says, so the skins only lay it out.

### One copy of each show

Imports, Podcast Index and Apple can each have a different address for one show. `ShowIdentity.kt` has the rules for telling that it's the same one, and every way into the library goes through them in `PodcastRepository.openShow`:

1. Any address a show has or had is that show (`ShowEntity.feedUrl` and `formerUrls`).
2. A private feed is only ever itself: one behind a sign-in, one that asks to stay out of directories, or one whose address looks personal.
3. When a directory lists it, the same name with the same `podcast:guid`, Apple number or earlier address is the same show. Neither a name nor an id is enough alone, and ids aren't unique in the database, because feeds copy them from each other.
4. The same name with the same recent episodes, playing the same files, is the same show. This needs the other feed, so it only happens when a show is opened, followed or imported.

- Rows in search and Discover use the first three. `ChartShows` keeps what Podcast Index already answers when asked for a chart show's cover, which links Apple's number to the address and id it has there.
- A show's address changes when its feed names a new one, when every step of a redirect is permanent, or when another known address has newer episodes that play the same files and the show's own is a week behind or can't be read. Unless that has been so for a week, it only moves to an address that has every episode it has. With other files it only moves if you follow the show, its own answers 404 or 410 and hasn't worked for a week. If it fails in some other way for that long, the other address opens as a show next to it: that may be its new host, or the public version of a paid feed.
- Files are compared by their whole address. A host that signs or varies it for each feed makes two copies look different, and they stay apart, which can be undone and joining can't.
- A paid feed doesn't always say so. An address you type or import, and a join, therefore go by rule 4 and not by ids: a version without ads plays other files.
- `LibraryDuplicates` joins copies from before these rules, in one transaction for each pair. It runs after the background check for new episodes, before anything is notified or downloaded, and waits while the app is on screen, an episode is being transcribed or a backup is being restored. An episode that only one copy has keeps them apart, unless you did something with it. The joined show goes on at the address that has every episode of both and was read in the last day; when neither does, they stay apart. Episodes in the player or being downloaded keep their ids; if both copies are in use, it waits. A restored backup brings copies back as they were, to be joined after.

### Icon, launch and widget

`ic_launcher_foreground`, `ic_launcher_monochrome` and `launch_mark` live in each flavor's resources. Android draws the launch mark on the skin's page color, and `handOverLaunch(SelectedSkin)` then lets the skin end it.

`EarnestWidget` fills in every view a widget could have, and Android skips the ones a layout lacks. Each skin has its own layouts, with the same names, in `src/material`, `src/nothing` and `src/oneui`, except that the three-cell row is the strip with its skip hidden. The cover's shape, the colors taken from it, the progress and its ring come from `UiSkin`. While something plays, a widget is on the home screen and the screen is on, the service redraws the time left and the progress every eight seconds.

`UpNextWidget` shows the first three episodes of the queue. It follows the saved queue rather than the service, so it's right after a restart too. Playing one goes through the same session command as Up next in the app.

### The player

`NowPlayingScreen` works out what there is to show and what each control does, and hands it over as `PodcastPlayerParts`. A phone at ordinary sizes gets the skin's own page: `PlatformPodcastPlayer`, `PlatformPodcastBackdrop`, `PlatformSleepPanel`, `PlatformTranscriptLine` and `PlatformSkipSign`, one file set in each of `src/material`, `src/nothing` and `src/oneui`. These only place and size the parts; they hold no playback state and call nothing but the parts' own actions. A wide or short window, or large text, gets `PodcastWidePlayer` or `PodcastScrollingPlayer`, which every skin shares. A new skin can start from those two.

Now Playing rises over the app, unless the skin has a `SidePlayer` in its `PlatformWays` and the window is wide enough for it (only One UI, from 1016 dp). Then the same `NowPlayingScreen` stands in a card beside the app, without a close button or a mini player, and the tabs are over the page. A full-screen or floating video makes the card as large as the window. Back leaves a page before it leaves what is open in the player. Recap has the window to itself. `PlayerPages` holds what is open in the player, so it goes along when the window turns or is resized.

The progress bar's loudness comes from `LevelProcessor`, which reads the audio the player has already decoded and passes it on unchanged. The readings stay in memory for the last few episodes, are never saved or sent, and need no permission.

The Glyph Matrix on the back of a Nothing Phone (3) can show the sleep timer, or how long is left. It is only in a Nothing build made with Nothing's own kit, which isn't in this repository; `modemade-ui/docs/glyph-matrix.md` has the steps. That build asks for one more permission, the phone maker's own for the lights. Nothing leaves the phone.

## Porting and behavior

The MIT-licensed app logic and tests were ported from Earnest v1.4.4 (commit 912af6a6726570c2b9c0cd25814bc62f30ea5088), whose repository has since been deleted. Preserve its notices and report behavior differences. New repository history and app identity are intentional; do not copy old repo history, local state, private signing configuration or keys. Public, license-reviewed runtime assets are explicitly listed in NOTICE.md. The complete source port preserves the original feature implementations and regression tests. Skin-specific presentation improvements must share the same data, media session and actions. See [feature parity roadmap](feature-parity.md), [backup bounds and stable queue restoration](backup-restore-bounds.md), and [OPML import bounds](opml-import-bounds.md).

The media session grants private commands only to the matching application package **and UID**, full vehicle browsing/queue actions only to independently verified Android Auto, and recent-resume access to verified trusted system controllers. Other controllers retain ordinary transport but cannot set, inject, clear or reorder the playlist. Widget and PiP playback actions use non-exported receivers and immutable explicit PendingIntents.

Data safety, minimal permissions, testable bounded decoding, private feed credential boundaries, reliable offline files and single session ownership are non-negotiable invariants. A later data migration/import is explicit and user-controlled, not automatic cross-app access. Scope and privacy docs must evolve with implemented features.

## Verification

Every skin must pass lint, unit tests and release assembly. Later add screenshot tests (light/dark, normal and large fonts, narrow/expanded screens), accessibility and behavior tests, and physical device tests including background playback and signed style switching. Review each PR; do not claim those later checks passed until executed.

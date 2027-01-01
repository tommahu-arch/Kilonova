# Kilonova

Personal fork of the Android launcher Supernova (https://github.com/tanujnotes/Supernova, AGPL-3.0).
Fork: https://github.com/tommahu-arch/Kilonova (`origin`); upstream is `tanujnotes/Supernova` (`upstream`).
Kilonova keeps one long-lived branch, `main` (also the GitHub default); upstream's active branch is `upstream/dev`.
Work is one short-lived branch per requirement, merged into `main` after testing, then deleted.

## Licence rules
- Stays AGPL-3.0. Keep upstream copyright/licence notices; mark modified files as modified.
- Rename is cosmetic: `applicationId` is `com.kilonova.launcher` (debug and release share it), but the Kotlin
  namespace/package stays `com.supernova.launcher` and class names (`SupernovaApp`, `SupernovaPopupMenu`, ...)
  are unchanged on purpose, to keep upstream merges clean. Do not mass-rename.

## Target and constraints
- Test device: Samsung Galaxy Tab S12 Ultra, NOT rooted, Knox must not be tripped. No-root solutions only
  (no root-only APIs, no bootloader or system-partition changes, no signature-permission tricks).
- Debug and release are one app, same package and same labels ("Kilonova", "Kilonova Settings"), signed with the
  same key, so `adb install -r` of either updates the other in place and keeps the data (a lower versionCode
  can't be installed over a higher one). Installing the renamed package the first time is a new app: re-grant
  notification access. Never run `connectedDebugAndroidTest` on the phone: Gradle uninstalls the app after.

## Stack
Kotlin, classic Android Views (no Compose), ~62k LOC. minSdk 28, targetSdk 36, compileSdk 37.
Gradle 9.7.1, AGP 9.4.1, Kotlin 2.4.20, JVM target 17.

## Build and test (Arch Linux)
- JDK 17, Android SDK at `~/android/sdk` (platform 37.0). `local.properties` points at it.
- Since the upstream 0.3.7 merge the app has two flavors, `offline` and `online` (same application id). Kilonova uses
  `offline`; INTERNET is in the main manifest, so both behave alike. Tasks carry the flavor:
  Build: `./gradlew assembleOfflineDebug` -> `app/build/outputs/apk/offline/debug/app-offline-debug.apk`
  (release: `assembleOfflineRelease`, `.../offline/release/app-offline-release.apk`; check the paths after the build).
- Unit tests: `./gradlew testOfflineDebugUnitTest` (single: `--tests '*DockInsertTest*'`)
- Install: `adb install -r --user 0 app/build/outputs/apk/offline/debug/app-offline-debug.apk`. Without `--user 0` adb installs
  for every user, including One UI's Dual Messenger profile (user 95), which adds two extra profile icons
  (Kilonova and Kilonova Settings). Remove a stray copy with `adb shell pm uninstall --user 95 <package>`.
- Always build and run the unit tests before saying a change is done. Never claim a UI change works on the
  tablet; say what to check by hand.

## Git workflow
- `git switch main && git switch -c <branch>` per requirement; small commits.
- Stage with `git add -u` (not `-A`): untracked patch/scratch files must not be committed.
- Pull upstream later with `git fetch upstream && git merge upstream/dev`.
- `gh` quirks: `gh repo rename` needs `--repo`; `gh repo fork --remote` only from inside a clone.

## Release process
Releases: https://github.com/tommahu-arch/Kilonova/releases (Kilonova-<version>.apk). Current: v0.0.16.
Upstream's own tags (v0.1.7 ... v0.2.1) are in the repo; Kilonova's start at v0.0.1 and must not reuse them.
- Version lives in `app/build.gradle.kts`: `versionName` (0.0.N) and `versionCode`. versionCode must only go up
  (0.0.1 = 1, 0.0.2 = 22, 0.0.3 = 23, 0.0.4 = 24, 0.0.5 = 25, 0.0.6 = 26, 0.0.7 = 27, 0.0.8 = 28, 0.0.9 = 29, 0.0.10 = 30, 0.0.11 = 31, 0.0.12 = 32, 0.0.13 = 33; from 0.0.14 on, 1000 + N: 0.0.14 = 1014, 0.0.15 = 1015,
  0.0.16 = 1016). Upstream's What's new files
  `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` use small codes (2..21, then 33 for its v0.3.3 and up),
  so Kilonova's own range 1000+ keeps them apart; `33.txt` stays Kilonova 0.0.13's. Add `<versionCode>.txt` for every release
  (it ships in the APK as `assets/<versionCode>.txt`; a missing file leaves About > What's new empty).
- Signing: release key `~/.android/kilonova-release.jks`, passwords in the gitignored `keystore.properties` at the
  repo root. Never commit either. Every release must use this one key or installs can't update; back both up.
  Without the properties file `assembleRelease` produces an unsigned APK.
- Flow: branch from `main`, bump version + add the changelog, then `./gradlew testOfflineDebugUnitTest assembleOfflineRelease`
  (R8 shrinking is on, so the release build can differ from debug). Check with `apksigner verify --print-certs`
  (SHA-256 of the cert must be `132f71f6...0ecb6`) and `aapt2 dump badging` (package, versionCode/Name).
  Copy `app/build/outputs/apk/offline/release/app-offline-release.apk` to `~/Kilonova-<version>.apk`, install it with
  `adb install -r --user 0 ...`, and let Thomas test by hand before publishing.
- Publish only on Thomas's go-ahead: merge into `main` (`--no-ff`), annotated tag `v<version>` on the merge,
  `git push origin main v<version>`, then `gh release create v<version> ~/Kilonova-<version>.apk --repo
  tommahu-arch/Kilonova --title "Kilonova <version>" --notes ...`. Delete the merged branch.
- Debug and release are the same package, so one app on the phone: install whichever you are testing over it.

## Requirements and status
Decisions were made under Thomas Mahu's authority; do not change scope without asking.

- **R1 Pixel-based capacity (on hold, 2026-11-14).** Items per axis = `floor(shortSide / (iconSize * zoom + minGap))`;
  `minGap` is a user setting in dp (default 8 dp is a guess). Replaces the hard limits in
  `data/GridLimits.kt` for desktop, dock, drawer, folders and the search page; the Labs "Big grid" toggle
  becomes unnecessary. Clamp stored values at layout time, never at storage time. Shortest screen side is
  the reference so counts are rotation-stable. No 90-degree icon rotation (idea dropped). The search page
  grid has not been inspected yet.
- **R2 Dock cap and overflow (overflow done in 0.0.16; cap on hold).** On hold: an optional cap (none, or fixed N),
  effective limit = min(pixel capacity, N), and moving icons to a new page when capacity falls. Done: a drop on a page
  with no room asks, then moves the last items to another dock page or a new one (`data/DockOverflow.kt`); at five full
  pages it is refused. A dock drop never sends an icon home. Long press on an empty dock page removes it.
- **R3 Dock drag and drop (done, verified on tablet, merged into `main`).** Insert and shift neighbours with a
  live preview, visible slot targets, nearest-slot snapping with hysteresis, large drop zone, clear
  feedback when the page is full. Code: `ui/LiveDragController.kt` (target finding, preview),
  `data/DockInsert.kt` (pure shift plan), `LauncherRepository.withDockGap/movedToDock`,
  `LauncherActivity.handleDropToDock/renderDock`. The middle third of an icon makes a folder, anywhere else inserts.
  Since 0.0.16 (upstream dock widgets and side dock): an icon pushes a widget along when there is room, a dragged widget
  previews `DockWidgets.place`, preview offsets come from the slot views (`dockBar.slots`), so a column works too, and a
  drag held at the dock's end (top/bottom in the side dock) turns its page (`LiveDragController.trackDockFlip`).
  Side dock page swipes stay horizontal (Thomas's choice: icon swipe actions use up/down).
- **R4 Notification rows in the icon menu (done, verified on tablet).** Wider column, up to 3 lines
  (`SupernovaPopupMenu.addNotification`, `NOTIFICATION_MAX_LINES`/`NOTIFICATION_TEXT_MAX_DP`). Since 0.0.14 the
  swipe-to-clear is upstream's (#424, `ui/SwipeAwayTouch.kt`, `SupernovaNotificationListener.clear`); ours was dropped.
  Settings > Popup menu > Notifications shown (`Pref.popupNotificationCount`, 1..5, default 2): the rest of the app's
  notifications (listener keeps 12) wait in `SupernovaPopupMenu.addNotificationReserve` and replace a swiped-away row
  in place (`refillNotification`).
  Persistent/non-clearable notifications are already excluded from badges by `BadgeCounting`, so no hide filter.
- **Drawer icons (done, verified on device, merged into `main`).** App and Settings use Thomas's framed PNGs
  (`art/`, scaled into `mipmap-*dpi/ic_launcher_kilonova*.png`) as legacy, non-adaptive icons (Thomas's choice),
  so the frame shows exactly as drawn with the System icon shape; a chosen shape clips them, and themed mode
  uses a glyph generated from the picture. Upstream's adaptive `ic_launcher*` XMLs are left untouched.
- **R5 Samsung Finder as search engine (done, verified on device, merged into `main`).** Settings > Search
  gets a radio "Search engine": Kilonova (default) or Samsung Finder, the latter offered only when the phone has
  it (One UI 9+: `com.sec.android.app.launcher/.search.SearchActivity`, action SEARCH, extra `query`). With
  Finder picked the search preview and the Providers group hide, and only the desktop search bar tap and the
  Open search gesture go to Finder; Search-for-a-phrase gestures, the feed pull-down, the drawer and its search
  stay internal. Falls back to Kilonova's search if Finder can't start. Code: `search/SamsungFinder.kt`,
  `SearchEngine` in `data/SettingEnums.kt`, `LauncherActivity.openSamsungFinder`,
  `SettingsCatalogue.hiddenUnderFinder`.
- **Folder tap action (done, released in v0.0.2; search added in v0.0.3, installed on the phone, not yet hand-verified).**
  With "Swipe to open folder" on, the folder's Edit sheet shows a "Tap action" row above Swipe up: the app,
  shortcut or launcher action a tap launches; default is the first app in the folder, "Nothing" resets it.
  Reuses the swipe action picker. Code: `LauncherItem.tapAction/tapLabel`, `LauncherRepository.setFolderTapAction`,
  `ui/FolderEditSheet.kt` (`onEditTap`), `LauncherActivity.launchFolderTap` and `showSwipeActionPicker(tap = true)`.
  The picked pick is kept when the switch goes off, like the swipe-up action.
- **R6 True black (done in v0.0.4, installed on the phone, not yet hand-verified).** Style > Theme > True black: the dark
  theme's base shades are theme attributes (`lookBackground/Surface/Drawer/Raised/Nav/Band`, `values/attrs.xml`);
  `ThemeOverlay.Supernova.TrueBlack` swaps them, applied by `ThemeEngine.applyTheme` (only while dark; Kotlin side:
  `ThemeEngine.backgroundColor/surfaceColor/raisedColor/drawerColor`). The dock's base colour stays navy.
- **Custom color (done in v0.0.4).** Every `rows.color` row (badge, badge text, label, ...) ends with "Custom color...":
  a typed hex (RRGGBB or AARRGGBB), stored as #AARRGGBB. Code: `SettingsCatalogue.Rows.color`, `SettingsActivity.promptHexColor`.
  Not done: a free-hex accent colour (the accent is 10 static overlays; idea: `ResourcesLoader`, API 30+).
- **Lock dock (done in v0.0.4).** Settings > Dock > Advanced: dock icons and docked folders (and their members) can't be
  lifted, dropped onto, removed or edited. `Pref.dockLocked`, `DesktopLock.dockLocks`, `LiveDragController.lockedByDock/dockable`,
  `LauncherActivity.lockedFor/handleDropToDock`. Separate from Lock desktop, which already refuses all drags.
- **Swipe mark color (done in v0.0.5).** Settings > Icons > Swipe mark color: the bar under icons with a swipe action
  (and swipe-to-open folders) has its own colour, white by default (it used to follow Label color). `Pref.swipeMarkColor`,
  `LauncherActivity.viewForItem`, row via `rows.color`.
- **R7 Store categories for Drawer groups (done in v0.0.6, installed on the phone, not yet hand-verified).** Each drawer
  group can take apps by Google Play / F-Droid category (`DrawerGroup.storeCats`, keys `play:ID`, `fdroid:Name`,
  `special:samsung|unsorted`; a key belongs to one group). Priority: F-Droid narrow > Play > F-Droid broad (`StoreSorting`);
  com.samsung.* leftovers -> "Samsung built-in apps", the rest -> "Unsorted apps"; hand-picked members win.
  `LauncherViewModel.drawerGroups()` is the effective list (members + store-sorted), `storedDrawerGroups()` what is written.
  Lookup: `store/StoreSync` (F-Droid index-v2 weekly, ETag, streamed; one Play page per app, 1.2 s apart, unmetered only
  unless "Update now"), cached in `filesDir/store/*.json` (`StoreCache`: Play hit 30 d, not listed 14 d, failure retry 1 d).
  Adds INTERNET + ACCESS_NETWORK_STATE. Placeholder badges `ic_store_play/fdroid.xml` await Thomas's SVGs.
- **Releases.** v0.0.1 (versionCode 1): first release, R3, R4, R5, drawer icons. v0.0.2 (versionCode 22): folder tap action
  and What's new text. v0.0.3 (versionCode 23): search box in the action picker (`ui/ActionPickerSheet.kt`: filters the
  showing tab, text kept across tabs; also in swipe and gesture pickers) and debug builds signed with the release key
  (from 0.0.4 on, debug and release are one package). v0.0.4 (versionCode 24): True black, Lock dock, Custom color. v0.0.5 (versionCode 25): Swipe mark color. v0.0.6 (versionCode 26): store categories, Backup location. v0.0.7 (versionCode 27): upstream 0.2.2 and 0.2.3 merged. v0.0.8 (versionCode 28): fix for store categories lost after 0.0.7. v0.0.9 (versionCode 29): apps metadata view, drawer Add group button. v0.0.10 (versionCode 30): upstream Supernova 0.2.4 and later merged (nested drawer folders, any accent colour, more search engines, ...), drawer "Move to..." in the app long-press menu (`LauncherActivity.showMoveToGroup`, `LauncherViewModel.moveAppToGroup`), PRIVACY.md rewritten for the store lookup. v0.0.11 (versionCode 31): upstream Supernova 0.2.5 to 0.2.8 merged (performance, Return to default page, 5 dock pages, group drag between Tabs and Folders; upstream's colour picker and action-picker search replace ours). v0.0.12 (versionCode 32): upstream Supernova 0.2.9 and later merged (smoother paged drawer, sticky settings titles, greyed rows lead to their switch, more icon packs); our Lock dock row now uses `waitsOn(..., dockOff)`. On the tablet the update lost the badge settings and notification access, cause not found. v0.0.13 (versionCode 33): upstream Supernova 0.3.0 to 0.3.2 merged (languages, folder animations, up to 100 pages, nested home folders, fullscreen feed widgets, one icon size everywhere). Kilonova keeps store categories in `DrawerGroup` field 11 with upstream's "hide" after them, and drops translations of strings whose English it changed. After the update Thomas found Home screen icon size at 135% (the tablet profile default) instead of 100% and set it back; cause not confirmed. v0.0.14 (versionCode 1014): upstream Supernova 0.3.3 and later merged (Settings only inside the launcher, upstream's notification swipe, blur), Notifications shown setting with refill on swipe; versionCodes move to 1000 + N. v0.0.15 (versionCode 1015): upstream Super Launcher 0.3.4 to 0.3.7 merged (Supernova renamed Super Launcher upstream, Kilonova keeps its name; screen reader support, Settings tabs in the header, offline/online flavors, manual order in drawer folders, notification swipe-and-refill); `DrawerGroup` keeps hide in field 11, manual order in 12 and our store categories in 13 (0.0.6-0.0.14 layout still decodes); upstream's "dock icons fill their slots" (#680) left as is, no gap between crowded dock icons. All published on GitHub,
  signed with the same key. v0.0.16 (versionCode 1016): upstream Super Launcher 0.4.0 and later merged (widgets in the
  dock, side dock on landscape phones, custom accent, app shortcuts Show/Hide/Minimised, custom search providers, new
  languages); translations of the licence and privacy strings are dropped. Adds the dock work under R2 and R3, and
  clears a leftover dock slide on rotation (it pushed the side dock's icons out of sight). Installed on the S23 Ultra;
  not yet tried on the tablet.

## Gotchas learned
- `DockSlide` can be left holding a finished page turn (cause unknown); `relayoutForConfiguration` cancels it, or the
  stale offset pushes the slots out of the dock after a rotation.
- One UI hands launchers (`LauncherActivityInfo.getIcon`) Kilonova's legacy icons already cut to its
  squircle, so `AppCatalog.activityIcon` loads Kilonova's own entries from its own resources instead.
- `SupernovaPopupMenu` is a `PopupWindow` sized once at `show()`; changing rows afterwards needs `refit()`.
- A drag moves only views; the model is written at the drop and `renderDock` rebuilds the row, so any
  view-side preview state must be reset there (see `translationX = 0f`).
- Dock ranks are `page * dockCount + slot`; code that shifts ranks must stay within one page.
- Upstream runs detekt after `testDebugUnitTest` against `app/detekt-baseline.xml`. Kilonova's code is in that
  baseline: on a merge conflict there, take upstream's copy and rerun `./gradlew :app:detektBaseline`.
- Since upstream 0.3.3 (#518) Settings is no launcher entry: `SettingsLauncherAlias` has no LAUNCHER filter and
  `data/OwnSettings.kt` adds it to the drawer; `AppCatalog.ownSettingsIcon` loads Kilonova's settings icon.

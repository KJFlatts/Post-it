# Stickies

A yellow sticky note for your Android home screen. Small, private and offline:
no account, no analytics, and no internet permission. Notes are stored only on the phone.

| Light | Dark | Resized wide |
|---|---|---|
| ![light](docs/screenshots/light_lines.png) | ![dark](docs/screenshots/dark_lines.png) | ![wide](docs/screenshots/light_wide.png) |

- Tap **Add title** to give a note a larger, bold heading. It stays at the top while the lines
  scroll. Tap it to change it, or clear the text to take it away.
- Tap **+** to type a line (up to 500 characters). The newest line goes on top.
- Tap the **palette** to recolor a note: yellow, pink, blue, green, orange, purple, or any
  custom color (color square, hue bar or hex code). Each preset has a hand-picked dark-mode
  version; for custom colors the dark version and ink are worked out automatically and always
  meet WCAG AA contrast (4.5:1).
- In the palette, choose **Follow system**, **Light**, or **Dark** for that note, then tap
  **Save** to apply its color and appearance.
- Tap a line's words to **edit** it in place, in the same small dialog.
- **A−** and **A+** in that dialog change the font size (8 steps, 11 to 40), previewed as you
  type. The title and every line each keep their own size.
- Tap **×** to remove a line. The **undo** arrow reverses removals, edits, size changes and
  title changes, most recent first (it keeps the last 20).
- Scrolls when long. Resize it like any widget. An empty note says *Blank note*.
- **Share** text from any app and pick **Add to Stickies** to add it as a line.
  If you have more than one note, it asks which one.
- Every note you place is a separate note that starts blank.

<img src="docs/screenshots/light_sizes.png" width="240" alt="a title and lines in different sizes"> <img src="docs/screenshots/title_dialog.png" width="300" alt="title dialog with A− and A+">

![all colors, light and dark](docs/screenshots/colors.png)

<img src="docs/screenshots/picker.png" width="300" alt="color picker">

Needs Android 12 or newer.

## Install it (for friends)

See **[INSTALL.md](INSTALL.md)**. The APK is on the
[Releases page](https://github.com/kjflatts/post-it/releases/latest).

## Build it yourself

Requirements: JDK 17+ and the Android SDK (platform 36). Point `local.properties` at the SDK
(`sdk.dir=/path/to/Android/sdk`) or open the folder in Android Studio.

```sh
./gradlew testDebugUnitTest          # unit tests: add / edit / remove / undo, colors, storage, widget layout
./gradlew assembleDebug              # debug APK → app/build/outputs/apk/debug/
./gradlew assembleRelease            # signed release APK (needs the signing key, see SIGNING.md)
./gradlew verifyReleaseApkSize        # build release and check the 3 MiB APK size budget
./gradlew testDebugUnitTest -Psnapshots --tests '*WidgetSnapshotTest*'
                                     # redraws docs/screenshots/ with Robolectric
```

Use the **release** APK for downloads. Debug APKs keep unshrunk library code and can be
around 15 MB even when the optimized release is around 2 MB. The release build removes
unused code and resources; adding a feature does not require shipping all of its libraries.
`verifyReleaseApkSize` fails if the release APK exceeds 3 MiB so size regressions are caught
before uploading. Without the original signing key, the release APK is unsigned; see
[SIGNING.md](SIGNING.md) before distributing it as an update.

## How it's put together

| Piece | File |
|---|---|
| Add / edit / remove / undo rules (pure Kotlin) | `app/src/main/java/.../note/NoteEditor.kt` |
| Font size steps | `note/Line.kt` |
| Local storage (one DataStore file, keyed by widget id) | `note/NoteStore.kt`, `note/LineCodec.kt` |
| Widget UI (Jetpack Glance) | `widget/StickyNoteContent.kt`, `widget/StickyWidget.kt` |
| × and undo buttons | `widget/Actions.kt` |
| "+" / edit-line / title dialog | `AddLineActivity.kt` |
| Share-sheet target | `ShareActivity.kt` |
| Note colors, dark-mode and ink derivation (pure Kotlin) | `note/NoteColor.kt` |
| Color picker dialog | `ColorPickerActivity.kt`, `picker/ColorViews.kt` |
| Paper and folded corner (drawn per note color) | `widget/StickyNoteContent.kt`, `res/drawable/fold_flap.xml`, `tape.xml` |
| App and dialog theme colors (light / dark) | `res/values/colors.xml`, `res/values-night/colors.xml` |

Privacy details: the manifest strips `INTERNET`; backup and device-to-device transfer are
turned off so notes never leave the phone. The other permissions in the APK (wake lock,
boot completed, foreground service, network *state*) come from WorkManager, which Glance
uses to refresh widgets; none of them let the app send data anywhere.

## Releasing a new version

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. `./gradlew testDebugUnitTest verifyReleaseApkSize`
3. Upload `app/build/outputs/apk/release/app-release.apk` to a new GitHub release, named
   `Stickies-<version>.apk`.

Always sign with the same key (see [SIGNING.md](SIGNING.md)). Otherwise phones refuse
the update and friends would have to uninstall, losing their notes.

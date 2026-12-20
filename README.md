# All Converter — native Android file studio

A privacy-first Android converter built in **Kotlin + Jetpack Compose + Material 3**. It runs offline, includes an in-app browser for a user-authorized folder, previews inputs before conversion, previews the finished file automatically, and has no network permission.

## Conversion tools

| Tool | Input → output | Details |
| --- | --- | --- |
| Images to PDF | Up to 100 images → PDF | One photo per page; reads EXIF orientation and scales large images for memory safety. |
| PDF to images | PDF → ZIP of PNG pages | Uses Android's PDF renderer; 1–500 pages per job; exports at up to 2400 px on the long edge. |
| Word to PDF | DOCX → PDF | Offline OOXML renderer preserves common paragraph/run formatting, page sizing, tables, and embedded pictures. Word-specific features (tracked changes, charts, SmartArt, complex floating layouts, some fonts/numbering) may differ; legacy `.doc` is unsupported. |
| Image converter | Image → JPEG, PNG or WebP | Automatically corrects common EXIF rotations. JPEG flattens transparency to white. |
| Text to PDF | UTF-8 TXT / Markdown → PDF | Converts the text layer; Markdown styling is not rendered. |

The app deliberately lists only formats it can handle. Every job starts with an in-app file preview; successful conversions open an in-app result preview and can be shared. Unsupported, encrypted, damaged, or unusually large files fail with a useful error instead of being uploaded. Text import is capped at two million characters per job; DOCX archives, image batches, and rendered PDF pages have safety limits. Recent conversions, the chosen folder grant, and appearance preference are stored locally; history can be cleared in Settings.

## Build

Requirements: JDK 17 and Android SDK Platform 37.1 / Build Tools 37.0.0. The app targets Android 36 and compiles against API 37.1. The checked-in Gradle Wrapper downloads the pinned Gradle 9.9.4 distribution and verifies its SHA-256 before use.

```sh
./gradlew --no-daemon assembleDebug
# app/build/outputs/apk/debug/app-debug.apk

./gradlew --no-daemon lintRelease testDebugUnitTest assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

The project uses AGP 9.2, Kotlin 2.4.10, the Compose compiler plugin, and the Compose BOM to keep Compose library versions aligned. Compose BOMs are the Android-recommended way to select mutually compatible Compose artifacts: [Compose BOM guide](https://developer.android.com/develop/ui/compose/bom).

## GitHub Actions APKs

`.github/workflows/android.yml` builds and verifies the release APK on pushes, pull requests, and manual runs. Download the `all-converter-apk` workflow artifact (30-day retention). Push a semantic version tag such as `v2.0.0` to also publish a GitHub Release with the APK attached.

The CI APK is debug-signed so it can be installed for testing. It is **not a production / Play Store signing key**. Use a private keystore stored in GitHub Actions secrets before public production distribution; never commit a keystore or its passwords.

## Design and architecture

- `MainActivity.kt` — Compose app shell, liquid-glass-inspired dashboard, conversion preview flow, activity history, and settings.
- `FilesScreen.kt` — in-app navigation of the folder tree the user explicitly grants through Android's Storage Access Framework; no all-files permission is requested.
- `PreviewScreens.kt` — input details/content preview and the automatic in-app output viewer for images, PDFs, and PNG ZIPs.
- `DocxLayoutPdf.kt` — offline OOXML formatting, table, and embedded image rendering into PDF.
- `ui/theme/AllConverterTheme.kt` — custom light/dark Material 3 color system and typography.
- `ConverterViewModel.kt` — lifecycle-aware conversion state, progress, Preferences DataStore persistence, migration from the v1 SharedPreferences file, and recent activity.
- `ConversionEngine.kt` — offline image/PDF/text/DOCX conversion routines.
- `CreateOutputDocument.kt` — typed Android `ACTION_CREATE_DOCUMENT` result contract.
- `.github/workflows/android.yml` — CI build, signature verification, APK artifact, and tag release.

## Why the system picker?

The Storage Access Framework lets the user grant access to a folder; the app then browses that folder in its own UI without a separate file-manager app or broad storage permissions. Android intentionally prevents ordinary apps from silently listing every private and shared-storage path, so the user chooses which folder is visible. See [Android's file-access guidance](https://developer.android.com/training/data-storage/shared/documents-files). Preferences DataStore replaces the earlier SharedPreferences state and migrates the old appearance and activity values on first launch; see [Android DataStore](https://developer.android.com/jetpack/androidx/releases/datastore). The Gradle distribution and wrapper JAR are SHA-256 pinned against [Gradle's published checksums](https://gradle.org/release-checksums/).

## License

MIT. See [LICENSE](LICENSE).

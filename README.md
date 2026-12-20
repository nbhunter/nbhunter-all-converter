# All Converter — native Android file studio

A privacy-first Android converter built in **Kotlin + Jetpack Compose + Material 3**. It runs offline, uses Android's system document picker for files, and has no network permission.

## Conversion tools

| Tool | Input → output | Details |
| --- | --- | --- |
| Images to PDF | Up to 100 images → PDF | One photo per page; reads EXIF orientation and scales large images for memory safety. |
| PDF to images | PDF → ZIP of PNG pages | Uses Android's PDF renderer; 1–500 pages per job; exports at up to 2400 px on the long edge. |
| Word to PDF | DOCX → PDF | Extracts readable text. It does not preserve Word layout, images, charts or advanced formatting. Legacy `.doc` is unsupported. |
| Image converter | Image → JPEG, PNG or WebP | Automatically corrects common EXIF rotations. JPEG flattens transparency to white. |
| Text to PDF | UTF-8 TXT / Markdown → PDF | Converts the text layer; Markdown styling is not rendered. |

The app deliberately lists only formats it can handle. Unsupported, encrypted, damaged, or unusually large files may fail with a useful error instead of being uploaded. Text import is capped at two million characters per job; image batches and rendered PDF pages are capped to keep memory use predictable. Recent conversions and the appearance preference are stored locally; the user can clear conversion history in Settings.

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

- `MainActivity.kt` — Compose app shell, searchable/category-filtered converter dashboard, activity history, settings, and SAF launchers.
- `ui/theme/AllConverterTheme.kt` — custom light/dark Material 3 color system and typography.
- `ConverterViewModel.kt` — lifecycle-aware conversion state, progress, Preferences DataStore persistence, migration from the v1 SharedPreferences file, and recent activity.
- `ConversionEngine.kt` — offline image/PDF/text/DOCX conversion routines.
- `CreateOutputDocument.kt` — typed Android `ACTION_CREATE_DOCUMENT` result contract.
- `.github/workflows/android.yml` — CI build, signature verification, APK artifact, and tag release.

## Why the system picker?

The Storage Access Framework grants access only to files a user explicitly chooses, avoiding broad storage permissions. See [Android's file-access guidance](https://developer.android.com/training/data-storage/shared/documents-files). Preferences DataStore replaces the earlier SharedPreferences state and migrates the old appearance and activity values on first launch; see [Android DataStore](https://developer.android.com/jetpack/androidx/releases/datastore). The Gradle distribution and wrapper JAR are SHA-256 pinned against [Gradle's published checksums](https://gradle.org/release-checksums/).

## License

MIT. See [LICENSE](LICENSE).

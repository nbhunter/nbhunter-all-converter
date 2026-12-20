# all-converter

A native Android file converter that works offline. Select files with Android's system document picker, choose where to save the result, and convert locally on your device. No account, uploads, or network permission.

## Conversions

| Tool | Input | Output | Notes |
| --- | --- | --- | --- |
| Images to PDF | Multiple Android-decodable images (including JPEG, PNG and WebP) | One PDF | One image per page; long-edge image resolution is capped for memory safety. |
| PDF pages to images | PDF | ZIP of PNG pages | Each page is exported as `page-001.png`, etc.; documents over 500 pages are rejected. |
| Word DOCX to PDF | DOCX | PDF | Converts readable document text. Word layout, fonts, images, charts and advanced formatting are not preserved. Legacy `.doc` is not supported. |
| Convert an image | One Android-decodable image | JPEG, PNG or WebP | JPEG uses lossy compression; PNG is lossless. |
| Text to PDF | UTF-8 text, TXT or Markdown | PDF | Converts text content; Markdown syntax is not styled. |

The app deliberately does not claim to convert every file type: file formats need their own decoders and encoders. Unsupported, damaged, encrypted, or unusually large files may fail with an explanation. Conversion is done on-device using Android's native PDF and image APIs; input and output access is granted through the Storage Access Framework.

## Build locally

Requirements: JDK 17, Android SDK Platform 35, and Gradle 8.9.

```sh
gradle --no-daemon assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk

gradle --no-daemon assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

## GitHub Actions APK builds

`.github/workflows/android.yml` builds the release APK on pushes to `main` or `arena/**`, pull requests, and manual runs. Download the **all-converter-apk** artifact from the workflow's Artifacts section (kept for 30 days). To create a GitHub Release with the APK attached, push a version tag such as:

```sh
git tag v1.0.0
git push origin v1.0.0
```

The workflow's APK is signed with Android's public debug signing key so it can be installed for testing. It is **not suitable for Play Store or production distribution**. Before production publishing, configure a private signing key via GitHub Actions secrets and update `app/build.gradle.kts`; never commit a keystore or passwords.

## Project structure

- `app/src/main/java/com/nbhunter/allconverter/MainActivity.kt` — native Android UI and document-picker flow.
- `app/src/main/java/com/nbhunter/allconverter/ConversionEngine.kt` — local conversion routines.
- `.github/workflows/android.yml` — CI build, APK artifact, and tag-based GitHub Release.

## License

MIT. See [LICENSE](LICENSE).

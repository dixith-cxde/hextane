# Hextane

Android app for tracking and updating APKs from Git repositories, F-Droid repositories, and web pages.

Hextane is in early development (v0.1.0). The Material 3 interface, source URL detection, per-source configuration, GitHub repository search, and GitHub stars import are implemented. Tracked apps currently live in memory with sample entries; local persistence, update checking, and APK downloading/installation are still to be wired up.

## Features

- Tracked apps grouped into Updates, Installed, and Not installed, with sorting by name or recently added
- Automatic source detection from pasted URLs, with manual source override
- Four ways to add apps: paste a URL, search GitHub repositories, paste a list of URLs, or import a GitHub user's starred repositories
- Per-source and shared options including pre-release tracking, APK include/exclude regex filters, CPU architecture matching, and optional access tokens
- Material 3 expressive interface with light/dark themes and dynamic wallpaper color on Android 12 and newer

## Supported sources

- GitHub (`github.com`)
- GitLab (`gitlab.com` and self-hosted `gitlab.*` instances, including nested groups)
- Codeberg (`codeberg.org`)
- Forgejo and Gitea instances
- Bitbucket (`bitbucket.org`)
- SourceHut (`git.sr.ht`)
- F-Droid (`f-droid.org`) and IzzyOnDroid (`apt.izzysoft.de`)
- Web pages (HTML fallback with regex link matching)

## Requirements

- Android 8.0 (API 26) or newer to run
- JDK 17 and Android SDK (compile SDK 37, target SDK 36) to build

## Building

Build a debug APK with the Gradle wrapper:

```bash
./gradlew :app:assembleDebug
```

The output APK is written to `app/build/outputs/apk/debug/`.

### Release builds

Release builds enable minification and resource shrinking. To sign a release build locally, create a gitignored `keystore.properties` file in the project root:

```properties
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Alternatively, pass `HEXTANE_KEYSTORE`, `HEXTANE_KEYSTORE_PASSWORD`, `HEXTANE_KEY_ALIAS`, and `HEXTANE_KEY_PASSWORD` as environment variables, then run:

```bash
./gradlew :app:assembleRelease
```

You can override `versionCode` and `versionName` with `HEXTANE_VERSION_CODE` and `HEXTANE_VERSION_NAME`. Pushing a `v*` tag triggers [the release workflow](.github/workflows/release.yml) to build, sign, and publish the APK and its SHA-256 checksum on GitHub Releases (skipped if the commit message contains `[no release]`).

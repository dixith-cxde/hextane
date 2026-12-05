# Hextane

Android app for tracking and updating APKs from Git repositories, F-Droid repositories, and web pages.

Hextane checks public sources for new releases (pre-releases too), downloads the APK that fits your phone, and installs it through Android's installer. It needs no accounts or API keys, and a fresh install starts with an empty list.

## Features

- Real release checks, APK downloads and installs; every install and update goes through Android's own confirm screen
- Install any listed release, including pre-releases, from an app's page
- Background update checks (WorkManager) with notifications, Wi-Fi only option, and optional background downloads of updates (tap the notification to install)
- Checks on open when the last check is over 30 minutes old
- Downloads verified against the SHA-256 checksum GitHub publishes for release files
- Release notes rendered from Markdown, with tappable links
- In-app self-update from Hextane's own GitHub releases
- App icons from the installed app, the repository (fastlane metadata, launcher mipmaps) or F-Droid
- Sort and filter menus (name, added, latest release, status; source)
- Automatic source detection from pasted URLs, with manual source override
- Ways to add apps: paste or share a URL, search GitHub repositories, paste a list of URLs, import a GitHub user's starred repositories, or import an Obtainium export
- Back up and restore your apps and their settings as a JSON file
- Per-source and shared options including pre-release tracking, APK include/exclude regex filters and CPU architecture matching
- Material 3 Expressive interface: light/dark/pure black, dynamic wallpaper color, or one of 13 palettes in four styles

## Supported sources

- GitHub (`github.com`)
- GitLab (`gitlab.com` and self-hosted `gitlab.*` instances, including nested groups)
- Codeberg (`codeberg.org`)
- Forgejo and Gitea instances
- Bitbucket (`bitbucket.org`)
- SourceHut (`git.sr.ht`, read from the refs page)
- F-Droid (`f-droid.org`) and IzzyOnDroid (`apt.izzysoft.de`)
- Web pages (HTML fallback with regex link matching)

## Requirements

- Android 8.0 (API 26) or newer to run
- JDK 17 and Android SDK (compile SDK 37, target SDK 36) to build

## Testing

```bash
./gradlew :app:testDebugUnitTest
```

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

You can override `versionCode` and `versionName` with `HEXTANE_VERSION_CODE` and `HEXTANE_VERSION_NAME`.

### Automatic releases

[The release workflow](.github/workflows/release.yml) runs on every push to `main`: it bumps the minor version from the latest `vX.Y.Z` tag, builds and signs the APK, and publishes it (with its SHA-256) as a GitHub Release, which installed copies of Hextane then offer as an in-app update.

- `[patch]` or `[major]` in the commit's first line picks that bump instead; `[no release]` there skips the build.
- Pushing a tag yourself (`v0.3.0`, or `v0.3.0-beta.1` for a pre-release) releases exactly that version.
- It can also be run from the Actions tab with a bump or an exact tag.

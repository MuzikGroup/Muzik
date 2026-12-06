---v8.2.7

## What's New

- Added a visible **Continue with Google** button in the sign-in screen for direct access to Google authentication.
- The button uses Muzik’s existing YouTube Music session validation, so successful sign-in continues to preserve playback and queue state.

---v8.2.6

## What's New

- The in-app updater now handles GitHub API failures and incomplete release responses with clear actionable errors instead of the misleading “No value for tag_name” message.
- Android sign-in no longer restarts the process, preserving active playback, queue state and position while credentials are saved.

## Improvements

- Desktop Linux playback now discovers valid nonstandard audio mixer routes when the preferred routes are unavailable.
- Android and desktop release metadata remain synchronized at 8.2.6, with updated signed APK and installer artifacts.

---v8.1.5

## What's New

- The Windows installer now launches Muzik automatically after a successful install — through the logged-in user's shell, so the app never starts with the installer's admin rights
- Clear per-platform install buttons in the README: Android, Windows, macOS and Linux buttons download the latest build directly, with no redirects to other pages
- Every release now attaches unversioned download aliases (Muzik-windows-x64.msi, Muzik-macos-arm64.dmg, muzik-linux-amd64.deb, ...) so install links never break between versions

## Improvements

- The desktop app no longer dies silently on GPU driver crashes: repeated render-related JVM crash logs now automatically downgrade the rendering backend (Direct3D → OpenGL → software) for the next launch, and the choice is logged at startup
- Windows release builds again attach the Muzik Manager updater binary (muzik-installer-windows-x64-<version>.exe), which restores in-app desktop updates
- Windows installers and the manager binary are Authenticode-signed whenever a signing certificate is configured in CI, reducing SmartScreen warnings

---v8.1.1

## What's New

- Every in-app link now points at the one Muzik monorepo: the About screen repository and license links, the Discord profile button and the AI service referers

## Improvements

- Every release now publishes a SHA256SUMS file so any download can be verified with one command
- The desktop packaging recipes (WinGet, Homebrew, Nix) now match the real release assets: the MSI, the Apple Silicon DMG and the portable JAR

---v8.1.0

## What's New

- One Muzik repo: desktop now lives alongside Android in MuzikGroup/Muzik, with one version line and one release for every platform
- Every release ships the Android APKs together with the Windows, macOS and Linux desktop installers
- About Muzik moved out of the settings page: it sits below the Together button on desktop and below the Settings button on phones

## Improvements

- Unified version bumping keeps Android and desktop perfectly in step
- Desktop in-app updater and issue links now point at the Muzik monorepo

---v8.0.1

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

---v8.0.0

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

---v7.9.9

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

---v7.9.8

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

---v7.9.7

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

---v7.9.6

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

---v7.9.5

## What's New

- Stability and performance improvements

## Improvements

- Under-the-hood refinements and fixes

# Changelog

---v7.9.4

## What's New

- Brand-new loading experience: every spinner is now the Muzik "M" logo travelling in a circular motion — on the player song/video buttons, menus, dialogs and every loading screen
- Seamless desktop install: the Windows installer now creates a Desktop shortcut and a Start Menu entry, and Linux packages register the app in the applications menu

## Improvements

- Version numbers stay single-digit on every component (7.9.9 rolls to 8.0.0, never 7.9.10)
- README badges and one-click APK links always track the latest GitHub release automatically

---v7.8.4

## What's New

- Universal device support: Muzik now ships with all CPU architectures bundled (arm64-v8a, armeabi-v7a, x86, x86_64), so it installs and runs on every Android device — phones, tablets, foldables, ChromeOS laptops, and emulators
- In-app support button now points to Buy Me a Soda
- Sponsor button added to GitHub — support the project in one click

## Improvements

- Automated version bumping: every push to main increments the build version by 0.0.1 and publishes a fresh release automatically
- One-click APK installation directly from the README

---v1.0.2

## What's New

- Updated app screenshots in the repository README and Play Store listing

## Improvements

- Screenshot filenames now match their content (Home, Library, Listen Together, Search, Player)

---v1.0.1

## What's New

- Spotify-style green gradient ring around the mini player, and the previous / play-pause / next buttons
- Screenshots displayed under the Features section in the repository README

## Improvements

- The download link now points at the release artifact produced by the release pipeline, so the latest APK is always one click away
- Lifetime download count is tracked across all releases and shown on the website

---v1.0.0

- Rebranded to Muzik
- Developed and maintained by Ignatius

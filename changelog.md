---v8.2.8

## What's New

- The sign-in screen is now a complete premium neomorphic login form: a squircle Muzik logo card, soft glowing circles and a ring, a big "Welcome" headline, raised input fields with leading icons and a glossy blue Login button with an arrow badge, styled after a mobile-first reference design
- Two working credential fields on the sign-in screen: a masked InnerTube-cookie field with a lock/unlock reveal toggle and an optional Visitor data field, both saved through the same validated token flow as Account settings
- A dark-mode toggle in the top-right corner of the sign-in screen flips the whole app between light and dark themes instantly
- "Remember me" on the sign-in screen controls whether your stored credentials are pre-filled next time, and "How do I get a token?" opens a built-in guide covering both the Google and token flows
- The "Or continue with" row now carries real quick actions: a Google "G" tile that starts the WebView sign-in and a token tile that opens the full template editor
- The sign-in screen ships in both light and dark themes that follow the app's dark-mode setting, not just the system theme

## Improvements

- An invalid token now shows an inline error under the Login button (it must contain a SAPISID cookie) instead of failing silently, with pointers to Google sign-in or the template editor
- Sign-in no longer opens a bare Google page: the Google login WebView sits under its own title bar with a live progress bar, and its backdrop matches your theme so slow networks never flash a blank white screen
- "Use an access token" now lives directly on the sign-in screen with the same validation as Account settings, so advanced token login is one tap away
- Fixed the login title bar overlapping the top of the Google login page on some screens

---v8.2.6

## What's New

- A fully redesigned sign-in screen: a soft neomorphic welcome experience with a squircle Muzik logo card, glowing blue accents, a big "Welcome" headline and a glossy "Sign in with Google" button, styled after a premium mobile-first login design
- The sign-in screen ships in both light and dark themes that follow the app's dark-mode setting, not just the system theme

## Improvements

- Sign-in no longer opens a bare Google page: the Google login WebView sits under its own title bar with a live progress bar, and its backdrop matches your theme so slow networks never flash a blank white screen
- "Use an access token" now lives directly on the sign-in screen with the same validation as Account settings, so advanced token login is one tap away
- Fixed the login title bar overlapping the top of the Google login page on some screens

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

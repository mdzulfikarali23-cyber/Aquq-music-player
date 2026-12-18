# Aqua Music Player (Android)

Aqua + Purple offline Android music player project, version 1.3 build setup.

## Source
The complete Android Studio source project is included in `AquaMusicPlayer-Android-Source-v1.3-GitHub-APK-Build.zip`. Download and extract it, then open the `AquaMusicPlayer` folder in Android Studio.

## Features
- Local music library scan and playback
- Background playback and lock-screen/media notification controls
- Search, favorites and personal playlist
- Album artwork where available
- Equalizer and Bass Boost where supported by the device
- Aqua + Purple theme

## APK build
The ZIP includes a GitHub Actions workflow. To build using GitHub Actions, extract the project contents into the repository root (so `settings.gradle` and `app/` are at the root), then run the **Build Android APK** workflow from the Actions tab.

**Note:** This source has not yet been compiled or device-tested here.

Build pipeline update: corrected the HomeScreen callback wiring for the v1.2 APK workflow.

Build trigger refresh.


Launcher icon: the v1.2 GitHub Actions build now generates an adaptive Aqua/Purple launcher icon and assigns it in AndroidManifest.xml.

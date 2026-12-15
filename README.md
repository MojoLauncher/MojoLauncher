<div align="center">
  <img src="branding/orbit-icon.png" width="128" alt="Orbit Launcher icon">
  <h1>Orbit Launcher</h1>
  <p>A Minecraft: Java Edition launcher for Android.</p>
  <p><a href="https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/tag/nightly-orbit">Nightly builds</a> · <a href="https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/issues">Report an issue</a> · <a href="https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases">Releases</a></p>
</div>

## About

Orbit Launcher is an Android launcher for Minecraft: Java Edition, built on MojoLauncher and its PojavLauncher heritage. You need your own Minecraft account and a compatible device. Game, renderer, and mod compatibility varies by device and version.

## Features

- Landscape launcher with profiles, settings, and tools.
- Minecraft profile management and support for popular mod loaders.
- Search Modrinth for mods, resource packs, and shaders with project icons and an optional Minecraft version filter, and install a version into the selected profile. The installer shows reported mod dependencies. Check the Minecraft version, loader, and required dependencies before installing; dependencies are not installed automatically.
- Browse and import modpacks using the launcher's existing modpack tools.
- View, enable, disable, and delete installed mod files in the selected profile; view and delete downloaded resource and shader packs.
- Custom controls, Java installer, game-directory access, and log sharing.
- Home-screen wallpapers support muted looping video (including device-supported MP4), GIF, and device-supported still images; animated WebP requires Android 9 or later. Use Tools → Launcher wallpaper. Playback and codecs depend on the device. Low-end mode loads smaller download thumbnails. The Video settings tab adjusts home panel opacity, and Controls adjusts the in-game settings handle size. Drag the FPS counter to reposition it.
- An optional high-refresh-rate request for the game window on Android 6 and later. Android and the device decide whether to honor it; the option does not raise the game FPS limit.

These changes are under development and need testing on Android devices. Downloads require an internet connection; CurseForge support requires an API key at build time.

On supported Android file managers, the launcher’s document-provider entry is named **Orbit Launcher**. Existing files stay in their current storage location; Android may still show the application ID in the physical `Android/data` path.

## Stable release

[Orbit Launcher 1.0.0](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/tag/orbit-v1.0.0) is published after the scheduled release time. The APKs retain the existing debug signing key and debug application ID for compatibility; they are **not production-signed**. Back up game data before installing, and do not uninstall an existing app to resolve a signing mismatch.

## Test builds

Download the latest **[nightly test build](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/tag/nightly-orbit)**:

- [Full APK](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/download/nightly-orbit/Orbit-Launcher-1.0.0-nightly-full.apk) — includes the bundled runtime.
- [APK without runtime](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/download/nightly-orbit/Orbit-Launcher-1.0.0-nightly-noruntime.apk) — requires a separately installed runtime.

Each successful branch push updates the nightly pre-release; the release notes identify the commit and branch used. If a newer push arrives while a build is running, the older build is cancelled. The nightly tag itself stays at the first build; use the commit in the release notes to identify the APKs. Failed builds leave the previous nightly available. These are debug-signed test builds, not stable releases; they may not update an app signed with a different key. Back up your game data before testing. GitHub Actions artifacts are also available on the [build page](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/actions/workflows/android.yml).

## Building

Install JDK 17, Android SDK 36 and the Android NDK required by the Gradle configuration. Clone with submodules, then run:

```sh
git submodule update --init --recursive
./gradlew :app_mojo:assembleFullDebug
```

The APK is generated under `app_mojo/build/outputs/apk/full/debug/`. On Windows use `gradlew.bat`; native sources also require the platform-specific setup described by the project build configuration.

## Credits and license

This codebase is based on [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher), which builds on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher). The launcher icon comes from the linked [reference repository](https://github.com/kushaladhikari982648-lgtm/issues). Thank you to all upstream contributors and the authors of the included components. See [LICENSE](LICENSE) and the notices in `app_mojo/src/main/assets/licenses` for license information.

### Experimental renderer plugins

Installed FCL/Zalith renderer APKs (legacy metadata or renderer-v2 descriptors with default environment options) with extracted native libraries may appear in the renderer list in Video settings and profile settings. Restart the settings screen after installing a plugin, then select it. Plugin code runs with the launcher's permissions: **only install plugins you trust**. Android package visibility is needed to discover plugins with arbitrary package names. This adapter is experimental and has not been verified with a real FCL plugin or physical GPU; not all EGL/GL arrangements, ABIs, or dependencies are supported. The official MobileGlues release page is linked in Video settings. GL4ES (GLES) and OpenLTW are packaged in the nightly build. Freedreno requires a compatible Adreno GPU and a Mesa renderer library; the built-in Mesa artifact is currently optional and may not be included, while an installed `git.mojo.mesa` plugin can provide external Freedreno. Separate GL and EGL plugin libraries use a procedure-lookup adapter for the GLFW and SDL EGL paths, intended for wrappers such as Krypton. This is not a guarantee that every renderer, plugin build, GPU or Minecraft version will work. Install the desired renderer APK separately; this does not download or bundle all renderer plugins. If a plugin fails to load, the game stops rather than silently pretending it is using it.

### In-game overlay and memory

Drag the existing game-menu button to reposition it. Its menu provides quick settings and an FPS toggle. The counter measures successful GLFW and SDL EGL frame submissions on either rendering surface, not display refresh; Vulkan or other non-EGL paths may not report FPS. The RAM default for a new setting follows a conservative device-memory table; existing allocations are preserved and a warning is shown when the chosen heap leaves little currently available memory.

### Investigating low or unstable FPS

The FPS overlay counts submitted EGL frames (GLFW and SDL) and cannot improve FPS or measure physical presentation. If it says unavailable, the selected renderer may use another path. Compare the same profile and world with the counter off and on. Try a lower **Video → Resolution scaler**, reduce Minecraft render distance and disable shaders while testing. High-refresh requests and sustained performance are device-dependent and are not guaranteed boosts. Keep the renderer, mods, RAM, and game FPS limit the same when comparing versions. If the issue persists, include the device/GPU, Minecraft version, renderer, resolution percentage, surface setting, allocated RAM, mods and launcher log.

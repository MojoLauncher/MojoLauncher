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

[Orbit Launcher 1.0.2](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/tag/orbit-v1.0.2) is the current release. Its replacement APKs include built-in RustGL; the release notes identify their source commit, while the original 1.0.2 tag remains unchanged. The APKs retain the existing debug signing key and debug application ID for compatibility; they are **not production-signed**. Back up game data before installing, and do not uninstall an existing app to resolve a signing mismatch.

## Test builds

Download the latest **[nightly test build](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/tag/nightly-orbit)**:

- [Full APK](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/download/nightly-orbit/Orbit-Launcher-nightly-full.apk) — includes the bundled runtime.
- [APK without runtime](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases/download/nightly-orbit/Orbit-Launcher-nightly-noruntime.apk) — requires a separately installed runtime.

Successful pushes to this development branch update the nightly only if the build includes the latest stable release's actual APK source commit. The release notes identify the tested commit and stable baseline. If a newer push arrives while a build is running, the older build is cancelled. Old generated nightly APKs are removed after the new ones are uploaded so there is only one current full and one no-runtime download. The nightly tag itself stays at the first build; use the commit in the release notes to identify the APKs. Failed builds leave the previous nightly available. These are debug-signed test builds, not stable releases; they may not update an app signed with a different key. Back up your game data before testing. GitHub Actions artifacts are also available on the [build page](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/actions/workflows/android.yml).

## Building

Install JDK 17, Android SDK 36 and the Android NDK required by the Gradle configuration. Clone with submodules, then run:

```sh
git submodule update --init --recursive
./gradlew :app_mojo:assembleFullDebug
```

The APK is generated under `app_mojo/build/outputs/apk/full/debug/`. On Windows use `gradlew.bat`; native sources also require the platform-specific setup described by the project build configuration.

## Credits and license

This codebase is based on [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher), which builds on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher). The launcher icon comes from the linked [reference repository](https://github.com/kushaladhikari982648-lgtm/issues). Thank you to all upstream contributors and the authors of the included components. See [LICENSE](LICENSE) and the notices in `app_mojo/src/main/assets/licenses` for license information.

### Built-in experimental renderers

MobileGlues is built into the nightly for supported upstream ABIs; it needs GLES 3 or newer and is intended for Minecraft 1.17 and newer. It has not been verified on real Android GPUs here. Proton has been removed. If a profile still has Proton selected, choose another renderer in that profile; settings and worlds are retained. Rust gl [experimental] is built into the 1.0.2 re-release and nightly for arm64-v8a, armeabi-v7a, x86 and x86_64; select it in Video or a profile without installing a plugin. It uses GLES 3 and has not been tested on a physical device; gameplay and performance are not guaranteed. Orbit prepares RustGL through MojoExec and routes SDL, GLFW and LWJGL GL lookups through that same prepared library; while selected, SDL library overrides do not replace it. The separately installed RustGL plugin, if present, remains a distinct entry. RustGL's upstream notice says the renderer is used with its author's permission but does not grant a general public license; see the bundled notices. Installed Zalith/FCL renderer APKs with supported legacy metadata or V2 descriptors appear in Video and profile renderer lists. Select the installed plugin, then restart the game. V2 uses declared defaults; its per-plugin configuration UI, version constraints, local ZIP imports and every native layout are not yet equivalent to Zalith. Only extracted libraries for the launcher's ABI can currently be used. Plugins execute native code with launcher permissions: install only APKs you trust. External Mesa/ANGLE-specific plugin loading remains disabled. Other non-renderer native plugins retain their existing behavior. Bundled Mesa/Freedreno still depends on a compatible Mesa artifact, which may be absent from the build.

The renderer versions and unavailable updates are documented in [the renderer audit](docs/renderer-versions.md). The build fetches pinned upstream renderer APKs with SHA-256 checks and extracts only native libraries. Before building locally run `python3 scripts/fetch-builtin-renderers.py`. Provenance, license notices and corresponding-source links are in `app_mojo/src/main/assets/licenses/orbit-renderers/README.txt`.

### In-game overlay and memory

Drag the existing game-menu button to reposition it. Its menu provides quick settings and an FPS toggle. The counter measures successful GLFW and SDL EGL frame submissions on either rendering surface, not display refresh; Vulkan or other non-EGL paths may not report FPS. The RAM default for a new setting follows a conservative device-memory table; existing allocations are preserved and a warning is shown when the chosen heap leaves little currently available memory.

### Investigating low or unstable FPS

The FPS overlay counts submitted EGL frames (GLFW and SDL) and cannot improve FPS or measure physical presentation. If it says unavailable, the selected renderer may use another path. Compare the same profile and world with the counter off and on. Try a lower **Video → Resolution scaler**, reduce Minecraft render distance and disable shaders while testing. High-refresh requests and sustained performance are device-dependent and are not guaranteed boosts. Keep the renderer, mods, RAM, and game FPS limit the same when comparing versions. If the issue persists, include the device/GPU, Minecraft version, renderer, resolution percentage, surface setting, allocated RAM, mods and launcher log.

### Mouse controls

Controls settings include optional physical-mouse mode and PNG cursor images with editable hotspots for Default, Hand, Text, Crosshair and Up/Down. Choose the active image manually in **Virtual pointer shape**; the current GLFW backend does not yet report standard shape changes, so automatic switching is not supported. The game must be restarted to apply cursor images. Physical-mouse mode uses the Android pointer in menus when a non-virtual mouse is connected and returns to relative capture when the game grabs the mouse; device behavior has not been verified on hardware.

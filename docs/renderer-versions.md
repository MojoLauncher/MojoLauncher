# Renderer update audit

Checked the renderer sources used by Orbit for this change. A newer version is
not assumed compatible simply because it exists upstream; APK contents and real
GPU behavior require separate verification.

- **Rust gl [experimental]**: official RustGL `v0.3.0-gurkha.17`, commit
  `89ce37a1d61ad466e4d1db026da1ae4e037c70bb`, already bundled. This was the
  latest non-prerelease published on the RustGL release page when checked.
- **MobileGlues**: official release `V2.0.1.1`, already bundled and the latest
  non-prerelease on its release page when checked. Each ABI is subject to the
  upstream APK contents.
- **LTW**: pinned to successful `MojoLauncher/LTW` `master` Android workflow
  run `51320194280`, source commit `ec0e899247bf79e93159c9e63e01cad2a54449d4`,
  replacing run `47639049501`. This update changes EGL entry points, context
  handling and swap-buffer dispatch; upstream describes some changes as untested.
  GitHub Actions verifies APK packaging, but real-device compatibility has not
  been tested. Retain another renderer as a fallback.
- **GL4ES**: the four bundled `libgl4es_114.so` files are byte-identical to
  `MojoLauncher/MojoLauncher` branch `v3_openjdk` at commit
  `39baabb80d1c57ef0a45caec62a09c1292e0da16`. An upstream GL4ES v1.1.6 tag
  exists, but no corresponding launcher-compatible Android binaries and build
  provenance were verified for Orbit; the existing Mojo-compatible binaries
  were retained instead of swapping in untested builds.
- **Mesa/Zink/Freedreno**: the configured `MojoLauncher/mesa-unified2` source
  was unavailable when checked, and its Actions token is not configured in CI.
  The optional Mesa download can therefore be absent. No update or working
  renderer claim can be made for these until a compatible artifact is available.
- **Installed external plugins**: managed independently by their publishers and
  users; Orbit does not silently download or replace their APKs.

Pinned APK SHA-256 values, source links and notices are in
`app_mojo/src/main/assets/licenses/orbit-renderers/README.txt`. None of these
checks establishes device compatibility, correct rendering or FPS improvements.

# Architecture

MineQuest is not a single program — it is a stack of components that together run modern
Minecraft: Java Edition in VR on a standalone Android headset (Meta Quest). This document
explains how the pieces fit and where MineQuest's changes live.

## The stack, top to bottom

### 1. Unity XR wrapper — `QCXR-XR-Wrapper` (LGPL-3.0)
The Android app shell. It owns the **OpenXR session** (the VR context on the Quest), handles
focus/lifecycle, and hosts the launcher UI. MineQuest adds `MineQuestMenuFix.cs` here (a menu
fix) and small OpenXR/project-setting tweaks.

### 2. Launcher / runtime — `Pojlib` (GPL-3.0) + `PojavLauncher` renderer
Pojlib is the brain: it authenticates the user's Microsoft/Mojang account, downloads the
requested **Minecraft version** and **Fabric loader**, manages per-version "instances" and
their mods, and launches the JVM via the PojavLauncher light thin-wrapper renderer
(GL/Vulkan translation for Android).

**MineQuest's key changes are here** (branch `QuestCraft-6.0.1`, just **3 Java files** + bundled
resources):
- **Self-contained config (the `bundled:` scheme).** Upstream Pojlib fetches its version and
  mod lists over the network (`raw.githubusercontent.com/.../supportedVersions.json`,
  `mods.json`, `devmods.json`). MineQuest repoints those three URLs to a new `bundled:` scheme
  and ships the lists **inside the APK**:
  - `APIHandler.java` → `SUPPORTED_VERSIONS = "bundled:supportedVersions.json"`.
  - `InstanceHandler.java` → `MODS = "bundled:mods.json"`, `DEV_MODS = "bundled:devmods.json"`.
  - `util/download/DownloadUtils.java` → `downloadFile()` recognises a `bundled:` prefix and
    reads the resource from the app classpath (`getClassLoader().getResourceAsStream(...)`)
    instead of hitting the network.
  - The lists themselves live in `src/main/resources/` (`supportedVersions.json`, `mods.json`,
    `devmods.json`) and are packaged into the APK at its root.
- **Bundled custom Vivecraft jars.** The 26.2 / 26.1.2 Vivecraft VR builds carry our fixes and
  have no public download host, so in `mods.json` their `download_link` is also a `bundled:`
  URL (`bundled:pojlib/coremods/vivecraft-26.x-VR.jar`), resolved by the same handler from
  `src/main/resources/pojlib/coremods/`. Every other version (1.19–1.21.x) still downloads its
  Vivecraft from the public QuestCraft GitHub releases as before.
- **New-version support is config-only.** Adding 26.2 / 26.1.2 required **no** Java changes to
  version/instance handling — the QuestCraft 6.0.1 code is generic and driven entirely by
  `supportedVersions.json` + `mods.json`. `updateMods()` (unchanged upstream) downloads any
  missing mod for an instance and never deletes extra jars, which is why you can drop your own
  mods in — see `docs/MODS.md`.
- **Two JREs, selected per version.** MineQuest ships **Java 25** (bundled as `JRE-25.zip`,
  extracted to `filesDir/runtimes/JRE-25`) for Minecraft **26.x**, which does not run on Java 22,
  and keeps upstream's **Java 22** (downloaded once from QuestCraft's public
  `android-openjdk-build-multiarch` release to `filesDir/runtimes/JRE`) for 1.19–1.21.
  `util/JREUtils.java`'s `runtimeNameFor()` parses the instance's MC major version and picks the
  runtime; `install/Installer.java` extracts the bundled zip or downloads Java 22 accordingly.
- **Fixed Sodium for 26.x.** Stock Sodium 0.9.x compiles its terrain shaders as `#version 330
  core`, which MobileGlues/Adreno rejects on Quest (black terrain). MineQuest bundles
  `sodium-26.2-fixed.jar` / `sodium-26.1.2-fixed.jar` whose shaders are converted to
  `#version 320 es`. The 26.1.2 jar (Sodium 0.9.1) also gets a one-method `GlProgram.bindUniform`
  bytecode patch so it tolerates the shader's now-absent `u_SectionTimeInfo` uniform instead of
  crashing on world entry (Sodium 0.9.2 in 26.2 already tolerates it). Sodium version pins for
  1.21.11/1.21.1 were also corrected so Fabric mod resolution succeeds (see
  `docs/CHANGES-vs-upstream.md`).

### 3. VR mod — `Vivecraft` (LGPL-3.0)
Runs inside Minecraft (as a Fabric mod) and provides roomscale VR: stereo rendering through
OpenXR, motion controllers, and VR UI. On the standalone Quest, Vivecraft uses **OpenXR**
directly.

**MineQuest's key changes are here:**
- **Right-eye / swapchain fix** — `DeviceCompat.java` (and, on 26.2's split-render pipeline,
  `OpenXRStereoRenderer.java`). On the newer Vivecraft builds used for 26.x, the right eye
  rendered black due to OpenXR swapchain handling; these patches fix it.
- **Handheld-camera crash fix** — `MCOpenXR.java`. Grabbing the screenshot camera crashed with
  an `ArrayIndexOutOfBoundsException` (empty binding list on an unbound keybind); bounds-checked.
- **Quit-to-menu hang fix** — `HapticScheduler.java`. The controller-haptics executor used
  non-daemon threads and was never shut down, so quitting the game hung on a black screen for
  ~60 s until Minecraft's shutdown watchdog force-killed the JVM. Now a daemon thread factory is
  used, so the app returns to the launcher menu immediately.
- **Controller bindings** — `XRBinding.java`. On these Vivecraft builds (26.1.2 = 1.3.8,
  26.2 = 1.3.15), the Quest button layout is **hardcoded** in `XRBinding.quest2Bindings()` (the
  JSON action manifest is disabled on the OpenXR/standalone path). We edited it so 26.x controls
  match the layout
  users already know from the 1.21.x builds. See `docs/CONTROLS.md`.

### 4. Minecraft: Java Edition (proprietary — NOT included)
Downloaded at runtime by Pojlib using the user's own account. MineQuest never bundles or
redistributes it.

## Data flow at launch

```
User taps Play in the Unity wrapper
      │
      ▼
Pojlib picks the instance → selects the JRE (bundled Java 25 for 26.x, else downloaded Java 22)
      │
      ├─ ensures Minecraft <version> + Fabric are downloaded (user's account)
      ├─ ensures the instance's mods/ are present (updateMods)
      │
      ▼
JVM starts (PojavLauncher renderer) → Fabric loads mods (incl. Vivecraft)
      │
      ▼
Vivecraft opens the OpenXR VR session → stereo render + motion controls
```

## Where the config lives

- **In-repo (source of truth):** `config/mods.json`, `config/supportedVersions.json`,
  `config/devmods.json`. These are copied into Pojlib's Java resources at
  `src/main/resources/` and packaged into the APK at its **root** (so `bundled:` /
  `getResourceAsStream` can find them, e.g. `bundled:supportedVersions.json`).
- **On device (per instance):** `/sdcard/Android/data/<app-package>/files/instances/<version>/`
  with a `mods/` subfolder that Fabric scans on launch.

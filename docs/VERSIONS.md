# Supported versions & mod stacks

MineQuest supports 13 Minecraft: Java Edition versions. Each has its own curated, VR-friendly
mod list in [`../config/mods.json`](../config/mods.json). The list of exposed versions is in
[`../config/supportedVersions.json`](../config/supportedVersions.json).

## Java runtime

MineQuest ships **two** Java runtimes and picks one per version automatically
(`util/JREUtils.java` → `runtimeNameFor`):

- **Java 25** — for Minecraft **26.x** (which does not run on Java 22). Bundled inside the APK as
  `JRE-25.zip` and extracted to `filesDir/runtimes/JRE-25` on first launch of a 26.x instance.
  No download required.
- **Java 22** — for all 1.19–1.21 versions. Downloaded on first launch (aarch64-Android OpenJDK
  from QuestCraft's public `android-openjdk-build-multiarch` "latest" release) to
  `filesDir/runtimes/JRE`, as in upstream.

| Version | Notes |
|---|---|
| **26.2** | Newest. Java 25; **fixed Sodium** (GLSL ES 320 shader) for terrain; camera-crash, quit-hang and controls fixes all apply. |
| **26.1.2** | Java 25; **fixed Sodium** (same shader fix as 26.2, **plus a `GlProgram` bytecode patch** so Sodium 0.9.1 doesn't crash on world entry when the section-time uniform is absent); controls patched to match 1.21.x. |
| 1.21.11 | Reference build for controls. **Sodium pinned to 0.8.13** to satisfy Sodium-Extra/Reese's. |
| 1.21.10 | |
| 1.21.8 | |
| 1.21.5 | |
| 1.21.4 | |
| 1.21.1 | **Sodium pinned to 0.8.12** to satisfy Sodium-Extra/Reese's. |
| 1.20.6 | |
| 1.20.4 | |
| 1.20.1 | Widely-used stable baseline. |
| 1.19.4 | |
| 1.19.2 | |

## Mod stacks (high level)

Every version ships **Vivecraft** (VR) + **Fabric API** plus a performance/QoL set. Typical
included mods: Sodium, Lithium, Sodium Extra, Reese's Sodium Options, Dynamic FPS, Jade,
AppleSkin, Mod Menu, Cloth Config, Controlling, Mouse Tweaks, Sound Physics Remastered,
Visuality, Falling Leaves, Continuity, plus version-specific optimizers (ModernFix, Ferrite
Core, Krypton, EntityCulling, ImmediatelyFast, BadOptimizations, Indium/Noisium, Simple Voice
Chat, Xaero's Minimap & World Map, etc.).

- The **26.1.2 / 26.2** stacks are intentionally leaner while the newest ecosystem catches up.
- **Xaero's Minimap/World Map** were removed from 26.1.2 because they crashed Vivecraft's VR
  framebuffer on that build — a good example of the VR-compatibility caveat in
  [MODS.md](MODS.md).

For the authoritative, exact per-version list (with download URLs and pinned mod versions),
read [`../config/mods.json`](../config/mods.json).

## How versions/mods are configured

- `config/supportedVersions.json` — which versions appear in the launcher.
- `config/mods.json` — per version: `coreMods` (always installed, e.g. Vivecraft, Fabric API)
  and `defaultMods` (the QoL/perf set). Each entry has a `slug`, `version`, and
  `download_link`. Mods are **downloaded at runtime**; jars are never stored in this repo.
- `config/devmods.json` — a development/extended list.

These files live in Pojlib's Java resources at `src/main/resources/` (packaged at the APK root)
and are read through the `bundled:` URL scheme in `util/download/DownloadUtils.java`.

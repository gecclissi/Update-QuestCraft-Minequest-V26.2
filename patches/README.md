# Patches — our exact source changes

These `.patch` files are the **authoritative** record of every tracked change MineQuest makes
to the upstream projects. Applied on top of the pinned upstream commits below, they reproduce
MineQuest's source exactly. New files we authored (that git had not tracked yet) are **not**
in these diffs — they are provided verbatim under [`../src-modified/`](../src-modified/).

## Pinned upstream commits (apply patches on top of these)

| Project | Upstream repo | Branch | Base commit |
|---|---|---|---|
| Pojlib | `QuestCraftPlusPlus/Pojlib` | `QuestCraft-6.0.1` | `0e22a02a43e6705cbefa56ca00951db774ff116a` |
| Vivecraft (26.1.2) | `Vivecraft/VivecraftMod` | (detached) | `97d9c1080f9d994c86ca82c956638c67d845f317` |
| Vivecraft (26.2) | `Vivecraft/VivecraftMod` | (detached, 26.2 branch) | `13eafae17a987521cc270e81cd774a4746ad9299` |
| QCXR-XR-Wrapper | `QuestCraftPlusPlus/QCXR-XR-Wrapper` | `master` | `5aeb178085f36e3f4db70a548330d05f34bdf897` |
| QuestCraft (launcher) | `QuestCraftPlusPlus/QuestCraft` | `main` | `70a21e9bd3aa08a22c1a4e748619058898de2817` (unmodified) |

> **Two Vivecraft builds.** MineQuest ships MC **26.1.2** and **26.2**, each built from a
> different upstream Vivecraft commit (26.2 is a newer branch with a rewritten split-render /
> swapchain pipeline). Their changes overlap but are not identical, so there is **one patch per
> build**. The 26.2 build additionally modifies `OpenXRStereoRenderer.java` (the right-eye /
> swapchain fix); on 26.1.2 that fix lives entirely in `DeviceCompat.java`.

## What each patch contains

- **`pojlib.patch`** — the 5 modified Java files: `APIHandler.java`, `InstanceHandler.java`
  (config/mod-list sources repointed to `bundled:`), `util/download/DownloadUtils.java`
  (the `bundled:` scheme), `util/JREUtils.java` (`runtimeNameFor` → picks Java 25 for MC 26.x,
  else Java 22), and `install/Installer.java` (`installJVM` overload that extracts the bundled
  `JRE-25.zip`). New files (not in the diff) are the bundled resources under
  `src/main/resources/` — the config lists live in [`../config/`](../config/) and readable
  copies are under [`../src-modified/pojlib/`](../src-modified/pojlib/); the large Vivecraft and
  fixed-Sodium jars (`src/main/resources/pojlib/coremods/*.jar`) and the bundled `JRE-25.zip`
  are described in [`../release-assets/`](../release-assets/) and `docs/BUILDING.md` (the
  Sodium jars ship there; the JRE zip is a stock OpenJDK 25 build — see BUILDING.md for origin).
- **`vivecraft-26.1.2.patch`** — `DeviceCompat.java`, `MCOpenXR.java`, `XRBinding.java`,
  `build.gradle`, `gradle.properties` (apply on base `97d9c108`).
- **`vivecraft-26.2.patch`** — `DeviceCompat.java`, `MCOpenXR.java`, `OpenXRStereoRenderer.java`,
  `XRBinding.java`, `build.gradle`, `gradle.properties` (apply on base `13eafae`).
- **`qcxr-xr-wrapper.patch`** — Unity/OpenXR project settings. New file
  `MineQuestMenuFix.cs` is under `../src-modified/qcxr-xr-wrapper/`.

## How to apply

```bash
# Pojlib
git clone https://github.com/QuestCraftPlusPlus/Pojlib
cd Pojlib && git checkout QuestCraft-6.0.1
git checkout 0e22a02a43e6705cbefa56ca00951db774ff116a
git apply /path/to/patches/pojlib.patch
# then add the new bundled resources under src/main/resources/ from src-modified/pojlib/,
# config/ and release-assets/ (see docs/CHANGES-vs-upstream.md and docs/BUILDING.md)

# Vivecraft — 26.1.2 build
git clone https://github.com/Vivecraft/VivecraftMod
cd VivecraftMod && git checkout 97d9c1080f9d994c86ca82c956638c67d845f317
git apply /path/to/patches/vivecraft-26.1.2.patch

# Vivecraft — 26.2 build (separate checkout; newer split-render branch)
git clone https://github.com/Vivecraft/VivecraftMod
cd VivecraftMod && git checkout 13eafae17a987521cc270e81cd774a4746ad9299
git apply /path/to/patches/vivecraft-26.2.patch

# QCXR-XR-Wrapper
git clone https://github.com/QuestCraftPlusPlus/QCXR-XR-Wrapper
cd QCXR-XR-Wrapper && git checkout 5aeb178085f36e3f4db70a548330d05f34bdf897
git apply /path/to/patches/qcxr-xr-wrapper.patch
# then add Assets/Scripts/MineQuestMenuFix.cs from src-modified/qcxr-xr-wrapper/
```

> If a patch does not apply cleanly (upstream moved), use it as a reference and re-apply the
> changes by hand — the readable copies in `../src-modified/` show the full resulting files.
> `docs/CHANGES-vs-upstream.md` explains the intent of every change.

# src-modified — readable copies of everything we changed

This folder contains **full, readable copies** of every file MineQuest authored or modified,
so you can read the actual code without applying patches. The **authoritative** diffs (for
reproducible builds) are in [`../patches/`](../patches/). Where these copies and the patches
disagree (e.g. a scrubbed local path), the patches are authoritative except where noted.

```
src-modified/
├── pojlib/                                  (upstream: QuestCraftPlusPlus/Pojlib @ QuestCraft-6.0.1)
│   └── src/main/
│       ├── java/pojlib/
│       │   ├── APIHandler.java              ← SUPPORTED_VERSIONS → bundled:supportedVersions.json
│       │   ├── InstanceHandler.java         ← MODS/DEV_MODS → bundled:{mods,devmods}.json
│       │   ├── install/Installer.java       ← JRE-25 for 26.x + SDL3 bridge on the classpath (26.3+)
│       │   ├── util/JREUtils.java           ← picks JRE-25 for MC ≥ 26
│       │   └── util/download/DownloadUtils.java ← NEW bundled: URL scheme (getResourceAsStream)
│       └── resources/                       ← bundled payload, packaged at the APK root
│           ├── supportedVersions.json
│           ├── mods.json
│           ├── devmods.json
│           └── pojlib/coremods/             ← the two custom Vivecraft jars go here at build time
├── vivecraft/                               (upstream: Vivecraft/VivecraftMod)
│   ├── 26.1.2/                              ← built on base 97d9c108
│   │   ├── DeviceCompat.java                ← OpenXR right-eye / swapchain fix
│   │   ├── HapticScheduler.java             ← daemon haptics thread (fixes quit hang)
│   │   ├── MCOpenXR.java                    ← handheld-camera crash fix
│   │   └── XRBinding.java                   ← Quest controller bindings (hardcoded on 1.3.8)
│   ├── 26.4/                                ← the 26.3 port merged with upstream Multiloader-26.4
│   │   │                                      (patch base 2c259da8); same 5 files, one jar for 26.4.x
│   │   └── …
│   ├── 26.3/                                ← openxr branch (13eafae) + MineQuest fixes, merged with
│   │   │                                      upstream Multiloader-26.3 (patch base: tag 26.3-1.3.19)
│   │   ├── DeviceCompat.java               ← + PC OpenXR binding now reads native handles via SDL3
│   │   ├── HapticScheduler.java
│   │   ├── MCOpenXR.java
│   │   ├── OpenXRStereoRenderer.java       ← + 26.3 RenderPass API (setUniform)
│   │   └── XRBinding.java
│   └── 26.2/                                ← built on base 13eafae (newer split-render branch)
│       ├── DeviceCompat.java               ← OpenXR right-eye / swapchain fix
│       ├── HapticScheduler.java            ← daemon haptics thread (fixes quit hang)
│       ├── MCOpenXR.java                   ← handheld-camera crash fix
│       ├── OpenXRStereoRenderer.java       ← right-eye fix for 26.2 split-render pipeline
│       └── XRBinding.java                   ← Quest controller bindings
└── qcxr-xr-wrapper/                         (upstream: QuestCraftPlusPlus/QCXR-XR-Wrapper)
    └── MineQuestMenuFix.cs                  ← NEW: Unity/OpenXR menu fix
```

## Notes

- **`pojlib/`**: only three Java files change from upstream `QuestCraft-6.0.1`, plus the new
  `src/main/resources/` payload. MineQuest does **not** bundle or modify the JRE and does **not**
  add a `BundledConfig`/`Constants`/`JREUtils` change — new-version support is config-only. The
  two large Vivecraft jars that belong under `resources/pojlib/coremods/` are shipped in
  [`../release-assets/`](../release-assets/); copy them there before building.
- **`vivecraft/` paths**: in the upstream tree these live under
  `common/src/main/java/org/vivecraft/client_vr/provider/openxr/` (`DeviceCompat.java`,
  `MCOpenXR.java`, `OpenXRStereoRenderer.java`), `.../client_vr/provider/`
  (`HapticScheduler.java`), and `.../openxr/control/` (`XRBinding.java`).
  They are flattened per version here for readability; the `vivecraft-26.1.2.patch` /
  `vivecraft-26.2.patch` files preserve the correct paths. MineQuest ships two Vivecraft builds
  (26.1.2 and 26.2) from two upstream commits — see `../patches/README.md`.
- **`qcxr-xr-wrapper/MineQuestMenuFix.cs`**: goes to `Assets/Scripts/MineQuestMenuFix.cs`.

See [`../docs/CHANGES-vs-upstream.md`](../docs/CHANGES-vs-upstream.md) for the rationale
behind each change.

# Changes vs upstream

Every modification MineQuest makes, by component. Line counts are approximate (from
`git diff --stat` at the pinned commits in `patches/README.md`). Full diffs are in
`patches/`; readable copies are in `src-modified/`.

## Pojlib — `QuestCraftPlusPlus/Pojlib` @ `QuestCraft-6.0.1` (GPL-3.0)

MineQuest's Pojlib delta is **5 Java files** plus a bundled resource payload under
`src/main/resources/`. Three files repoint the config/mod-list sources (and the bundled jars)
to a new `bundled:` scheme; two files add a second JRE (Java 25) selected automatically for
Minecraft 26.x, which does not run on the stock Java 22. The bundled payload includes the config
lists, the custom Vivecraft jars, **fixed Sodium jars** for the 26.x line, and **`JRE-25.zip`**.

| File | ± | Purpose |
|---|---|---|
| `APIHandler.java` | ~1 | `SUPPORTED_VERSIONS` → `"bundled:supportedVersions.json"` (was a `raw.githubusercontent.com` URL). |
| `InstanceHandler.java` | ~2 | `MODS` → `"bundled:mods.json"`, `DEV_MODS` → `"bundled:devmods.json"` (were `raw.githubusercontent.com` URLs). |
| `util/download/DownloadUtils.java` | ~10 | New `bundled:` URL scheme in `downloadFile()`: a link of `bundled:<path>` is read from the app classpath via `getClassLoader().getResourceAsStream(...)` instead of over HTTP — used for the config lists, the custom Vivecraft 26.x jars, the fixed Sodium jars, and the bundled JRE (self-contained, no host). |
| `util/JREUtils.java` | ~44 | `runtimeNameFor(instance)` parses the MC major version and selects `runtimes/JRE-25` (Java 25) for major ≥ 26, else `runtimes/JRE` (Java 22). Minecraft 26.x requires Java 25 and crashes on Java 22. Also hardens runtime-directory resolution for the bundled Java 25 layout. |
| `install/Installer.java` | ~106 | `installJVM(activity, force, runtimeName)` overload: for `JRE-25` it extracts the bundled `bundled:JRE-25.zip`; otherwise it downloads Java 22 as before. Adds clean-install robustness — retries, full re-extraction when a prior runtime is partial/corrupt, and copying `libawt_xawt.so` into the runtime if the archive omits it. |
| `src/main/resources/supportedVersions.json` | **new** | Added `26.2`, `26.1.2`, and the standard version list. |
| `src/main/resources/mods.json`, `devmods.json` | **new** | Curated per-version mod stacks. The 26.x coreMod `download_link`s use `bundled:pojlib/coremods/...`; Sodium pins are corrected per version (see note below). Full copies in `config/`. |
| `src/main/resources/pojlib/coremods/vivecraft-26.2-VR.jar`, `vivecraft-26.1.2-VR.jar` | **new (binary)** | The two custom Vivecraft VR jars shipped inside the APK and resolved by the `bundled:` scheme. Large binaries — provided under `../release-assets/`. |
| `src/main/resources/pojlib/coremods/sodium-26.2-fixed.jar`, `sodium-26.1.2-fixed.jar` | **new (binary)** | Sodium 0.9.x with terrain shaders converted from `#version 330 core` to `#version 320 es` (add `precision highp` qualifiers, drop the texture-buffer `u_SectionTimeInfo` fade path in favour of `fadeFactor = 1.0`, add explicit `vec3()` casts). Stock Sodium 0.9.x forces a 330-core fallback that MobileGlues/Adreno rejects ("Unsupported or invalid OpenGL ES version"), giving black terrain. **`sodium-26.1.2-fixed.jar` additionally carries a `GlProgram.bindUniform` bytecode patch** (see note below). Provided under `../release-assets/`; regenerate with `release-assets/shader-patch-scripts/`. |
| `src/main/resources/JRE-25.zip` | **new (binary)** | Bundled OpenJDK 25 runtime (~48 MB in the APK) for MC 26.x, extracted on first launch of a 26.x instance. Not checked into `src-modified/` due to size — see `docs/BUILDING.md` for its origin. |

> **Sodium version pins (dependency-conflict fix).** The bundled Sodium-Extra 0.9.3 and Reese's
> Sodium Options 2.2.3 require a minimum Sodium per MC version; several entries shipped an older
> Sodium, so Fabric aborted with "Mod resolution failed" on a clean install. Corrected pins:
> **1.21.11 → Sodium 0.8.13**, **1.21.1 → Sodium 0.8.12**. All 13 versions are now verified
> conflict-free by `release-assets/shader-patch-scripts/audit_deps.py`.

> **26.1.2 `GlProgram` bytecode patch (world-entry crash fix).** The es320 shader conversion
> removes the `u_SectionTimeInfo` uniform (no usable texture-buffer path on Quest's
> MobileGlues/Adreno). Sodium **0.9.2** (26.2) tolerates the now-missing uniform and only logs a
> warning, but Sodium **0.9.1** (26.1.2) binds it through the strict `GlProgram.bindUniform(...)`,
> which throws `NullPointerException` when `glGetUniformLocation` returns -1 — crashing the render
> thread the instant a world loads. `sodium-26.1.2-fixed.jar` therefore also has a one-method ASM
> patch making `bindUniform` branchless (`return factory.apply(glGetUniformLocation(handle(),
> name))`); a missing uniform yields a GL location of -1 and every `glUniform*(-1, …)` is a
> guaranteed no-op per the OpenGL spec — matching 0.9.2's graceful degradation while leaving the
> validated shader unchanged. Reproduce with
> `release-assets/shader-patch-scripts/patch_glprogram_2612.py` (+ `GlProgramPatcher.java`).

## Vivecraft — `Vivecraft/VivecraftMod` (LGPL-3.0)

MineQuest ships **two** Vivecraft builds — one per modern MC version — from two upstream commits
(see `patches/README.md`). The changes overlap but differ per build; readable copies are split by
version under `src-modified/vivecraft/26.1.2/` and `src-modified/vivecraft/26.2/`.

| File | ± | Build(s) | Purpose |
|---|---|---|---|
| `.../openxr/DeviceCompat.java` | ~77 (26.1.2) / ~87 (26.2) | both | Fix black right-eye (OpenXR swapchain handling). |
| `.../openxr/OpenXRStereoRenderer.java` | ~191 | 26.2 only | Right-eye / swapchain fix for 26.2's rewritten split-render pipeline (on 26.1.2 the right-eye fix is contained in `DeviceCompat.java`). |
| `.../openxr/MCOpenXR.java` | ~4 | both | Fix crash (`ArrayIndexOutOfBoundsException`) when grabbing the handheld camera: `findActiveBindingControllerType()` called `.get(activeAction)` on the empty binding list of the unbound camera keybind. Now bounds-checks and returns `null`, so the caller falls back to the right hand. |
| `.../provider/HapticScheduler.java` | ~5 | both | Fix long black-screen hang when quitting the game. The controller-haptics `ScheduledExecutorService` used **non-daemon** threads and was never shut down, so it blocked JVM exit until Minecraft's shutdown watchdog force-killed it (~60 s). Now uses a **daemon** thread factory so the JVM (and the return to the launcher menu) exits immediately. |
| `.../openxr/control/XRBinding.java` | ~14 | both | Remap `quest2Bindings()` so 26.x controls (26.2 + 26.1.2) match the 1.21.x layout (see `docs/CONTROLS.md`). |
| `build.gradle`, `gradle.properties` | ~4 each | both | Build/publish tweaks (env-var driven; no secrets). |

> **Why edit Java and not JSON?** On these Vivecraft builds (26.1.2 = 1.3.8, 26.2 = 1.3.15) the
> OpenXR/standalone path loads **hardcoded** bindings from `XRBinding.java` — the JSON
> action-manifest loader is
> commented out. Editing `assets/.../oculus_defaults.json` has **no effect** on Quest; you
> must edit `XRBinding.java` and rebuild.

## QCXR-XR-Wrapper — `QuestCraftPlusPlus/QCXR-XR-Wrapper` (LGPL-3.0)

| File | ± | Purpose |
|---|---|---|
| `Assets/Scripts/MineQuestMenuFix.cs` | **new** | Menu fix (world-lock / UI). |
| `Assets/XR/Settings/OpenXR Package Settings.asset` | ~10 | OpenXR settings. |
| `ProjectSettings/ProjectSettings.asset` | ~10 | Project settings. |
| `ProjectSettings/.../codecoverage/Settings.json` | small | Tooling setting. |

## Unmodified upstream (used as-is)

- `QuestCraftPlusPlus/QuestCraft` (launcher) — no changes.
- `QuestCraftPlusPlus/Wrapper-IL2CPP` — no changes.
- PojavLauncher renderer — no changes.

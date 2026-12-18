# Building MineQuest

MineQuest is a set of modifications to upstream projects, so building means: get the upstream
sources at the pinned commits, apply our changes, provide the runtimes, and build/sign the
Android APK. These steps are distilled from a working Windows build; adapt paths for your OS.

> ⚠️ You must supply your **own** signing keystore and your **own** Minecraft account.
> Never commit either. See the Legal / license sections in [../README.md](../README.md).

## Prerequisites

- **Android SDK** + **NDK** (the build used NDK `26.1.10909125`; set your NDK path in
  `Pojlib/build.gradle` via `ndkPath`, `ndk.dir`, or `ANDROID_NDK_HOME`).
- **JDK 11** — to build the Pojlib AAR and the Android APK (this project uses the Gradle 7.x
  wrapper).
- **JDK 25** — to build the Vivecraft mod for MC 26.x (its bytecode is Java 25 / class major 69).
  (`gradlew :fabric:build` for Vivecraft is run with `JAVA_HOME` pointing at a JDK 25.)
- **Unity 2022.3.x** — only if you rebuild the `QCXR-XR-Wrapper` Unity project.
- **A signing keystore** you create yourself (`keytool -genkeypair ...`).

## 0. Get the sources (pinned commits)

See [../patches/README.md](../patches/README.md) for the exact commits and `git apply`
commands for Pojlib, Vivecraft, and QCXR-XR-Wrapper. Apply our patches and copy in the new
files from [../src-modified/](../src-modified/) and [../config/](../config/).

## 1. The Java runtimes (two: bundled Java 25 for 26.x, downloaded Java 22 for older)

Minecraft **26.x needs Java 25**; the stock QuestCraft runtime is Java 22 and crashes 26.x on
launch. MineQuest therefore ships **two** runtimes and selects one per version:

- **Java 22** — for 1.19–1.21.x. Downloaded on first launch from QuestCraft's public
  `android-openjdk-build-multiarch` "latest" release to `filesDir/runtimes/JRE`, unchanged from
  upstream.
- **Java 25** — for 26.x. Bundled inside the APK as `JRE-25.zip` (a stock **OpenJDK 25
  aarch64-Android** build) and extracted to `filesDir/runtimes/JRE-25` on first launch of a 26.x
  instance. No network needed.

Build steps:

1. Obtain an aarch64-Android **OpenJDK 25** runtime archive (same shape as the Java 22 `JRE.zip`:
   a `bin/`, `lib/`, `lib/server/libjvm.so`, and `lib/libawt_xawt.so`). Place it at
   `Pojlib/src/main/resources/JRE-25.zip` so it lands at the APK root.
2. `util/JREUtils.java` → `runtimeNameFor(instance)` parses the MC major version and returns
   `"JRE-25"` for major ≥ 26, else `"JRE"`.
3. `install/Installer.java` → the `installJVM(activity, force, runtimeName)` overload extracts
   `bundled:JRE-25.zip` for `JRE-25` (via the `bundled:` scheme) or downloads Java 22 otherwise,
   and copies `libawt_xawt.so` into the runtime if the archive omits it.

These two files are in `pojlib.patch`; `JRE-25.zip` is a binary you supply (not committed here
due to size).

## 2. Build the Vivecraft VR mod (for 26.x)

```bash
# with JAVA_HOME = a JDK 25
cd VivecraftMod
./gradlew :fabric:build -x test --no-daemon --console=plain
# output: build/libs/vivecraft-<mcver>-<vivever>-fabric.jar
```

> A Gradle deprecation warning may print to stderr and cause a non-zero exit on some shells
> even when the build says **BUILD SUCCESSFUL** — that is benign; check the message and the
> output jar.

This Vivecraft jar is deployed as the `Vivecraft` mod for the matching instance.

## 3. Bundle the custom jars (the `bundled:` scheme)

Several payloads have **no public download host**, so instead of hosting them MineQuest ships
them **inside the APK** and Pojlib extracts them on demand:

- the two custom **Vivecraft** VR builds (right-eye, controls, camera, exit-hang fixes), and
- the two **fixed Sodium** jars for 26.x (terrain shaders converted `#version 330 core` →
  `#version 320 es`, so terrain renders under Quest's MobileGlues/Adreno driver).

1. Copy the jars into Pojlib's Java resources so they land on the classpath (at the APK root):
   ```
   Pojlib/src/main/resources/pojlib/coremods/vivecraft-26.4-VR.jar      (26.4 and 26.4.1)
   Pojlib/src/main/resources/pojlib/coremods/vivecraft-26.3-VR.jar
   Pojlib/src/main/resources/pojlib/coremods/vivecraft-26.2-VR.jar
   Pojlib/src/main/resources/pojlib/coremods/vivecraft-26.1.2-VR.jar
   Pojlib/src/main/resources/pojlib/coremods/sodium-26.4-fixed.jar      (26.4 and 26.4.1)
   Pojlib/src/main/resources/pojlib/coremods/sodium-26.3-fixed.jar
   Pojlib/src/main/resources/pojlib/coremods/sodium-26.2-fixed.jar
   Pojlib/src/main/resources/pojlib/coremods/sodium-26.1.2-fixed.jar
   Pojlib/src/main/resources/pojlib/sdl3-bridge.jar          (MC 26.3+, see sdl3-bridge/)
   ```
   For 26.3 / 26.4: build the SDL3 bridge with `sdl3-bridge/build.sh` (JDK 24+), the Vivecraft jars with
   `patches/vivecraft-26.3.patch` / `vivecraft-26.4.patch` (see `patches/README.md`), and the Sodium
   jars with `release-assets/shader-patch-scripts/patch_26x_094.py` from stock Sodium
   `mc26.3-0.9.4` / `mc26.4-0.9.4`.
   Before building the APK, check every new mod jar against the Quest's LWJGL + the bridge with
   `tools/lwjgl-linkcheck/LinkCheck.java --prefix org/lwjgl/sdl/` (a missing SDL member only
   shows up at run time otherwise).
   (also copy `config/{mods,devmods,supportedVersions}.json` to `Pojlib/src/main/resources/`.)
   Regenerate the fixed Sodium jars from the stock Modrinth jars with
   `release-assets/shader-patch-scripts/patch_262.py` and `patch_2612.py`. Then run
   `release-assets/shader-patch-scripts/patch_glprogram_2612.py` on the 26.1.2 es320 jar — it
   applies the branchless `GlProgram.bindUniform` bytecode patch (via `GlProgramPatcher.java` +
   ASM) that Sodium 0.9.1 needs so 26.1.2 doesn't crash on world entry (26.2's Sodium 0.9.2 needs
   only the shader step). Set `JAVA_HOME` (JDK 17+) and `ASM_JAR` (asm-9.8.jar) first; the output
   is byte-identical to the shipped `sodium-26.1.2-fixed.jar`.
2. In `config/mods.json` (and `devmods.json`) the coreMod `download_link` for those entries is a
   `bundled:` URL instead of `http(s)://`, e.g.
   `"download_link": "bundled:pojlib/coremods/sodium-26.2-fixed.jar"`.
3. `DownloadUtils.downloadFile()` recognises the `bundled:` prefix and reads the resource from
   the classpath via `getClassLoader().getResourceAsStream(...)` rather than hitting the network.
   All other versions (1.19–1.21.x) still download Sodium/Vivecraft from public hosts as before.

> **Sodium version pins.** For 1.21.11 and 1.21.1 the bundled Sodium-Extra/Reese's require a
> newer Sodium than upstream pinned, so those entries were bumped (0.8.13 and 0.8.12). Run
> `release-assets/shader-patch-scripts/audit_deps.py` after editing `mods.json` to confirm every
> version's Sodium satisfies its add-ons.

This makes the APK **self-contained** for config + the no-host binaries. The JRE-25 is bundled
too (see §1); the Java 22 runtime, Minecraft libraries/assets, and public mods are still fetched
at runtime — exactly like QuestCraft.

## 4. Build the Pojlib AAR (launcher + runtimes + our code)

```bash
cd Pojlib
# JAVA_HOME = JDK 11 (this project uses the Gradle 7.x wrapper)
./gradlew :assembleRelease --console=plain
# output: build/outputs/aar/Pojlib-release.aar
#   includes: our classes (patched DownloadUtils + repointed APIHandler/InstanceHandler
#             + JREUtils/Installer JRE-25 selection),
#             src/main/resources/{supportedVersions,mods,devmods}.json (at the jar root),
#             src/main/resources/pojlib/coremods/{vivecraft,sodium}-26.x-*.jar,
#             src/main/resources/JRE-25.zip (bundled Java 25 for 26.x),
#             and the usual PojavLauncher native libraries (built via the NDK).
```

A Gradle deprecation warning can make the shell exit non-zero **after** `BUILD SUCCESSFUL` —
that is benign; verify the AAR contents.

## 5. Build the Android APK (self-contained)

The APK is assembled from the Unity gradle export that embeds the Pojlib AAR. Copy the freshly
built `Pojlib-release.aar` over the one in the export (`unityLibrary/libs/Pojlib-release.aar`).

Two build-config notes for this export:

- **Jetifier + Java 25 jars.** The bundled Vivecraft jars are Java-25 bytecode (class major
  69), which Jetifier cannot parse. Keep Jetifier on for everything else but skip our AAR:
  ```properties
  # gradle.properties
  android.jetifier.ignorelist=Pojlib-release.aar
  ```
- **Reuse the prebuilt IL2CPP `.so`.** If you are only changing Pojlib (Java), you do not need
  to re-run IL2CPP. Comment out the `afterEvaluate { ... mergeXxxJniLibFolders.dependsOn
  BuildIl2CppTask }` wiring in `unityLibrary/build.gradle` so the existing
  `jniLibs/arm64-v8a/libil2cpp.so` is reused. (Rebuild IL2CPP via Unity only when you change
  C#.)

```bash
# JAVA_HOME = JDK 11, signing config wired up (do NOT hardcode passwords)
./gradlew :launcher:assembleDebug --console=plain
# output: launcher/build/outputs/apk/debug/launcher-debug.apk
```

## 6. Patch LWJGL, align and sign

The base APK ships a stock `assets/lwjgl/lwjgl-glfw-classes.jar`; MineQuest replaces it with a
patched build (GLFW/IME/OpenXR fixes). Swap that single zip entry, then zipalign and sign:

```bash
# 1) replace the one entry (preserving its compression method)
java ApkRepack launcher-debug.apk mq-lwjgl.apk \
    assets/lwjgl/lwjgl-glfw-classes.jar  lwjgl-glfw-classes.final.jar
# 2) align, then sign with YOUR keystore
zipalign -f -p 4 mq-lwjgl.apk mq-aligned.apk
apksigner sign --ks your.keystore --out MineQuest.apk mq-aligned.apk
```

(`ApkRepack.java` is a ~50-line zip-entry replacer; any equivalent that preserves the other
entries and their compression works.)

## 7. Install to the headset

```bash
adb install -r MineQuest.apk
```

- Installing with `-r` keeps user data if the signature and versionCode match.
- **Never** `adb uninstall` if you want to keep instances/worlds/login.
- Immersive VR apps lose focus when the headset is off your head — that's normal, not a crash.

## Distributing your build

Because MineQuest is GPL/LGPL, if you distribute the APK you must also make the corresponding
**source** available. This folder is that source package (our delta + patches + pinned upstream
commits); publish it alongside the APK. The APK itself is self-contained — a user just installs
it and plays; there is no separate host to keep online for the config or the bundled Vivecraft
jars. Large binaries (the APK, the custom Vivecraft jars) are best attached as **release
download assets**, not committed to git. See the license/compliance section in [../README.md](../README.md).

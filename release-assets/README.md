# release-assets — custom Vivecraft VR jars + fixed Sodium jars

These are the binary payloads MineQuest ships that have **no public download host**. They are
bundled inside the APK at `pojlib/coremods/` and extracted on demand through the `bundled:`
download scheme (see [`../docs/BUILDING.md`](../docs/BUILDING.md)). The
copies here are **byte-identical** to the ones embedded in
`MineQuest-<version>-selfcontained.apk` and are provided for **transparency and source
compliance**.

## Custom Vivecraft OpenXR builds (LGPL-3.0)

| File | For MC | Notes |
|---|---|---|
| `vivecraft-26.4-VR.jar`   | 26.4 / 26.4.1 | 26.3 port merged with upstream's unfinished 26.4 branch; **not yet tested on the headset** |
| `vivecraft-26.3-VR.jar`   | 26.3   | Vivecraft `openxr` branch ported to 26.3 (+ all MineQuest fixes); **not yet tested on the headset** |
| `vivecraft-26.2-VR.jar`   | 26.2   | right-eye + controls + camera-crash + exit-hang fixes |
| `vivecraft-26.1.2-VR.jar` | 26.1.2 | right-eye + controls + camera-crash + exit-hang fixes |

To rebuild them from source, follow `patches/vivecraft-26.4.patch` / `patches/vivecraft-26.3.patch` / `patches/vivecraft-26.2.patch` /
`patches/vivecraft-26.1.2.patch` on the pinned upstream commits in
[`../patches/README.md`](../patches/README.md).

## Fixed Sodium jars (LGPL-3.0)

| File | For MC | Notes |
|---|---|---|
| `sodium-26.4-fixed.jar`   | 26.4 / 26.4.1 | Sodium 0.9.4, same four shader fixes (`patch_26x_094.py`); **not yet tested on the headset** |
| `sodium-26.3-fixed.jar`   | 26.3   | Sodium 0.9.4, same four shader fixes (`patch_26x_094.py`); **not yet tested on the headset** |
| `sodium-26.2-fixed.jar`   | 26.2   | Sodium 0.9.2 terrain shaders converted `#version 330 core` → `#version 320 es` |
| `sodium-26.1.2-fixed.jar` | 26.1.2 | Sodium 0.9.1, same shader conversion **+ a `GlProgram.bindUniform` bytecode patch** (see below) |

Stock Sodium 0.9.x forces a 330-core GLSL fallback that Quest's MobileGlues/Adreno driver
rejects ("Unsupported or invalid OpenGL ES version"), giving black terrain. These jars patch
`assets/sodium/shaders/blocks/block_layer_opaque.{vsh,fsh}` and `include/chunk_vertex.glsl`:
add `precision highp` qualifiers, drop the texture-buffer `u_SectionTimeInfo` fade path in favour
of `fadeFactor = 1.0`, and add explicit `vec3()` casts. Regenerate from the stock Modrinth jars
with the scripts in `shader-patch-scripts/` (`patch_262.py`, `patch_2612.py`, `patch_26x_094.py`).
`patch_262.py` now reproduces `sodium-26.2-fixed.jar` byte-for-byte (it previously applied only
the fade-in step). Sodium 0.9.4 (26.3/26.4) rewrote these shaders (`#version 460 core` fragment,
`#version 330` + `GL_ARB_separate_shader_objects` vertex, OIT includes), so it has its own script;
every replacement must match exactly once.
`shader-patch-scripts/audit_deps.py` re-verifies that every version's Sodium satisfies the
bundled Sodium-Extra / Reese's Sodium Options requirements.

**26.1.2 extra step — `GlProgram` bytecode patch.** Removing the `u_SectionTimeInfo` uniform
from the shader is fine for 26.2 (Sodium **0.9.2** binds it leniently), but 26.1.2 ships Sodium
**0.9.1**, whose `DefaultShaderInterface` binds that uniform through the *strict*
`GlProgram.bindUniform(...)`, which throws `NullPointerException` when the uniform is absent —
crashing the render thread on world entry. So `sodium-26.1.2-fixed.jar` additionally has a tiny
ASM patch to `net/caffeinemc/mods/sodium/client/gl/shader/GlProgram.class` making `bindUniform`
branchless (`return factory.apply(glGetUniformLocation(handle(), name))`): a missing uniform now
yields a handle at GL location `-1`, and every `glUniform*(-1, …)` is a guaranteed no-op per the
OpenGL spec — the same graceful degradation Sodium 0.9.2 performs, with the validated shader left
untouched. Reproduce it by running `shader-patch-scripts/patch_glprogram_2612.py` (which drives
`GlProgramPatcher.java` via ASM) on the es320 jar produced by `patch_2612.py`; the result is
byte-identical to the shipped jar.

## SDL3 bridge (MC 26.3+)

| File | For MC | Notes |
|---|---|---|
| `sdl3-bridge.jar` | 26.3+ | LWJGL `lwjgl-sdl` 3.4.3 structs (BSD-3-Clause) + SDL3 functions implemented on GLFW. Bundled at `pojlib/sdl3-bridge.jar`; built from [`../sdl3-bridge/`](../sdl3-bridge/) |

> **Note on the bundled JRE.** The APK also embeds `JRE-25.zip` (~48 MB, stock OpenJDK 25
> aarch64-Android) for MC 26.x. It is not duplicated here due to size; its origin is documented
> in `../docs/BUILDING.md`.

Checksums are in `SHA256SUMS.txt` (verify with `sha256sum -c SHA256SUMS.txt`).

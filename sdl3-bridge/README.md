# sdl3-bridge — Minecraft 26.3+ on Pojlib's GLFW

## Why

Starting with **Minecraft 26.3**, Mojang replaced GLFW with **SDL3** (`org.lwjgl.sdl`, LWJGL
3.4.3) for windowing and input. On the Quest, Pojlib skips every Mojang LWJGL library and puts
its own `lwjgl3/lwjgl-glfw-classes.jar` (a GLFW emulation over the Android/OpenXR surface) on
the classpath. That jar has no SDL3, so 26.3+ dies at startup.

This bridge provides the `org.lwjgl.sdl` classes Minecraft needs, implemented on top of GLFW:

| Part | Source |
|---|---|
| Structs, callbacks, constant-only classes (`SDL_Event`, `SDL_KeyboardEvent`, `SDLScancode`…) | **Unchanged** from the official `lwjgl-sdl-3.4.3.jar` (BSD-3-Clause). |
| Function classes (`SDLVideo`, `SDLEvents`, `SDLKeyboard`, `SDLMouse`, …, 18 classes) | **Replaced**: constants copied by `GenSkeletons.java`; functions in `bodies/*.java.part` call GLFW. |
| Event queue, key tables, window/display state | `src/minequest/sdlbridge/` |

GLFW callbacks (keys, chars, cursor, buttons, scroll, resize, focus, close, drop) are turned
into SDL events that `SDL_PollEvent` hands to the game. Vulkan is reported as unavailable
(MineQuest renders through OpenGL ES / MobileGlues).

## Verified so far (2026-12-18)

1. **Static link check** (`../tools/lwjgl-linkcheck`): every `org.lwjgl.sdl` member used by the
   Minecraft **26.3, 26.4 and 26.4.1** clients resolves against *Quest LWJGL + bridge*. The only
   unresolved references are Vulkan / VMA / SPIR-V ones, exactly as on 26.2 (which runs on the
   Quest with the OpenGL backend).
2. **Bridge vs Quest LWJGL**: every GLFW / LWJGL-core call the bridge makes exists in Pojlib's
   `lwjgl-glfw-classes.jar` (taken from the MineQuest 6.0.1 APK). This check caught three calls
   that real GLFW has but Pojlib's doesn't (`glfwGetProcAddress`, `glfwRestoreWindow`,
   `memAddress0(IntBuffer)`); they were removed.
3. **PC run** (`test/run_mc_pc.py`, Windows, JDK 25, real GLFW in place of Pojlib's): vanilla
   **26.3** and **26.4.1** with Mojang's SDL3 removed reach the title screen, create and enter a
   world, and take mouse clicks, Ctrl+A / Backspace / typed text, WASD, mouse look and the scroll
   wheel; save & quit exits cleanly.
4. **Full MineQuest 26.3 mod list** (Fabric + Vivecraft 26.3 + the 16 other mods of
   `config/mods.json`, `--fabric-libs`/`--main-class` options): loads, enters a world, opens the
   Vivecraft VR settings and the Sodium/Sodium Extra video settings, exits cleanly. Run the link
   check on every mod jar (and their nested `META-INF/jars`): Sodium Extra and Reese's call SDL
   members Minecraft itself doesn't (`SDL_GL_GetCurrentContext`, `SDL_GL_GetSwapInterval`,
   `SDL_BUTTON_LMASK`) — missing them left the game stuck on "Loading Minecraft".
   `--real-sdl` runs the same setup with Mojang's SDL3 as a control.

Not verifiable on a PC: Pojlib's GLFW emulation and MobileGlues on the headset.

## Design notes

- **One real window.** SDL decouples GL contexts from windows: 26.x creates a hidden window
  for the context, a probe window, then the visible window and makes the first context current
  on it. GLFW binds one context per window (and Pojlib emulates a single window), so the bridge
  keeps one GLFW window and returns SDL handles that are aliases of it; showing an alias applies
  its size/title to the real window.
- **Own GL loader.** 26.4+ registers `SDL_GL_GetProcAddress` as LWJGL's GL function provider,
  so the bridge can't ask LWJGL's `GL` back (infinite recursion). `Bridge.loadGL` loads the
  library the same way LWJGL/Pojlib do (`org.lwjgl.opengl.libname`, i.e. MobileGlues on the
  Quest) and resolves through `wglGetProcAddress` / `glXGetProcAddressARB`, then the exports.

## Build

```bash
JAVA_HOME=/path/to/jdk-25 ./build.sh      # -> build/sdl3-bridge.jar
```

Needs a JDK 24+ (the generator uses `java.lang.classfile`). Dependencies are fetched from
Maven Central into `deps/`.

## Known limits

- Keycodes are US-layout and *unmodified* (Shift does not change them), as keybinds behaved
  under GLFW.
- One window / one display / one mouse / one keyboard.
- `SDL_OpenURL` returns false; message boxes are printed to stderr.
- No gamepad/joystick/sensor/audio SDL functions: Minecraft 26.3 does not call them. If a mod
  does, it will hit the official (native-backed) class and fail — run the link check on the mod.

## Wiring into MineQuest

`install/Installer.installLibraries` (in `../patches/pojlib.patch`) extracts
`bundled:pojlib/sdl3-bridge.jar` to `lwjgl3/sdl3-bridge.jar` and adds it to the classpath next to
`lwjgl-glfw-classes.jar`, for every version (older versions never load `org.lwjgl.sdl`). Put
`build/sdl3-bridge.jar` (also in `../release-assets/`) at
`Pojlib/src/main/resources/pojlib/sdl3-bridge.jar` before building Pojlib.

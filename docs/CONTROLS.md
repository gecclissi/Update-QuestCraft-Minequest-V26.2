# Controls (Meta Quest)

## Important: on the standalone Quest, controls are decided in Java code

The Vivecraft builds used for MC 26.x (**26.1.2 = 1.3.8**, **26.2 = 1.3.15**) load their OpenXR
controller bindings from **hardcoded Java** — `XRBinding.quest2Bindings()` — because the JSON
action-manifest loader is disabled on the standalone/OpenXR path
(`MCOpenXR.initInputAndApplication()` has the `loadActionManifest()` call commented out on both).

Consequences:
- Editing `assets/vivecraft/input/oculus_defaults.json` inside the jar does **nothing** on
  Quest.
- To change Quest controls you must edit `XRBinding.java` (see `src-modified/vivecraft/`),
  rebuild the Vivecraft jar, and redeploy.
- The 1.21.x builds (a different upstream lineage) **do** read the JSON manifest — which is why
  their default layout differed from the 26.x hardcoded one until we aligned them.

## The 26.x remap MineQuest applies

MineQuest edits `quest2Bindings()` so 26.1.2 and 26.2 match the layout users already know from
the 1.21.x builds:

| Action | 26.x default | MineQuest (matches 1.21.x) |
|---|---|---|
| Use / place / interact | right A (click) | **left trigger (value)** |
| Jump | left thumbstick (click) | **right A (click)** |
| Teleport (+ fallback) | left trigger (value) | **left X (click)** |
| Inventory | left X (click) | **left Y (click)** |
| In-game menu | left Y (click) | **left menu (click)** |

Unchanged (already matched 1.21.x): attack = right trigger; radial menu = right B; free-move
strafe = left thumbstick; rotate = right thumbstick; sneak = right thumbstick (click);
hotbar prev/next = left/right grip; GUI right-click = right A; plus the full GUI/keyboard sets.

## 26.x handheld-camera crash fix

On 26.x the handheld screenshot camera (`keyToggleHandheldCam` / `keyQuickHandheldCam`) has no
controller binding. Upstream Vivecraft's `MCOpenXR.findActiveBindingControllerType()` called
`.get(activeAction)` on that keybind's **empty** binding list, throwing
`ArrayIndexOutOfBoundsException: Index 0 out of bounds for length 0` and crashing the game the
moment you grabbed the camera. MineQuest bounds-checks the list and returns `null`; the caller
(`MCVR.processBindings()`) already treats `null` as "use the right hand", so the camera now
attaches to the right controller instead of crashing. See `src-modified/vivecraft/26.2/MCOpenXR.java`
(and `26.1.2/MCOpenXR.java`).

## Rules for editing `XRBinding.quest2Bindings()`

- Every binding's controller path must exist as a key in
  `ControllerMapping.quest2Bindings()`, and you must set the binding's `ActionType` to that
  path's type. Valid Quest paths/types:
  - `x/click`, `y/click`, `menu/click`, `a/click`, `b/click`, `thumbstick/click` → **BOOLEAN**
  - `squeeze/value` (grip), `trigger/value`, `thumbstick/y` → **VEC1**
  - `thumbstick` → **VEC2**
- Two bindings may share the same path (e.g. teleport + teleport-fallback).
- `MCOpenXR.loadActionHandles()` creates a handle for every `(actionSet, path)` pair in
  `ControllerMapping`, so any listed path is usable (that's why the `menu` button works even
  though nothing used it before).
- On Quest 3 the runtime profile is `.../meta/touch_controller_plus`, but the app only
  *suggests* `.../oculus/touch_controller` bindings and Meta's runtime remaps them — so
  `quest2Bindings()` is the function that matters.

## Fast redeploy after a controls / VR-code change

Only a few `org/vivecraft/` classes change per fix (e.g. `XRBinding.class` for controls, plus
`MCOpenXR.class` / `MCOpenXR$1.class` for the camera fix). Instead of rebuilding the whole APK
you can swap just the changed classes into the working `Vivecraft.jar` (preserving all other
entries — including the OpenXR right-eye patch classes that live outside `org/vivecraft/`), push
it to the instance's `mods/Vivecraft.jar`, force-stop, and relaunch. See `docs/BUILDING.md` for
the full build, and `scripts/` for deploy helpers.

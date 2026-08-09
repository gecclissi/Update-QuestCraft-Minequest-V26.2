# Mods

## The curated list (managed)

Each supported version has a curated mod stack in [`../config/mods.json`](../config/mods.json),
split into:
- **`coreMods`** — always installed (Vivecraft, Fabric API).
- **`defaultMods`** — the performance/QoL set.

Each entry stores a `slug`, a `version`, and a `download_link`. **Mods are downloaded at
runtime** by Pojlib — this repository never stores or redistributes mod jars, only URLs. To
add a mod to the official set, add an entry to the right version block in `mods.json` (and
`devmods.json` if relevant) and rebuild the Pojlib jar so the bundled config updates.

## Adding your own mods (drag-and-drop)

**Yes — you can add mods yourself** without rebuilding anything. Each version/instance has its
own mods folder on the headset:

```
/sdcard/Android/data/<app-package>/files/instances/<version>/mods/
```

Drop a Fabric `.jar` there and Fabric loads it on the next launch.

### Why it persists

Pojlib's `updateMods()` only **downloads/adds** mods that are missing — it **never deletes**
jars from the folder. There is no cleanup step, so a jar you add by hand:
- is loaded by Fabric at launch (Fabric scans every `.jar` in `mods/`), and
- survives restarts (the app won't remove it).

### How to put the file there

- **ADB (reliable):**
  ```bash
  adb push mymod.jar /sdcard/Android/data/<app-package>/files/instances/<version>/mods/
  ```
- **File manager / USB (MTP):** browse to that folder on the headset and drop the jar. If your
  headset firmware blocks `Android/data/...` over MTP, use ADB.

### Requirements (or it will crash on launch)

1. **Fabric** mod (not Forge/NeoForge).
2. Built for **that exact Minecraft version** (e.g. 26.1.2).
3. Its **dependencies** must be present too (drop them in the same folder), or Fabric shows a
   "missing dependency" screen.
4. **VR-compatible.** Some rendering/HUD mods crash Vivecraft's VR framebuffer — e.g. Xaero's
   Minimap did on 26.1.2, which is why it was removed from that stack. Content/QoL mods
   usually run fine.

Find mods on [Modrinth](https://modrinth.com/) filtered by **Fabric** + your MC version.

### Managed vs manual — which to use

- **Drag into `mods/`** — quick, personal, affects only that instance. If you delete/recreate
  the instance, you'll need to re-add it.
- **Add to `mods.json`** — becomes part of the official set, auto-downloads into every new
  instance of that version. Requires rebuilding the Pojlib jar.

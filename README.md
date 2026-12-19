# MineQuest

**Modern Minecraft: Java Edition in standalone VR on the Meta Quest** — a community,
AI-assisted project built on top of [QuestCraft](https://github.com/QuestCraftPlusPlus),
[Pojlib](https://github.com/QuestCraftPlusPlus/Pojlib) and
[Vivecraft](https://github.com/Vivecraft/VivecraftMod).

**🌐 Language / Idioma:** **English** (below) · [**Português**](#portugues)

> ⚠️ **You must own a legal copy of Minecraft: Java Edition.** MineQuest ships **no** Minecraft
> code or assets — the game is downloaded at runtime with **your own** Mojang/Microsoft account.
>
> ℹ️ **Not affiliated** with Mojang/Microsoft, Meta, QuestCraft or Vivecraft. "Minecraft" is a
> trademark of Mojang Synergies AB; "Meta Quest" is a trademark of Meta. All trademarks belong
> to their respective owners.

---

<a id="install-en"></a>

## ⬇️ Install & play

MineQuest is a **single, self-contained APK**. Download the latest one,
**`MineQuest-6.1.9-selfcontained.apk`**, from the **[Releases page](https://github.com/gecclissi/Update-QuestCraft-Minequest-V26.2/releases/latest)** (the APK is too big
to live in the repository itself).

1. Copy `MineQuest-6.1.9-selfcontained.apk` to your Quest (via SideQuest, `adb install -r`, or a
   file manager) and install it.
2. Open **MineQuest** from *Unknown Sources* in the headset.
3. Sign in with **your own** Microsoft/Minecraft account (you must own Minecraft: Java Edition).
4. Pick a version (26.4.1, 26.4, 26.3, 26.2, 26.1.2, or any 1.21.x / 1.20.x / 1.19.x) and play.

> **Coming from 6.0.1?** Since 6.1.x the APK is signed with a **new key** (the 6.0.1 key was
> lost), so Android won't install it over 6.0.1. Back up
> `/sdcard/Android/data/com.minequest.app/files` (your worlds are in `instances/*/saves`),
> uninstall 6.0.1 **once**, then install 6.1.9. From 6.1.8 on you can simply install over the top.

On first launch of each version, Pojlib downloads that version's libraries, assets and public
mods (just like QuestCraft). Everything with **no** public host — the Java 25/22 runtimes and
our two custom Vivecraft VR builds — is already **inside the APK**, so it works offline (on our
side). To **update** later (6.1.8 → 6.1.9 and newer), use `adb install -r` (or install over the
top) to keep your worlds, instances and login.

**Verify the download (optional, SHA-256):** if you want to check the APK isn't corrupted,
compute its hash and compare it with this value:

```
f7e9f55badb14a8219a799554c2e021cd3fc29c23ed30b80fdbb2df279036ad8
```

- Windows: `Get-FileHash .\MineQuest-6.1.9-selfcontained.apk -Algorithm SHA256`
- Linux/Mac: `sha256sum MineQuest-6.1.9-selfcontained.apk`

---

## What is MineQuest?

QuestCraft already brings Minecraft: Java Edition to VR, officially targeting up to the 1.21.x
line. MineQuest picks up from there and, with a lot of *AI pair-programming*, gets the
**newest** releases (26.1.2, 26.2, 26.3, 26.4 and 26.4.1) running in standalone VR — plus VR
rendering and control fixes on the Quest 3.

### What we achieved

| Area | What we did |
|---|---|
| **Newer MC versions** | Added **26.2** and **26.1.2** to the supported list, on top of 1.21.x / 1.20.x / 1.19.x, with the runtime + shader work below to make them actually run in VR. |
| **Java 25 runtime** | MC 26.x needs Java 25 (upstream only ships Java 22). Added a second bundled runtime (`JRE-25.zip`) selected automatically per version (`util/JREUtils.java`, `install/Installer.java`). |
| **Terrain shaders (26.x)** | Sodium 0.9.x shaders (`#version 330 core`) give black terrain on the Quest's MobileGlues/Adreno driver. Bundled Sodium jars with shaders converted to `#version 320 es` for 26.2 and 26.1.2. For 26.3+ (Sodium 0.9.4) the version lines stay desktop GLSL, because the game converts every shader itself (see below); the other fixes (no texture-buffer chunk fade, explicit casts) are kept. |
| **World-entry crash (26.1.2)** | After the shader fix drops the `u_SectionTimeInfo` uniform, Sodium **0.9.1** (26.1.2) crashed on world entry. Added a branchless `GlProgram.bindUniform` bytecode patch so it degrades gracefully like Sodium 0.9.2 (26.2). |
| **Sodium dependency pins** | Corrected Sodium versions for 1.21.11 (→0.8.13) and 1.21.1 (→0.8.12) so Fabric mod resolution doesn't fail on a clean install. All 13 versions audited, conflict-free. |
| **Self-contained config** | Pojlib's version/mod lists repointed to a new `bundled:` scheme so they ship **inside the APK** instead of a remote/localhost host (`APIHandler.java`, `InstanceHandler.java`, `util/download/DownloadUtils.java`). |
| **Right-eye fix (VR)** | Patched Vivecraft `DeviceCompat.java` (and `OpenXRStereoRenderer.java` on 26.2) so the right eye renders. |
| **Controller mapping** | Patched Vivecraft `XRBinding.java` so the 26.x button layout matches the other versions on Quest. |
| **Camera crash & quit hang** | Vivecraft `MCOpenXR.java` (handheld-camera crash) and `HapticScheduler.java` (black-screen hang on quit). |
| **Self-contained APK** | The custom Vivecraft 26.x jars ship **inside the APK** (`pojlib/coremods/`), resolved by the `bundled:` scheme — no external host, no local server. |
| **Curated mods** | Per-version mod lists (`config/mods.json`) for every supported version, VR-friendly and pinned to matching MC versions. |
| **Menu fix** | `MineQuestMenuFix.cs` in the Unity XR wrapper. |
| **MC 26.3 / 26.4 / 26.4.1** | **Tested in the headset (6.1.9).** 26.3 replaced GLFW with **SDL3**, which Pojlib's Android GLFW cannot provide: [`sdl3-bridge/`](sdl3-bridge/) implements SDL3 on top of GLFW and is merged into the Quest's LWJGL jar. Vivecraft's OpenXR (Quest) branch was ported to 26.3 (`patches/vivecraft-26.3.patch`) and 26.4 / 26.4.1 (`patches/vivecraft-26.4.patch`, on upstream's unfinished 26.4 work). |
| **Shader compiler (26.3+)** | MC 26.3+ runs every OpenGL shader through **shaderc** (GLSL → SPIR-V) and **SPIRV-Cross** (SPIR-V → GLSL). Built both for Android (`release-assets/quest-natives/`) plus the LWJGL 3.3.3 Java side and the LWJGL 3.4 classes the game needs, rewritten for the Quest's 3.3.3 core ([`quest-lwjgl/`](quest-lwjgl/) → `quest-lwjgl-extras.jar`). |
| **MobileGlues 2.0.1** | The graphics translator (desktop OpenGL → OpenGL ES) in the 6.0.1 APK could not handle the shaders 26.3+ produces (no text, menus or terrain). Replaced with MobileGlues **2.0.1** built from source; 26.2 checked with it too. |
| **VR on 26.3+** | The Vivecraft 26.3/26.4 jars no longer carry desktop OpenXR loaders (the Quest's own loader is used) and use QuestCraft's modified `lwjgl-openxr` with OpenGL ES support. |
| **26.3 startup crash** | The Quest's LWJGL has empty Vulkan stub classes; 26.3 reads struct fields from them at startup. Real LWJGL 3.3.3 Vulkan classes replace the stubs, **without** `org.lwjgl.vulkan.VK`, so the game still falls back to OpenGL. |

## Supported versions

`26.4.1`\* · `26.4`\* · `26.3`\* · `26.2` · `26.1.2` · `1.21.11` · `1.21.10` · `1.21.8` · `1.21.5` ·
`1.21.4` · `1.21.1` · `1.20.6` · `1.20.4` · `1.20.1` · `1.19.4` · `1.19.2`

\* New in 6.1.x. 26.3, 26.4, 26.4.1 and 26.2 were **tested in VR on a Quest 3** with
`MineQuest-6.1.9-selfcontained.apk` (built with `scripts/repack_apk.py` from the 6.0.1 APK). The
older versions are unchanged but were not re-tested on 6.1.9. 26.4 / 26.4.1 share one Vivecraft
build ported from upstream's unfinished 26.4 branch.

**Known issue:** Vivecraft's **Toggle Camera** (handheld screenshot camera) leaves part of the
image frozen on 26.4.x — avoid it for now.

Per-version mod stack and Java-runtime details in [docs/VERSIONS.md](docs/VERSIONS.md).

## How it fits together

```
        ┌─────────────────────────────────────────────────────────┐
        │  Meta Quest 3 (Android / Horizon OS)                      │
        │                                                           │
        │  Unity XR wrapper (QCXR-XR-Wrapper, LGPL-3.0)             │
        │    └─ OpenXR session + our MineQuestMenuFix.cs           │
        │                                                           │
        │  Pojlib launcher (GPL-3.0)  ── our bundled: config +      │
        │    │                            self-contained mod jars    │
        │    ├─ downloads Minecraft (you must own it) + Fabric      │
        │    ├─ Java: bundled JRE-25 for 26.x, else downloaded JRE  │
        │    └─ mods/ per instance (Fabric loads every jar)         │
        │                                                           │
        │  Vivecraft (LGPL-3.0)  ── our right-eye + control fixes   │
        │    └─ OpenXR VR rendering & motion controls               │
        └─────────────────────────────────────────────────────────┘
```

Full detail in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Folder layout

```
(root)
├── README.md                                 ← you are here (everything important)
├── MineQuest-*.apk                            ← build output (not in git — get it from Releases)
├── LICENSE                                    ← GPL-3.0 (umbrella, inherited from Pojlib)
├── LICENSES/                                  ← preserved upstream license texts
├── .gitignore
├── config/                                    ← mods.json / supportedVersions.json / devmods.json
├── patches/                                   ← our code changes as git diffs
├── src-modified/                              ← readable copies of everything we created/changed
│   ├── pojlib/                                ← bundled: scheme (3 files) + resources
│   ├── vivecraft/                             ← DeviceCompat.java, XRBinding.java, etc.
│   └── qcxr-xr-wrapper/                       ← MineQuestMenuFix.cs
├── scripts/                                   ← build/deploy helpers (environment-specific paths)
├── docs/                                      ← architecture, building, versions, controls, mods, changes
├── sdl3-bridge/                               ← SDL3-on-GLFW bridge for MC 26.3+ (source, build, PC test)
├── quest-lwjgl/                               ← LWJGL extras for 26.3+ (shaderc/spvc/vulkan classes, SPV, shaderc patch)
├── tools/lwjgl-linkcheck/                     ← checks every LWJGL/SDL call against the Quest's LWJGL
└── release-assets/                           ← Vivecraft + Sodium + SDL3 bridge + LWJGL extras jars,
                                                 quest-natives/ (MobileGlues, shaderc, SPIRV-Cross) + checksums
```

## Build it yourself (summary)

**Just want to play?** Grab `MineQuest-6.1.9-selfcontained.apk` from [Releases](https://github.com/gecclissi/Update-QuestCraft-Minequest-V26.2/releases/latest) — see
[Install & play](#install-en) above; no building required.

**Want to build?** MineQuest is a set of modifications on top of upstream projects, so building
means: clone the upstream repos at the pinned commits (listed in
[patches/README.md](patches/README.md)), apply our patches / drop in our files, and build the
APK. Reproducible steps in [docs/BUILDING.md](docs/BUILDING.md).

To **play** you only need your own **Minecraft: Java Edition** account (downloaded at runtime by
Pojlib — never bundled here). The Java 22/25 runtimes and the Vivecraft 26.x jars are already
inside the APK. To **build**, you additionally need a **signing keystore** you create yourself
(never commit it) and, for MC 26.x, the **Java 25 aarch64-Android** runtime.

## Add your own mods

Yes — you can drop a Fabric `.jar` into an instance's `mods/` folder on the headset and it
loads. Caveats (Fabric only, matching MC version, VR-compatible). See [docs/MODS.md](docs/MODS.md).

## Third-party components & licenses (compliance)

MineQuest is a derivative/aggregate work of several open-source projects. Full license texts are
in [LICENSES/](LICENSES/); the changes are in `patches/` (git diffs) and `src-modified/`
(readable copies), against upstream commits pinned in `patches/README.md`.

| Component | Upstream source | License | What MineQuest changed |
|---|---|---|---|
| **Pojlib** | [QuestCraftPlusPlus/Pojlib](https://github.com/QuestCraftPlusPlus/Pojlib) (branch `QuestCraft-6.0.1`) | **GPL-3.0** | `bundled:` scheme for config and jars (`APIHandler.java`, `InstanceHandler.java`, `util/download/DownloadUtils.java`); second Java 25 runtime per version (`util/JREUtils.java`, `install/Installer.java`) + `mods.json` / `supportedVersions.json`. |
| **Vivecraft** | [Vivecraft/VivecraftMod](https://github.com/Vivecraft/VivecraftMod) | **LGPL-3.0** | `DeviceCompat.java` + `OpenXRStereoRenderer.java` (OpenXR right-eye/swapchain), `MCOpenXR.java` (camera crash), `HapticScheduler.java` (quit hang), `XRBinding.java` (Quest controls), build files. |
| **Sodium** | [CaffeineMC/sodium](https://github.com/CaffeineMC/sodium) (via [Modrinth](https://modrinth.com/mod/sodium)) | **LGPL-3.0** | MC 26.x only: terrain shader fixes (26.1.2/26.2: `#version 330 core` → `#version 320 es`; 26.3+: no chunk-fade texture buffer, explicit casts); jars pinned in `release-assets/` (regenerate with `release-assets/shader-patch-scripts/`). Other versions download stock Sodium at runtime (unmodified). |
| **MobileGlues** | [MobileGL-Dev/MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) (commit `e341beb`, v2.0.1) | **LGPL-2.1** | **Unchanged**, built from source for arm64 (`release-assets/quest-natives/README.md`). |
| **shaderc** | [google/shaderc](https://github.com/google/shaderc) (NDK 27 copy) | Apache-2.0 | Built for arm64 with `quest-lwjgl/shaderc-patch/` (backported `set_preserve_bindings`, one terrain-shader text fix). |
| **SPIRV-Cross** | [KhronosGroup/SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) (commit `6c09849`) | Apache-2.0 | Built for arm64; only the library file name changed. |
| **LWJGL** | [LWJGL/lwjgl3](https://github.com/LWJGL/lwjgl3) | BSD-3-Clause | 3.3.3 shaderc/spvc/vulkan classes added unchanged (`VK.class` left out); a few 3.4 classes rewritten for the 3.3.3 core in `quest-lwjgl/src/`. |
| **QCXR-XR-Wrapper** | [QuestCraftPlusPlus/QCXR-XR-Wrapper](https://github.com/QuestCraftPlusPlus/QCXR-XR-Wrapper) | **LGPL-3.0** | `MineQuestMenuFix.cs` + Unity/OpenXR project settings. |
| **QuestCraft (launcher)** | [QuestCraftPlusPlus/QuestCraft](https://github.com/QuestCraftPlusPlus/QuestCraft) | see upstream | Unchanged (used as-is). |
| **Wrapper-IL2CPP** | [QuestCraftPlusPlus/Wrapper-IL2CPP](https://github.com/QuestCraftPlusPlus/Wrapper-IL2CPP) | see upstream | Unchanged. |
| **PojavLauncher renderer** | [PojavLauncherTeam](https://github.com/PojavLauncherTeam) | GPL-3.0 (via Pojlib) | Unchanged. |
| **Fabric Loader / API** | [FabricMC](https://fabricmc.net/) | Apache-2.0 | Downloaded at runtime; not redistributed here. |
| **Java runtime (JRE)** | OpenJDK aarch64-Android: Java 22 from [android-openjdk-build-multiarch](https://github.com/QuestCraftPlusPlus/android-openjdk-build-multiarch); Java 25 stock OpenJDK | GPL-2.0 **with Classpath Exception** | **Unchanged.** Java 22 downloaded at runtime; for MC 26.x, an **unmodified** OpenJDK 25 is bundled in the APK as `JRE-25.zip` (redistribution allowed by the Classpath Exception). |
| **Bundled-list mods** | Modrinth / individual authors | each mod's own license | **Not** redistributed here. `config/mods.json` stores only **URLs**; the launcher fetches them at runtime. |
| **Minecraft: Java Edition** | Mojang / Microsoft | Proprietary (EULA) | **Never** included. Downloaded at runtime with the user's account. |

**How we comply with copyleft:** (1) the source of all our changes is public (in `src-modified/`
and `patches/`) against pinned upstream commits; (2) MineQuest is distributed under **GPL-3.0**
(see [LICENSE](LICENSE)), compatible with Pojlib's GPL-3.0 and Vivecraft/QCXR's LGPL-3.0; (3)
upstream license texts are preserved in [LICENSES/](LICENSES/); (4) the changes are described in
[docs/CHANGES-vs-upstream.md](docs/CHANGES-vs-upstream.md); (5) no Minecraft code/assets and no
third-party mod jars are redistributed.

> If you distribute a compiled APK, include an offer to provide the complete corresponding
> source — the simplest way is to point to this repository + the pinned upstream commits in
> `patches/README.md`.

## Credits

MineQuest is a thin layer of modifications and documentation on top of years of work by other
people and teams. **All credit for the hard parts is theirs.** Please star and support the
upstream projects:

- **QuestCraft** — the standalone port of Minecraft: Java to VR that MineQuest builds on.
  <https://github.com/QuestCraftPlusPlus> · support: <https://patreon.com/QuestCraftXR>
- **Pojlib** — QuestCraft's launcher/runtime library.
- **PojavLauncher Team** — the thin-wrapper renderer that runs Java Edition on Android.
- **Vivecraft** — the mod that brings roomscale VR and motion controls to Minecraft.
- **Fabric** — the mod loader and API everything runs on.
- **Mod authors** — Sodium, Lithium, Iris/Indium, Mod Menu, Cloth Config, Jade, AppleSkin,
  Simple Voice Chat, Xaero's Minimap & World Map, EntityCulling, ModernFix, ImmediatelyFast, and
  many more (full list in `config/mods.json`).
- **OpenJDK** — the aarch64-Android Java runtime (GPL-2.0 with Classpath Exception).

MineQuest's modifications and documentation were assembled by the project maintainer with **AI
pair-programming assistance**, aiming to get the newest Minecraft versions working in VR and to
document the process for the community — not to replace or compete with the upstream projects.

## License

MineQuest is distributed under the **GNU General Public License v3.0** ([LICENSE](LICENSE)),
consistent with Pojlib's copyleft (GPL-3.0). Vivecraft and the QCXR-XR-Wrapper are LGPL-3.0;
their texts are preserved in [LICENSES/](LICENSES/).

## VR safety & no warranty

VR can cause motion sickness or discomfort — take breaks, play in a clear space, and follow the
Quest's health & safety guidelines. This software is provided "AS IS", without warranty of any
kind, to the extent permitted by law (see the GPL-3.0 in [LICENSE](LICENSE)). You assume all
risk from installing and running modified software on your own devices.

> _If you are a rights holder and believe something here is attributed or licensed incorrectly,
> please open an issue so we can fix it._

<br>

---
---

<br>

<a id="portugues"></a>

# 🇧🇷 Português

**Minecraft: Java Edition moderno em VR standalone no Meta Quest** — projeto **feito pela
comunidade e com auxílio de IA**, construído sobre
[QuestCraft](https://github.com/QuestCraftPlusPlus),
[Pojlib](https://github.com/QuestCraftPlusPlus/Pojlib) e
[Vivecraft](https://github.com/Vivecraft/VivecraftMod).

**🌐 Idioma / Language:** [**English**](#minequest) · **Português** (abaixo)

> ⚠️ **Você precisa ter uma cópia legal do Minecraft: Java Edition.** O MineQuest **não** inclui
> nenhum código ou arquivo do Minecraft — o jogo é baixado em tempo de execução com a **sua
> própria** conta Mojang/Microsoft.
>
> ℹ️ **Sem afiliação** com Mojang/Microsoft, Meta, QuestCraft ou Vivecraft. "Minecraft" é marca
> da Mojang Synergies AB; "Meta Quest" é marca da Meta. Todas as marcas pertencem aos seus
> respectivos donos.

---

<a id="install-pt"></a>

## ⬇️ Instalar e jogar

O MineQuest é um **APK único e autossuficiente**. Baixe o mais recente,
**`MineQuest-6.1.9-selfcontained.apk`**, na **[página de Releases](https://github.com/gecclissi/Update-QuestCraft-Minequest-V26.2/releases/latest)** (o APK é grande demais
para ficar dentro do repositório).

1. Copie o `MineQuest-6.1.9-selfcontained.apk` para o seu Quest (via SideQuest, `adb install -r`,
   ou um gerenciador de arquivos) e instale.
2. Abra o **MineQuest** em *Fontes desconhecidas* no headset.
3. Faça login com a **sua** conta Microsoft/Minecraft (você precisa ter o Minecraft: Java).
4. Escolha a versão (26.4.1, 26.4, 26.3, 26.2, 26.1.2, ou qualquer 1.21.x / 1.20.x / 1.19.x) e jogue.

> **Vindo da 6.0.1?** Desde a 6.1.x o APK é assinado com uma **chave nova** (a chave da 6.0.1 se
> perdeu), então o Android não instala por cima da 6.0.1. Faça uma cópia de segurança de
> `/sdcard/Android/data/com.minequest.app/files` (seus mundos ficam em `instances/*/saves`),
> desinstale a 6.0.1 **uma vez** e instale a 6.1.9. Da 6.1.8 em diante é só instalar por cima.

No primeiro uso de cada versão, o Pojlib baixa as bibliotecas, assets e mods públicos daquela
versão (igual ao QuestCraft). Tudo que **não** tem host público — os runtimes Java 25/22 e os
nossos dois Vivecraft VR personalizados — já vem **dentro do APK**, então funciona offline (do
nosso lado). Para **atualizar** depois (6.1.8 → 6.1.9 e mais novas), use `adb install -r` (ou
instale por cima) para manter seus mundos, instâncias e login.

**Verificar o download (opcional, SHA-256):** se quiser conferir que a APK não veio corrompida,
gere o hash dela e compare com este valor:

```
f7e9f55badb14a8219a799554c2e021cd3fc29c23ed30b80fdbb2df279036ad8
```

- Windows: `Get-FileHash .\MineQuest-6.1.9-selfcontained.apk -Algorithm SHA256`
- Linux/Mac: `sha256sum MineQuest-6.1.9-selfcontained.apk`

---

## O que é o MineQuest?

O QuestCraft já leva o Minecraft: Java Edition para VR, mirando oficialmente até a linha 1.21.x.
O MineQuest continua daí e, com bastante *AI-pair-programming*, coloca as versões **mais novas**
(26.1.2, 26.2, 26.3, 26.4 e 26.4.1) rodando em VR standalone — além de correções de renderização
e controles VR no Quest 3.

### O que conseguimos

| Área | O que fizemos |
|---|---|
| **Versões novas do MC** | Adicionadas **26.2** e **26.1.2** à lista suportada, além de 1.21.x / 1.20.x / 1.19.x, com o trabalho de runtime + shaders abaixo para rodarem de fato em VR. |
| **Runtime Java 25** | MC 26.x precisa de Java 25 (o upstream só traz Java 22). Adicionado um segundo runtime embutido (`JRE-25.zip`) selecionado automaticamente por versão (`util/JREUtils.java`, `install/Installer.java`). |
| **Shaders de terreno (26.x)** | Os shaders do Sodium 0.9.x (`#version 330 core`) dão terreno preto no driver MobileGlues/Adreno do Quest. Jars do Sodium com shaders convertidos para `#version 320 es` para 26.2 e 26.1.2. Na 26.3+ (Sodium 0.9.4) a linha de versão continua a de computador, porque o próprio jogo converte todos os shaders (veja abaixo); as outras correções (sem o buffer de textura do fade dos chunks, conversões explícitas) continuam. |
| **Crash ao entrar no mundo (26.1.2)** | Depois da correção de shader que remove o uniform `u_SectionTimeInfo`, o Sodium **0.9.1** (26.1.2) crashava ao entrar no mundo. Adicionado um patch de bytecode branchless em `GlProgram.bindUniform` para degradar suavemente como o Sodium 0.9.2 (26.2). |
| **Pins de dependência do Sodium** | Versões do Sodium corrigidas para 1.21.11 (→0.8.13) e 1.21.1 (→0.8.12) para a resolução de mods do Fabric não falhar num install limpo. Todas as 13 versões auditadas sem conflito. |
| **Config autossuficiente** | Listas de versões/mods do Pojlib repontadas para um novo esquema `bundled:` para virem **dentro do APK** em vez de um host remoto/localhost (`APIHandler.java`, `InstanceHandler.java`, `util/download/DownloadUtils.java`). |
| **Correção do olho direito (VR)** | Patch no Vivecraft `DeviceCompat.java` (e `OpenXRStereoRenderer.java` na 26.2) para o olho direito renderizar. |
| **Mapeamento dos controles** | Patch no Vivecraft `XRBinding.java` para o layout de botões da 26.x bater com as outras versões no Quest. |
| **Crash da câmera & travada ao sair** | Vivecraft `MCOpenXR.java` (crash da câmera de mão) e `HapticScheduler.java` (tela preta travada ao sair). |
| **APK autossuficiente** | Os jars Vivecraft 26.x personalizados vêm **dentro do APK** (`pojlib/coremods/`) e são resolvidos pelo esquema `bundled:` — sem host externo, sem servidor local. |
| **Mods selecionados** | Listas de mods por versão (`config/mods.json`) para cada versão suportada, VR-friendly e fixadas nas versões de MC correspondentes. |
| **Correção do menu** | `MineQuestMenuFix.cs` no wrapper Unity XR. |
| **MC 26.3 / 26.4 / 26.4.1** | **Testadas no óculos (6.1.9).** A 26.3 trocou o GLFW pelo **SDL3**, que o GLFW Android do Pojlib não oferece: a [`sdl3-bridge/`](sdl3-bridge/) implementa o SDL3 em cima do GLFW e é juntada ao jar LWJGL do Quest. O ramo OpenXR (Quest) do Vivecraft foi portado para a 26.3 (`patches/vivecraft-26.3.patch`) e para a 26.4 / 26.4.1 (`patches/vivecraft-26.4.patch`, sobre o trabalho 26.4 inacabado do upstream). |
| **Compilador de shaders (26.3+)** | O MC 26.3+ passa todo shader OpenGL pelo **shaderc** (GLSL → SPIR-V) e pelo **SPIRV-Cross** (SPIR-V → GLSL). Os dois foram compilados para Android (`release-assets/quest-natives/`), junto com a parte Java do LWJGL 3.3.3 e as classes do LWJGL 3.4 que o jogo usa, reescritas para o núcleo 3.3.3 do Quest ([`quest-lwjgl/`](quest-lwjgl/) → `quest-lwjgl-extras.jar`). |
| **MobileGlues 2.0.1** | O tradutor de gráficos (OpenGL de computador → OpenGL ES) do APK 6.0.1 não aguentava os shaders da 26.3+ (sem textos, menus nem terreno). Trocado pelo MobileGlues **2.0.1** compilado do código-fonte; a 26.2 também foi conferida com ele. |
| **VR na 26.3+** | Os jars Vivecraft 26.3/26.4 não trazem mais os carregadores OpenXR de computador (usa o do próprio Quest) e usam o `lwjgl-openxr` modificado do QuestCraft, com suporte a OpenGL ES. |
| **Fechamento ao abrir a 26.3** | O LWJGL do Quest tem classes Vulkan vazias; a 26.3 lê campos delas ao iniciar. As classes Vulkan verdadeiras do LWJGL 3.3.3 substituem as vazias, **sem** a `org.lwjgl.vulkan.VK`, para o jogo continuar usando OpenGL. |

## Versões suportadas

`26.4.1`\* · `26.4`\* · `26.3`\* · `26.2` · `26.1.2` · `1.21.11` · `1.21.10` · `1.21.8` · `1.21.5` ·
`1.21.4` · `1.21.1` · `1.20.6` · `1.20.4` · `1.20.1` · `1.19.4` · `1.19.2`

\* Novas na 6.1.x. A 26.3, a 26.4, a 26.4.1 e a 26.2 foram **testadas em VR num Quest 3** com o
`MineQuest-6.1.9-selfcontained.apk` (montado com `scripts/repack_apk.py` a partir do APK 6.0.1). As
versões mais antigas não mudaram, mas não foram testadas de novo na 6.1.9. 26.4 / 26.4.1 usam um
único build do Vivecraft, portado do ramo 26.4 inacabado do upstream.

**Problema conhecido:** o **Toggle Camera** do Vivecraft (câmera de fotos de mão) deixa parte da
imagem congelada na 26.4.x — evite usar por enquanto.

Detalhes do stack de mods e do runtime Java por versão em [docs/VERSIONS.md](docs/VERSIONS.md).

## Como se encaixa

```
        ┌─────────────────────────────────────────────────────────┐
        │  Meta Quest 3 (Android / Horizon OS)                      │
        │                                                           │
        │  Unity XR wrapper (QCXR-XR-Wrapper, LGPL-3.0)             │
        │    └─ sessão OpenXR + nosso MineQuestMenuFix.cs           │
        │                                                           │
        │  Pojlib launcher (GPL-3.0)  ── nossa config bundled: +    │
        │    │                            mod jars autossuficientes  │
        │    ├─ baixa Minecraft (você precisa ter) + Fabric         │
        │    ├─ Java: JRE-25 embutido p/ 26.x, senão JRE baixado    │
        │    └─ mods/ por instância (Fabric carrega todos os jars)  │
        │                                                           │
        │  Vivecraft (LGPL-3.0)  ── nossas correções olho/controles │
        │    └─ renderização VR OpenXR & controles de movimento     │
        └─────────────────────────────────────────────────────────┘
```

Detalhe completo em [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Estrutura da pasta

```
(raiz)
├── README.md                                 ← você está aqui (tudo importante)
├── MineQuest-*.apk                            ← saída do build (fora do git — baixe em Releases)
├── LICENSE                                    ← GPL-3.0 (guarda-chuva, herdado do Pojlib)
├── LICENSES/                                  ← textos de licença upstream preservados
├── .gitignore
├── config/                                    ← mods.json / supportedVersions.json / devmods.json
├── patches/                                   ← nossas mudanças de código como git diffs
├── src-modified/                              ← cópias legíveis de tudo que criamos/alteramos
│   ├── pojlib/                                ← esquema bundled: (3 arquivos) + recursos
│   ├── vivecraft/                             ← DeviceCompat.java, XRBinding.java, etc.
│   └── qcxr-xr-wrapper/                       ← MineQuestMenuFix.cs
├── scripts/                                   ← helpers de build/deploy (caminhos do ambiente)
├── docs/                                      ← arquitetura, build, versões, controles, mods, changes
├── sdl3-bridge/                               ← ponte SDL3-sobre-GLFW para MC 26.3+ (código, build, teste no PC)
├── quest-lwjgl/                               ← extras LWJGL p/ 26.3+ (classes shaderc/spvc/vulkan, SPV, patch do shaderc)
├── tools/lwjgl-linkcheck/                     ← confere cada chamada LWJGL/SDL contra o LWJGL do Quest
└── release-assets/                           ← jars Vivecraft + Sodium + ponte SDL3 + extras LWJGL,
                                                 quest-natives/ (MobileGlues, shaderc, SPIRV-Cross) + checksums
```

## Compilar você mesmo (resumo)

**Só quer jogar?** Pegue o `MineQuest-6.1.9-selfcontained.apk` em [Releases](https://github.com/gecclissi/Update-QuestCraft-Minequest-V26.2/releases/latest) — veja
[Instalar e jogar](#install-pt) acima; não precisa compilar nada.

**Quer compilar?** O MineQuest é um conjunto de modificações sobre projetos upstream, então
compilar significa: clonar os repos upstream nos commits fixados (listados em
[patches/README.md](patches/README.md)), aplicar nossos patches / colocar nossos arquivos, e
compilar o APK. Passo a passo reprodutível em [docs/BUILDING.md](docs/BUILDING.md).

Para **jogar** você só precisa da sua conta do **Minecraft: Java Edition** (baixado em tempo de
execução pelo Pojlib — nunca incluído aqui). Os runtimes Java 22/25 e os jars Vivecraft 26.x já
estão dentro do APK. Para **compilar**, você também precisa de um **keystore de assinatura**
criado por você (nunca faça commit dele) e, para MC 26.x, o runtime **Java 25 aarch64-Android**.

## Adicionar seus próprios mods

Sim — você pode colocar um `.jar` do Fabric na pasta `mods/` de uma instância no headset e ele
carrega. Restrições (só Fabric, versão de MC correspondente, compatível com VR). Veja
[docs/MODS.md](docs/MODS.md).

## Componentes de terceiros & licenças (compliance)

O MineQuest é uma obra derivada/agregada de vários projetos open-source. Os textos completos das
licenças estão em [LICENSES/](LICENSES/); as mudanças estão em `patches/` (git diffs) e em
`src-modified/` (cópias legíveis), contra commits upstream fixados em `patches/README.md`.

| Componente | Origem upstream | Licença | O que o MineQuest mudou |
|---|---|---|---|
| **Pojlib** | [QuestCraftPlusPlus/Pojlib](https://github.com/QuestCraftPlusPlus/Pojlib) (branch `QuestCraft-6.0.1`) | **GPL-3.0** | Esquema `bundled:` p/ config e jars (`APIHandler.java`, `InstanceHandler.java`, `util/download/DownloadUtils.java`); segundo runtime Java 25 por versão (`util/JREUtils.java`, `install/Installer.java`) + `mods.json` / `supportedVersions.json`. |
| **Vivecraft** | [Vivecraft/VivecraftMod](https://github.com/Vivecraft/VivecraftMod) | **LGPL-3.0** | `DeviceCompat.java` + `OpenXRStereoRenderer.java` (olho direito/swapchain OpenXR), `MCOpenXR.java` (crash da câmera), `HapticScheduler.java` (travada ao sair), `XRBinding.java` (controles Quest), arquivos de build. |
| **Sodium** | [CaffeineMC/sodium](https://github.com/CaffeineMC/sodium) (via [Modrinth](https://modrinth.com/mod/sodium)) | **LGPL-3.0** | Só MC 26.x: correções nos shaders de terreno (26.1.2/26.2: `#version 330 core` → `#version 320 es`; 26.3+: sem o buffer de textura do fade dos chunks, conversões explícitas); jars fixados em `release-assets/` (regenerar com `release-assets/shader-patch-scripts/`). Outras versões baixam o Sodium stock em runtime (sem modificação). |
| **MobileGlues** | [MobileGL-Dev/MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) (commit `e341beb`, v2.0.1) | **LGPL-2.1** | **Sem modificação**, compilado do código-fonte para arm64 (`release-assets/quest-natives/README.md`). |
| **shaderc** | [google/shaderc](https://github.com/google/shaderc) (cópia do NDK 27) | Apache-2.0 | Compilado para arm64 com `quest-lwjgl/shaderc-patch/` (`set_preserve_bindings` trazido de versão nova, uma correção de texto no shader do terreno). |
| **SPIRV-Cross** | [KhronosGroup/SPIRV-Cross](https://github.com/KhronosGroup/SPIRV-Cross) (commit `6c09849`) | Apache-2.0 | Compilado para arm64; só o nome do arquivo da biblioteca mudou. |
| **LWJGL** | [LWJGL/lwjgl3](https://github.com/LWJGL/lwjgl3) | BSD-3-Clause | Classes 3.3.3 de shaderc/spvc/vulkan adicionadas sem modificação (sem a `VK.class`); algumas classes 3.4 reescritas para o núcleo 3.3.3 em `quest-lwjgl/src/`. |
| **QCXR-XR-Wrapper** | [QuestCraftPlusPlus/QCXR-XR-Wrapper](https://github.com/QuestCraftPlusPlus/QCXR-XR-Wrapper) | **LGPL-3.0** | `MineQuestMenuFix.cs` + settings do projeto Unity/OpenXR. |
| **QuestCraft (launcher)** | [QuestCraftPlusPlus/QuestCraft](https://github.com/QuestCraftPlusPlus/QuestCraft) | ver repo upstream | Sem modificação (usado como está). |
| **Wrapper-IL2CPP** | [QuestCraftPlusPlus/Wrapper-IL2CPP](https://github.com/QuestCraftPlusPlus/Wrapper-IL2CPP) | ver repo upstream | Sem modificação. |
| **PojavLauncher renderer** | [PojavLauncherTeam](https://github.com/PojavLauncherTeam) | GPL-3.0 (via Pojlib) | Sem modificação. |
| **Fabric Loader / API** | [FabricMC](https://fabricmc.net/) | Apache-2.0 | Baixado em runtime; não redistribuído aqui. |
| **Java runtime (JRE)** | OpenJDK aarch64-Android: Java 22 do [android-openjdk-build-multiarch](https://github.com/QuestCraftPlusPlus/android-openjdk-build-multiarch); Java 25 OpenJDK stock | GPL-2.0 **com Classpath Exception** | **Sem modificação.** Java 22 baixado em runtime; para MC 26.x, um OpenJDK 25 **sem modificação** é embutido no APK como `JRE-25.zip` (redistribuição permitida pela Classpath Exception). |
| **Mods embutidos na lista** | Modrinth / autores individuais | licença de cada mod | **Não** redistribuídos aqui. `config/mods.json` guarda só **URLs**; o launcher baixa em runtime. |
| **Minecraft: Java Edition** | Mojang / Microsoft | Proprietária (EULA) | **Nunca** incluído. Baixado em runtime com a conta do usuário. |

**Como cumprimos o copyleft:** (1) o código de todas as nossas mudanças é público (em
`src-modified/` e `patches/`) contra commits upstream fixados; (2) o MineQuest é distribuído sob
**GPL-3.0** (ver [LICENSE](LICENSE)), compatível com o GPL-3.0 do Pojlib e o LGPL-3.0 do
Vivecraft/QCXR; (3) os textos de licença upstream são preservados em [LICENSES/](LICENSES/); (4)
as mudanças estão descritas em [docs/CHANGES-vs-upstream.md](docs/CHANGES-vs-upstream.md); (5)
nenhum código/asset do Minecraft nem jars de mods de terceiros são redistribuídos.

> Se você distribuir um APK compilado, inclua uma oferta de fornecer o código-fonte
> correspondente completo — o mais simples é apontar para este repositório + os commits upstream
> fixados em `patches/README.md`.

## Créditos

O MineQuest é uma fina camada de modificações e documentação sobre anos de trabalho de outras
pessoas e times. **Todo o crédito das partes difíceis é deles.** Apoie e dê estrela aos projetos
upstream:

- **QuestCraft** — o port standalone do Minecraft: Java para VR em que o MineQuest se baseia.
  <https://github.com/QuestCraftPlusPlus> · apoie: <https://patreon.com/QuestCraftXR>
- **Pojlib** — a biblioteca launcher/runtime do QuestCraft.
- **PojavLauncher Team** — o renderer thin-wrapper que faz o Java Edition rodar no Android.
- **Vivecraft** — o mod que traz VR roomscale e controles de movimento ao Minecraft.
- **Fabric** — o mod loader e a API sobre os quais tudo roda.
- **Autores dos mods** — Sodium, Lithium, Iris/Indium, Mod Menu, Cloth Config, Jade, AppleSkin,
  Simple Voice Chat, Xaero's Minimap & World Map, EntityCulling, ModernFix, ImmediatelyFast, e
  muitos outros (lista completa em `config/mods.json`).
- **OpenJDK** — o runtime Java aarch64-Android (GPL-2.0 com Classpath Exception).

As modificações e a documentação do MineQuest foram montadas pelo mantenedor do projeto com
**auxílio de IA (pair-programming)**, com o objetivo de rodar as versões mais novas do Minecraft
em VR e documentar o processo para a comunidade — não de substituir ou competir com os projetos
upstream.

## Licença

MineQuest é distribuído sob a **GNU General Public License v3.0** ([LICENSE](LICENSE)),
consistente com o copyleft do Pojlib (GPL-3.0). Vivecraft e o QCXR-XR-Wrapper são LGPL-3.0; seus
textos estão preservados em [LICENSES/](LICENSES/).

## Segurança em VR & sem garantia

VR pode causar enjoo ou desconforto — faça pausas, jogue num espaço livre e siga as diretrizes de
saúde e segurança do Quest. Este software é fornecido "COMO ESTÁ", sem garantia de qualquer tipo,
na extensão permitida por lei (ver a GPL-3.0 em [LICENSE](LICENSE)). Você assume todo o risco ao
instalar e rodar software modificado nos seus próprios dispositivos.

> _Se você é detentor de direitos e acredita que algo aqui está atribuído ou licenciado
> incorretamente, abra uma issue para corrigirmos._

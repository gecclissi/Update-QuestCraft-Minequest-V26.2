"""
Builds a new MineQuest APK from an existing one without the Unity/Pojlib build environment.

Starts from a working MineQuest APK (e.g. the 6.0.1 GitHub release) and only swaps/adds files:
  * assets/lwjgl/lwjgl-glfw-classes.jar  -> Pojlib's LWJGL + the SDL3 bridge classes merged in
    (Pojlib copies this asset to lwjgl3/ and puts it on the game classpath for every version, and
     re-copies it when the asset changes, so MC 26.3+ finds org.lwjgl.sdl without any Java change)
  * mods.json / devmods.json / supportedVersions.json  -> from config/
  * pojlib/coremods/*.jar  -> every Vivecraft / fixed Sodium jar in release-assets/
  * pojlib/sdl3-bridge.jar -> for Pojlib builds that include the Installer.java change
  * lib/arm64-v8a/libshaderc.so, libspirv-cross.so -> shader compilers Minecraft 26.3+ needs even
    on OpenGL (built for Android: see release-assets/quest-natives/README.md); their Java side
    (LWJGL 3.3.3 shaderc/spvc + SPV) is release-assets/quest-lwjgl-extras.jar, merged with the bridge
Every other entry (Unity, IL2CPP, Pojlib dex, natives, JRE-25.zip ...) is copied byte-for-byte.
The old signature is dropped; the result is zipaligned and signed with YOUR keystore.

usage:
  python scripts/repack_apk.py --base MineQuest-6.0.1-selfcontained.apk --out MineQuest-X.apk \
      --keystore path/to/release.jks --alias minequest --pass-file path/to/password.txt \
      --build-tools C:/Android/sdk/build-tools/36.1.0 --java-home path/to/jdk
Keep the keystore and its password OUT of the repository. Losing them means users must
uninstall (and lose their worlds) to install the next update.
"""
import argparse
import glob
import os
import subprocess
import sys
import tempfile
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(HERE)


def merge_into_lwjgl(quest_lwjgl: bytes, extra_jars, out_path: str):
    """Pojlib's LWJGL (3.3.3) + extra classes: the SDL3 bridge and quest-lwjgl-extras.jar
    (LWJGL 3.3.3 shaderc/spvc + MineQuest's SPV), needed by Minecraft 26.3+."""
    zq = zipfile.ZipFile(__import__("io").BytesIO(quest_lwjgl))
    add = {}
    for jar in extra_jars:
        zb = zipfile.ZipFile(jar)
        for n in zb.namelist():
            if not n.endswith("/") and not n.startswith("META-INF/"):
                if n in add:
                    raise SystemExit(f"{n} is in two extra jars")
                add[n] = zb.read(n)
    # an APK built by this script already contains the extras: keep only Pojlib's own part
    keep = [i for i in zq.infolist() if i.filename not in add]
    with zipfile.ZipFile(out_path, "w", zipfile.ZIP_DEFLATED) as zo:
        for it in keep:
            zo.writestr(it, zq.read(it.filename))
        for n, data in add.items():
            zo.writestr(zipfile.ZipInfo(n, date_time=(2026, 1, 1, 0, 0, 0)), data,
                        compress_type=zipfile.ZIP_DEFLATED)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--keystore", required=True)
    ap.add_argument("--alias", required=True)
    ap.add_argument("--pass-file", required=True)
    ap.add_argument("--build-tools", required=True)
    ap.add_argument("--java-home", default=os.environ.get("JAVA_HOME"))
    a = ap.parse_args()

    bt = a.build_tools
    exe = ".exe" if os.name == "nt" else ""
    zipalign = os.path.join(bt, "zipalign" + exe)
    apksigner = os.path.join(bt, "apksigner.bat" if os.name == "nt" else "apksigner")

    src = zipfile.ZipFile(a.base)
    tmp = tempfile.mkdtemp(prefix="mq-repack-")
    merged = os.path.join(tmp, "lwjgl-glfw-classes.jar")
    merge_into_lwjgl(src.read("assets/lwjgl/lwjgl-glfw-classes.jar"),
                     [os.path.join(REPO, "release-assets", "sdl3-bridge.jar"),
                      os.path.join(REPO, "release-assets", "quest-lwjgl-extras.jar")], merged)

    replace = {"assets/lwjgl/lwjgl-glfw-classes.jar": merged}
    for f in ("mods.json", "devmods.json", "supportedVersions.json"):
        replace[f] = os.path.join(REPO, "config", f)
    for jar in glob.glob(os.path.join(REPO, "release-assets", "*.jar")):
        name = os.path.basename(jar)
        if name == "quest-lwjgl-extras.jar":
            continue  # merged into the LWJGL asset above
        target = "pojlib/sdl3-bridge.jar" if name == "sdl3-bridge.jar" else "pojlib/coremods/" + name
        replace[target] = jar
    # native libraries Minecraft 26.3+ needs that Pojlib does not ship (libshaderc.so, libspirv-cross.so)
    for so in glob.glob(os.path.join(REPO, "release-assets", "quest-natives", "arm64-v8a", "*.so")):
        replace["lib/arm64-v8a/" + os.path.basename(so)] = so

    def dropped(n):
        return n.startswith("META-INF/") and (n == "META-INF/MANIFEST.MF" or n.endswith((".SF", ".RSA", ".DSA", ".EC")))

    unsigned = os.path.join(tmp, "unsigned.apk")
    with zipfile.ZipFile(unsigned, "w") as out:
        seen = set()
        for it in src.infolist():
            if dropped(it.filename):
                continue
            data = open(replace[it.filename], "rb").read() if it.filename in replace else src.read(it.filename)
            zi = zipfile.ZipInfo(it.filename, date_time=it.date_time)
            zi.compress_type, zi.external_attr = it.compress_type, it.external_attr
            out.writestr(zi, data)
            seen.add(it.filename)
        for n, p in sorted(replace.items()):
            if n not in seen:
                zi = zipfile.ZipInfo(n, date_time=(2026, 1, 1, 0, 0, 0))
                zi.compress_type = zipfile.ZIP_DEFLATED
                out.writestr(zi, open(p, "rb").read())
                print("added", n)

    aligned = os.path.join(tmp, "aligned.apk")
    subprocess.run([zipalign, "-f", "-P", "16", "4", unsigned, aligned], check=True)
    env = dict(os.environ)
    if a.java_home:
        env["JAVA_HOME"] = a.java_home
        env["PATH"] = os.path.join(a.java_home, "bin") + os.pathsep + env["PATH"]
    subprocess.run([apksigner, "sign", "--ks", a.keystore, "--ks-key-alias", a.alias,
                    "--ks-pass", "file:" + a.pass_file, "--out", a.out, aligned], check=True, env=env)
    subprocess.run([apksigner, "verify", a.out], check=True, env=env)
    print("OK ->", a.out)


if __name__ == "__main__":
    sys.exit(main())

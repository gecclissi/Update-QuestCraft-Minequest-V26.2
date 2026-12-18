"""
PC test harness for the MineQuest SDL3 bridge.

Launches the vanilla Minecraft 26.3+ client on a desktop JVM with Mojang's lwjgl-sdl
(and its SDL3 natives) REMOVED and replaced by:
  * lwjgl-glfw (real GLFW, standing in for Pojlib's emulated GLFW on the Quest)
  * build/sdl3-bridge.jar (LWJGL SDL structs + our GLFW-backed SDL functions)

This is the same substitution Pojlib makes on the headset, so if the game reaches the
title screen and takes keyboard/mouse input here, the bridge logic works.

Offline launch: no Microsoft login (multiplayer disabled). You must own Minecraft: Java Edition.

usage: python run_mc_pc.py --java <jdk25>/bin/java --version-json 26.3.json --libs <dir with
       library jars + client-<ver>.jar> --game-dir <dir> --assets <assets dir> --bridge <sdl3-bridge.jar>
       --glfw <lwjgl-glfw.jar> --glfw-natives <lwjgl-glfw-natives-windows.jar> [--debug] [--timeout S]
"""
import argparse, json, os, platform, subprocess, sys, time

def os_name():
    s = platform.system().lower()
    return "windows" if s.startswith("win") else "osx" if s == "darwin" else "linux"

def allowed(lib):
    rules = lib.get("rules")
    if not rules:
        return True
    ok = False
    for r in rules:
        if "os" in r and r["os"].get("name") != os_name():
            continue
        ok = r["action"] == "allow"
    return ok

def main():
    ap = argparse.ArgumentParser()
    for a in ("java", "version-json", "libs", "game-dir", "assets", "bridge", "glfw", "glfw-natives"):
        ap.add_argument("--" + a, required=True)
    ap.add_argument("--debug", action="store_true")
    ap.add_argument("--fabric-libs", help="dir with Fabric loader jars (from the loader profile json)")
    ap.add_argument("--real-sdl", action="store_true",
                    help="control run: keep Mojang's real SDL3 and do NOT add the bridge/GLFW")
    ap.add_argument("--main-class", help="override main class, e.g. net.fabricmc.loader.impl.launch.knot.KnotClient")
    ap.add_argument("--timeout", type=int, default=0, help="kill the game after N seconds (0 = wait)")
    a = ap.parse_args()
    # the game runs with cwd=game-dir, so every path must be absolute
    for k in ("libs", "game_dir", "assets", "bridge", "glfw", "glfw_natives", "fabric_libs"):
        if getattr(a, k):
            setattr(a, k, os.path.abspath(getattr(a, k)))

    v = json.load(open(a.version_json, encoding="utf-8"))
    cp, skipped = [], []
    for lib in v["libraries"]:
        art = lib.get("downloads", {}).get("artifact")
        if not art or not allowed(lib):
            continue
        name = lib["name"]
        if ":lwjgl-sdl:" in name and not a.real_sdl:   # the whole point: no real SDL3
            skipped.append(name)
            continue
        cp.append(os.path.join(a.libs, art["path"].split("/")[-1]))
    if a.fabric_libs:
        cp = [os.path.join(a.fabric_libs, f) for f in sorted(os.listdir(a.fabric_libs)) if f.endswith(".jar")] + cp
    if not a.real_sdl:
        cp += [a.glfw, a.glfw_natives, a.bridge]
    cp += [os.path.join(a.libs, "client-%s.jar" % v["id"])]
    missing = [p for p in cp if not os.path.exists(p)]
    if missing:
        sys.exit("missing jars:\n  " + "\n  ".join(missing))

    jvm = [a.java, "-Xmx3G", "-Dorg.lwjgl.util.Debug=false", "-Dfile.encoding=UTF-8"]
    if a.debug:
        jvm.append("-Dminequest.sdlbridge.debug=true")
    game = ["--username", "BridgeTest", "--version", v["id"], "--gameDir", a.game_dir,
            "--assetsDir", a.assets, "--assetIndex", v["assetIndex"]["id"],
            "--uuid", "00000000-0000-0000-0000-000000000000", "--accessToken", "0",
            "--userType", "msa", "--versionType", "release", "--width", "1280", "--height", "720"]
    cmd = jvm + ["-cp", os.pathsep.join(cp), a.main_class or v["mainClass"]] + game
    print("removed from classpath:", ", ".join(skipped))
    print("added: glfw + sdl3-bridge; launching", v["id"], flush=True)
    os.makedirs(a.game_dir, exist_ok=True)
    p = subprocess.Popen(cmd, cwd=a.game_dir)
    if a.timeout:
        t = time.time()
        while p.poll() is None and time.time() - t < a.timeout:
            time.sleep(1)
        if p.poll() is None:
            p.terminate()
            print("timeout reached: game terminated by the harness (it was still running)")
            return 0
    return p.wait()

if __name__ == "__main__":
    sys.exit(main())

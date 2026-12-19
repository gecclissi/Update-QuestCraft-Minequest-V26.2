"""
Deep LWJGL check for the Quest: which LWJGL classes can the game actually reach, and do THEY link?

LinkCheck.java only checks the references the game/mods make into LWJGL. A class that exists but
whose own code needs something missing (e.g. a LWJGL 3.4 callback using Callback$Descriptor on the
Quest's 3.3.3 core) slips through. This script:
  1. builds the Quest LWJGL as the APK ships it: Pojlib's jar + the given extra jars;
  2. collects every org/lwjgl class named by the target jars (game, Vivecraft, mods, nested jars);
  3. follows references inside that LWJGL (closure), and
  4. runs LinkCheck on exactly those classes against the merged LWJGL.

usage: python deep_check.py --java <jdk>/bin/java --quest-lwjgl lwjgl-glfw-classes.jar
           --extra sdl3-bridge.jar --extra quest-lwjgl-extras.jar --target client.jar mods/*.jar ...
"""
import argparse
import io
import os
import re
import subprocess
import tempfile
import zipfile

REF = re.compile(rb"org/lwjgl/[A-Za-z0-9_/$]+")
HERE = os.path.dirname(os.path.abspath(__file__))


def class_files(jar_bytes_or_path):
    z = zipfile.ZipFile(jar_bytes_or_path)
    for n in z.namelist():
        if n.endswith(".class") and not n.startswith("META-INF/"):
            yield n, z.read(n)
        elif n.startswith("META-INF/jars/") and n.endswith(".jar"):  # Fabric nested jars
            yield from class_files(io.BytesIO(z.read(n)))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--java", required=True)
    ap.add_argument("--quest-lwjgl", required=True)
    ap.add_argument("--extra", action="append", default=[])
    ap.add_argument("--target", nargs="+", required=True)
    a = ap.parse_args()

    merged = {}
    for jar in [a.quest_lwjgl] + a.extra:
        for n, b in class_files(jar):
            merged[n[:-6]] = b

    roots = set()
    for t in a.target:
        for n, b in class_files(t):
            if n.startswith("org/lwjgl/"):
                continue
            roots.update(m.decode().rstrip("$") for m in REF.findall(b))
    todo = [r for r in roots if r in merged]
    seen = set()
    while todo:
        c = todo.pop()
        if c in seen:
            continue
        seen.add(c)
        for m in REF.findall(merged[c]):
            m = m.decode()
            if m in merged and m not in seen:
                todo.append(m)
    print(f"LWJGL classes reachable from the targets: {len(seen)} (of {len(merged)})")

    tmp = tempfile.mkdtemp(prefix="deepcheck-")
    reach = os.path.join(tmp, "reachable.jar")
    prov = os.path.join(tmp, "merged.jar")
    with zipfile.ZipFile(reach, "w") as z:
        for c in sorted(seen):
            z.writestr(c + ".class", merged[c])
    with zipfile.ZipFile(prov, "w") as z:
        for c, b in merged.items():
            z.writestr(c + ".class", b)
    out = subprocess.run([a.java, os.path.join(HERE, "LinkCheck.java"), "--target", reach,
                          "--provider", prov], capture_output=True, text=True)
    print(out.stdout + out.stderr)


if __name__ == "__main__":
    main()

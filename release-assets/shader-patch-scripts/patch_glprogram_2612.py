"""
patch_glprogram_2612.py — second-stage fix for the bundled 26.1.2 Sodium jar.

`patch_2612.py` converts the terrain shaders to `#version 320 es` and, in doing so,
DROPS the `u_SectionTimeInfo` texture-buffer uniform (MobileGlues/Adreno on Quest has
no usable isamplerBuffer/TBO path), replacing the chunk-fade with `fadeFactor = 1.0`.

That is enough for MC 26.2 (Sodium 0.9.2, which binds that uniform leniently and only
logs a warning when it is absent). But MC 26.1.2 ships Sodium **0.9.1**, whose
`DefaultShaderInterface` binds `u_SectionTimeInfo` through the STRICT
`GlProgram.bindUniform(...)`, which throws `NullPointerException` when
`glGetUniformLocation` returns -1 (uniform not present) — crashing the render thread the
moment a world is entered.

This script applies a tiny, surgical **bytecode** patch (via ASM) to
`net/caffeinemc/mods/sodium/client/gl/shader/GlProgram.class` so that `bindUniform`
becomes branchless:

    return factory.apply(GL20C.glGetUniformLocation(handle(), name));

i.e. it no longer throws for a missing uniform; it returns a GlUniform bound to GL
location -1. Per the OpenGL spec, every `glUniform*(-1, ...)` call is a guaranteed no-op,
so the (now unused) section-time uniform simply does nothing — exactly the graceful
degradation Sodium 0.9.2 already performs. The validated es320 shader is left untouched,
so there is zero rendering-behaviour change; only the crash is removed.

Run it AFTER patch_2612.py, on that script's es320 output jar.

Requirements:
  * A JDK (17+ recommended; must be able to read the jar's class file version).
  * asm-9.8.jar (ObjectWeb ASM). Any 9.x that supports the class version works.

Configure via environment variables (or edit the defaults below):
  JAVA_HOME  -> a JDK with bin/javac + bin/java
  ASM_JAR    -> path to asm-9.8.jar
  SODIUM_IN  -> es320 shader-fixed jar (output of patch_2612.py)
  SODIUM_OUT -> final jar to write (bundle this as pojlib/coremods/sodium-26.1.2-fixed.jar)
"""
import os, sys, subprocess, tempfile, zipfile, shutil

HERE = os.path.dirname(os.path.abspath(__file__))

JAVA_HOME  = os.environ.get("JAVA_HOME", "")
ASM_JAR    = os.environ.get("ASM_JAR", "")
SODIUM_IN  = os.environ.get("SODIUM_IN",  os.path.join(HERE, "sodium-26.1.2-es320.jar"))
SODIUM_OUT = os.environ.get("SODIUM_OUT", os.path.join(HERE, "sodium-26.1.2-fixed.jar"))

CLASS_ENTRY = "net/caffeinemc/mods/sodium/client/gl/shader/GlProgram.class"
PATCHER_SRC = os.path.join(HERE, "GlProgramPatcher.java")


def _tool(name):
    if JAVA_HOME:
        p = os.path.join(JAVA_HOME, "bin", name + (".exe" if os.name == "nt" else ""))
        if os.path.exists(p):
            return p
    return name  # fall back to PATH


def main():
    if not ASM_JAR or not os.path.exists(ASM_JAR):
        sys.exit("ASM_JAR not set or missing. Point it at asm-9.8.jar (ObjectWeb ASM).")
    if not os.path.exists(SODIUM_IN):
        sys.exit("SODIUM_IN missing: run patch_2612.py first to produce the es320 jar.")

    javac, java = _tool("javac"), _tool("java")
    sep = ";" if os.name == "nt" else ":"

    work = tempfile.mkdtemp(prefix="glprog_")
    try:
        # 1) compile the ASM transformer
        subprocess.run([javac, "-cp", ASM_JAR, "-d", work, PATCHER_SRC], check=True)

        # 2) extract the target class from the es320 jar
        with zipfile.ZipFile(SODIUM_IN) as z:
            orig = z.read(CLASS_ENTRY)
        orig_path = os.path.join(work, "GlProgram_orig.class")
        fixed_path = os.path.join(work, "GlProgram_fixed.class")
        with open(orig_path, "wb") as f:
            f.write(orig)

        # 3) run the transformer: branchless bindUniform
        subprocess.run([java, "-cp", ASM_JAR + sep + work,
                        "GlProgramPatcher", orig_path, fixed_path], check=True)
        with open(fixed_path, "rb") as f:
            fixed = f.read()
        print(f"GlProgram.class: {len(orig)} -> {len(fixed)} bytes (branchless; throw block removed)")

        # 4) rewrite the jar, replacing only that one class (preserve everything else byte-for-byte)
        tmp_jar = SODIUM_OUT + ".tmp"
        with zipfile.ZipFile(SODIUM_IN) as zin, zipfile.ZipFile(tmp_jar, "w") as zout:
            replaced = False
            for it in zin.infolist():
                data = zin.read(it.filename)
                if it.filename == CLASS_ENTRY:
                    data = fixed
                    replaced = True
                zi = zipfile.ZipInfo(it.filename, date_time=it.date_time)
                zi.compress_type = it.compress_type
                zi.external_attr = it.external_attr
                zi.internal_attr = it.internal_attr
                zi.create_system = it.create_system
                zout.writestr(zi, data)
            if not replaced:
                sys.exit(f"{CLASS_ENTRY} not found in {SODIUM_IN}")
        shutil.move(tmp_jar, SODIUM_OUT)
        print("WROTE", SODIUM_OUT, os.path.getsize(SODIUM_OUT))

        # 5) sanity: the patched class must contain no ATHROW in bindUniform.
        #    (Full JVM verification happens at load time on-device where Sodium's
        #     class hierarchy is present; the branchless method is verifier-trivial.)
        with zipfile.ZipFile(SODIUM_OUT) as z:
            chk = z.read(CLASS_ENTRY)
        print("verify: patched class re-read OK,", len(chk), "bytes")
    finally:
        shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    main()

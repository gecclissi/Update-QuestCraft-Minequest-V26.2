import zipfile, io, os, sys

# Stock Sodium 0.9.2-alpha.4 jar for MC 26.2 (download from Modrinth). Override via argv or env:
#   python patch_262.py [SRC.jar] [OUT.jar]   (or set SODIUM_SRC / SODIUM_OUT)
#
# Reproduces the shipped release-assets/sodium-26.2-fixed.jar byte-for-byte:
#   1. "#version 330 core" -> "#version 320 es" + default precisions (vsh + fsh)
#   2. drop the chunk fade-in (isamplerBuffer u_SectionTimeInfo + texelFetch) -> fadeFactor = 1.0
#   3. explicit vec3() for uvec3 * float in _get_draw_translation (vsh)
#   4. explicit vec3() for uvec3 * float in _vert_init (chunk_vertex.glsl)
# (Earlier versions of this script only did step 2.)
_HERE = os.path.dirname(os.path.abspath(__file__))
SRC = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("SODIUM_SRC", os.path.join(_HERE, "Sodium262-stock.jar"))
OUT = sys.argv[2] if len(sys.argv) > 2 else os.environ.get("SODIUM_OUT", os.path.join(_HERE, "sodium-26.2-fixed.jar"))

VSH = "assets/sodium/shaders/blocks/block_layer_opaque.vsh"
FSH = "assets/sodium/shaders/blocks/block_layer_opaque.fsh"
GLSL = "assets/sodium/shaders/include/chunk_vertex.glsl"

VER_OLD = "#version 330 core\n"
VER_NEW = "#version 320 es\nprecision highp float;\nprecision highp int;\n"

EDITS = {
    VSH: [
        (VER_OLD, VER_NEW),
        ("uniform isamplerBuffer u_SectionTimeInfo;\n", ""),
        ("    return _get_relative_chunk_coord(pos) * vec3(16.0);",
         "    return vec3(_get_relative_chunk_coord(pos)) * vec3(16.0);"),
        ("""    int chunkId = int(_draw_id);
    int chunkFade = texelFetch(u_SectionTimeInfo, int((u_RegionID * 256u) + uint(chunkId))).r;
    int fadeTime = u_CurrentTime - chunkFade;
    float elapsed = float(fadeTime);
    float fade = clamp(float(u_CurrentTime - chunkFade) * u_FadePeriodInv, 0.0, 1.0);
    fadeFactor = (chunkFade < 0) ? 1.0 : fade;
""", "    fadeFactor = 1.0;\n"),
    ],
    FSH: [(VER_OLD, VER_NEW)],
    GLSL: [
        ("    _vert_position = (_deinterleave_u20x3(a_Position) * VERTEX_SCALE) + VERTEX_OFFSET;",
         "    _vert_position = (vec3(_deinterleave_u20x3(a_Position)) * VERTEX_SCALE) + VERTEX_OFFSET;"),
    ],
}

z = zipfile.ZipFile(SRC)
patched = {}
for name, edits in EDITS.items():
    text = z.read(name).decode("utf-8")
    for old, new in edits:
        assert text.count(old) == 1, f"{name}: expected exactly one match for {old.splitlines()[0]!r}"
        text = text.replace(old, new)
    patched[name] = text.encode("utf-8")
assert b"samplerBuffer" not in patched[VSH] and b"u_SectionTimeInfo" not in patched[VSH]

# write new jar with patched shaders (everything else byte-for-byte)
zout = zipfile.ZipFile(OUT, "w")
for it in z.infolist():
    data = patched.get(it.filename, z.read(it.filename))
    zi = zipfile.ZipInfo(it.filename, date_time=it.date_time)
    zi.compress_type = it.compress_type
    zi.external_attr = it.external_attr
    zout.writestr(zi, data)
zout.close(); z.close()
print("WROTE", OUT, os.path.getsize(OUT))

import zipfile, os, sys

# Stock Sodium 0.9.1 jar for MC 26.1.2 (download from Modrinth). Override via argv or env:
#   python patch_2612.py [SRC.jar] [OUT.jar]   (or set SODIUM_SRC / SODIUM_OUT)
_HERE = os.path.dirname(os.path.abspath(__file__))
SRC = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("SODIUM_SRC", os.path.join(_HERE, "Sodium2612-stock.jar"))
OUT = sys.argv[2] if len(sys.argv) > 2 else os.environ.get("SODIUM_OUT", os.path.join(_HERE, "sodium-26.1.2-es320.jar"))

VSH = "assets/sodium/shaders/blocks/block_layer_opaque.vsh"
FSH = "assets/sodium/shaders/blocks/block_layer_opaque.fsh"
GLSL = "assets/sodium/shaders/include/chunk_vertex.glsl"

VER_OLD = "#version 330 core\n"
VER_NEW = "#version 320 es\nprecision highp float;\nprecision highp int;\n"

UNIFORM_LINE = "uniform isamplerBuffer u_SectionTimeInfo;\n"

TRANS_OLD = "    return _get_relative_chunk_coord(pos) * vec3(16.0);"
TRANS_NEW = "    return vec3(_get_relative_chunk_coord(pos)) * vec3(16.0);"

FADE_OLD = """    int chunkId = int(_draw_id);
    int chunkFade = texelFetch(u_SectionTimeInfo, int((u_RegionID * 256u) + uint(chunkId))).r;
    int fadeTime = u_CurrentTime - chunkFade;
    float elapsed = float(fadeTime);
    float fade = clamp(float(u_CurrentTime - chunkFade) * u_FadePeriodInv, 0.0, 1.0);
    fadeFactor = (chunkFade < 0) ? 1.0 : fade;
"""
FADE_NEW = "    fadeFactor = 1.0;\n"

GLSL_OLD = "    _vert_position = (_deinterleave_u20x3(a_Position) * VERTEX_SCALE) + VERTEX_OFFSET;"
GLSL_NEW = "    _vert_position = (vec3(_deinterleave_u20x3(a_Position)) * VERTEX_SCALE) + VERTEX_OFFSET;"


def patch_vsh(src):
    assert src.startswith(VER_OLD), "vsh: version header mismatch"
    src = src.replace(VER_OLD, VER_NEW, 1)
    assert UNIFORM_LINE in src, "vsh: uniform line not found"
    src = src.replace(UNIFORM_LINE, "", 1)
    assert TRANS_OLD in src, "vsh: translation line not found"
    src = src.replace(TRANS_OLD, TRANS_NEW, 1)
    assert FADE_OLD in src, "vsh: fade block not found"
    src = src.replace(FADE_OLD, FADE_NEW, 1)
    assert "samplerBuffer" not in src and "texelFetch" not in src and "u_SectionTimeInfo" not in src
    return src


def patch_fsh(src):
    assert src.startswith(VER_OLD), "fsh: version header mismatch"
    return src.replace(VER_OLD, VER_NEW, 1)


def patch_glsl(src):
    assert GLSL_OLD in src, "glsl: deinterleave line not found"
    return src.replace(GLSL_OLD, GLSL_NEW, 1)


z = zipfile.ZipFile(SRC)
patched = {
    VSH: patch_vsh(z.read(VSH).decode("utf-8")),
    FSH: patch_fsh(z.read(FSH).decode("utf-8")),
    GLSL: patch_glsl(z.read(GLSL).decode("utf-8")),
}

zout = zipfile.ZipFile(OUT, "w")
for it in z.infolist():
    data = z.read(it.filename)
    if it.filename in patched:
        data = patched[it.filename].encode("utf-8")
    zi = zipfile.ZipInfo(it.filename, date_time=it.date_time)
    zi.compress_type = it.compress_type
    zi.external_attr = it.external_attr
    zout.writestr(zi, data)
zout.close(); z.close()
print("WROTE", OUT, os.path.getsize(OUT))

# verify
zc = zipfile.ZipFile(OUT)
for f in (VSH, FSH, GLSL):
    t = zc.read(f).decode("utf-8")
    print("---", f, "---")
    print("  starts 320es:", t.startswith("#version 320 es"))
    if f == VSH:
        print("  fadeFactor=1.0:", "fadeFactor = 1.0;" in t)
        print("  no samplerBuffer:", "samplerBuffer" not in t)
        print("  vec3 cast:", "vec3(_get_relative_chunk_coord" in t)
    if f == GLSL:
        print("  vec3 deinterleave:", "vec3(_deinterleave_u20x3" in t)

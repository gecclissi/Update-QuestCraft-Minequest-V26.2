"""
Sodium 0.9.4 (MC 26.3 / 26.4 / 26.4.1) -> GLSL ES 3.20 terrain shaders for the Quest.

Same four fixes as the shipped sodium-26.2-fixed.jar (Sodium 0.9.2), adapted to 0.9.4's
rewritten shaders:
  1. (dropped for 26.3+) the version lines stay desktop GLSL. MC 26.3+ runs every shader through
     shaderc -> SPIR-V -> SPIRV-Cross itself (GlPipelineRecompiler); a "#version 320 es" source
     comes out with an invalid "es" version line that the Adreno driver rejects
     ("Unsupported or invalid OpenGL ES version"), which crashed the game on world load.
  2. drop the chunk fade-in: remove the isamplerBuffer u_SectionTimeInfo uniform and its
     texelFetch, set v_fadeFactor = 1.0  (texture buffers are what broke terrain on MobileGlues)
  3. explicit vec3() for uvec3 * float in _get_draw_translation   (no implicit conversions in ES)
  4. explicit vec3() for uvec3 * float in _vert_init (chunk_vertex.glsl)

Every replacement must match exactly once, so a future Sodium change fails loudly instead of
producing a half-patched jar.

usage: python patch_26x_094.py SRC.jar OUT.jar      (stock Sodium 0.9.4 for 26.3 or 26.4 from Modrinth)
"""
import os
import sys
import zipfile

VSH = "assets/sodium/shaders/blocks/block_layer_opaque.vsh"
FSH = "assets/sodium/shaders/blocks/block_layer_opaque.fsh"
GLSL = "assets/sodium/shaders/include/chunk_vertex.glsl"


EDITS = {
    VSH: [
        ("uniform isamplerBuffer u_SectionTimeInfo;\n", ""),
        ("    return _get_relative_chunk_coord(pos) * vec3(16.0);",
         "    return vec3(_get_relative_chunk_coord(pos)) * vec3(16.0);"),
        ("""    int chunkId = int(_draw_id);
    int chunkFade = texelFetch(u_SectionTimeInfo, int((u_RegionID * 256u) + uint(chunkId))).r;
    float fade = clamp(float(u_CurrentTime - chunkFade) * u_FadePeriodInv, 0.0, 1.0);
    v_fadeFactor = (chunkFade < 0) ? 1.0 : fade;
""", "    v_fadeFactor = 1.0;\n"),
    ],
    FSH: [
    ],
    GLSL: [
        ("    _vert_position = (_deinterleave_u20x3(a_Position) * VERTEX_SCALE) + VERTEX_OFFSET;",
         "    _vert_position = (vec3(_deinterleave_u20x3(a_Position)) * VERTEX_SCALE) + VERTEX_OFFSET;"),
    ],
}


def patch(text, name):
    for old, new in EDITS[name]:
        n = text.count(old)
        if n != 1:
            raise SystemExit(f"{name}: expected 1 match, found {n}: {old.splitlines()[0]!r}")
        text = text.replace(old, new)
    if name == VSH:
        for gone in ("samplerBuffer", "u_SectionTimeInfo"):
            assert gone not in text, gone
    if "#version 320 es" in text:
        raise SystemExit(f"{name}: GLSL ES #version breaks MC 26.3+ (see fix 1)")
    return text


def main():
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    src, out = sys.argv[1], sys.argv[2]
    with zipfile.ZipFile(src) as z, zipfile.ZipFile(out, "w") as zout:
        for it in z.infolist():
            data = z.read(it.filename)
            if it.filename in EDITS:
                data = patch(data.decode("utf-8"), it.filename).encode("utf-8")
                print("patched", it.filename)
            zi = zipfile.ZipInfo(it.filename, date_time=it.date_time)
            zi.compress_type = it.compress_type
            zi.external_attr = it.external_attr
            zout.writestr(zi, data)
    print("WROTE", out, os.path.getsize(out))


if __name__ == "__main__":
    main()

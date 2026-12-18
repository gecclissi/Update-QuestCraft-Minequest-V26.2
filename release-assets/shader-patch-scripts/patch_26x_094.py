"""
Sodium 0.9.4 (MC 26.3 / 26.4 / 26.4.1) -> GLSL ES 3.20 terrain shaders for the Quest.

Same four fixes as the shipped sodium-26.2-fixed.jar (Sodium 0.9.2), adapted to 0.9.4's
rewritten shaders:
  1. version line(s) -> "#version 320 es" + default precisions
     (0.9.4: vertex "#version 330" + "#extension GL_ARB_separate_shader_objects : require",
      fragment "#version 460 core"; the extension does not exist in GLSL ES)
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

ES_HEADER = "#version 320 es\nprecision highp float;\nprecision highp int;\n"

EDITS = {
    VSH: [
        ("#version 330\n#extension GL_ARB_separate_shader_objects : require\n", ES_HEADER),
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
        ("#version 460 core\n", ES_HEADER),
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
        for gone in ("samplerBuffer", "u_SectionTimeInfo", "GL_ARB_separate_shader_objects"):
            assert gone not in text, gone
    if "#version 330" in text or "#version 460" in text:
        raise SystemExit(f"{name}: desktop #version left")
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

import zipfile, io, os, sys

# Stock Sodium 0.9.2 jar for MC 26.2 (download from Modrinth). Override via argv or env:
#   python patch_262.py [SRC.jar] [OUT.jar]   (or set SODIUM_SRC / SODIUM_OUT)
_HERE = os.path.dirname(os.path.abspath(__file__))
SRC = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("SODIUM_SRC", os.path.join(_HERE, "Sodium262-stock.jar"))
OUT = sys.argv[2] if len(sys.argv) > 2 else os.environ.get("SODIUM_OUT", os.path.join(_HERE, "sodium-26.2-fixed.jar"))
SH  = "assets/sodium/shaders/blocks/block_layer_opaque.vsh"

z = zipfile.ZipFile(SRC)
src = z.read(SH).decode("utf-8")

uniform_line = "uniform isamplerBuffer u_SectionTimeInfo;\n"
assert uniform_line in src, "uniform line not found"
src2 = src.replace(uniform_line, "")

fade_block = """    int chunkId = int(_draw_id);
    int chunkFade = texelFetch(u_SectionTimeInfo, int((u_RegionID * 256u) + uint(chunkId))).r;
    int fadeTime = u_CurrentTime - chunkFade;
    float elapsed = float(fadeTime);
    float fade = clamp(float(u_CurrentTime - chunkFade) * u_FadePeriodInv, 0.0, 1.0);
    fadeFactor = (chunkFade < 0) ? 1.0 : fade;
"""
assert fade_block in src2, "fade block not found"
src2 = src2.replace(fade_block, "    fadeFactor = 1.0;\n")

assert "samplerBuffer" not in src2 and "texelFetch" not in src2 and "u_SectionTimeInfo" not in src2
print("=== patched shader ===")
print(src2)

# write new jar with patched shader
zout = zipfile.ZipFile(OUT, "w")
for it in z.infolist():
    data = z.read(it.filename)
    if it.filename == SH:
        data = src2.encode("utf-8")
    zi = zipfile.ZipInfo(it.filename, date_time=it.date_time)
    zi.compress_type = it.compress_type
    zi.external_attr = it.external_attr
    zout.writestr(zi, data)
zout.close(); z.close()
print("WROTE", OUT, os.path.getsize(OUT))

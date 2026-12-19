# quest-natives (arm64-v8a)

Native libraries added to the APK's `lib/arm64-v8a/` by `scripts/repack_apk.py`.
All built with Android NDK 27.0.12077973 (arm64-v8a, 16 KB page alignment).

| File | Source | Why |
|---|---|---|
| `libmobileglues.so` | [MobileGlues](https://github.com/MobileGL-Dev/MobileGlues) commit `e341beb` (v2.0.1), unmodified. LGPL-2.1. | Replaces the older MobileGlues of the 6.0.1 APK. The old one broke the fragment shaders MC 26.3+ produces (`'_uniform' : undeclared identifier`: no text, GUI, terrain). |
| `libshaderc.so` | shaderc from the NDK (`sources/third_party/shaderc`) + `quest-lwjgl/shaderc-patch/ndk27-shaderc-minequest.patch` | MC 26.3+ compiles every OpenGL shader through shaderc (LWJGL `org.lwjgl.util.shaderc`). |
| `libspirv-cross.so` | SPIRV-Cross commit `6c09849` (the one LWJGL 3.4.3 uses) + `quest-lwjgl/spirv-cross-soname.patch` | MC 26.3+ turns the SPIR-V back into GLSL through LWJGL `org.lwjgl.util.spvc`. |

## Rebuilding MobileGlues

```
git clone https://github.com/MobileGL-Dev/MobileGlues && cd MobileGlues && git checkout e341beb
git submodule update --init --depth 1 MobileGlues-cpp/3rdparty/glslang MobileGlues-cpp/3rdparty/SPIRV-Cross \
    MobileGlues-cpp/3rdparty/xxhash MobileGlues-cpp/include/ska
cmake -S MobileGlues-cpp -B build -G Ninja -DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DANDROID_STL=c++_static -DCMAKE_BUILD_TYPE=Release \
    "-DCMAKE_SHARED_LINKER_FLAGS=-Wl,-z,max-page-size=16384"
cmake --build build
llvm-strip --strip-unneeded -o libmobileglues.so build/libmobileglues.so
```

SHA-256 sums are in `../SHA256SUMS.txt`.

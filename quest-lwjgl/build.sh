#!/usr/bin/env bash
# Builds release-assets/quest-lwjgl-extras.jar: what Minecraft 26.3+ needs on top of the
# LWJGL 3.3.3 core that Pojlib ships on the Quest (besides the SDL3 bridge):
#   * LWJGL 3.3.3 shaderc + spvc Java bindings (official, Maven Central; same version as the core)
#   * LWJGL 3.3.3 vulkan struct/function classes, WITHOUT org.lwjgl.vulkan.VK: they replace the
#     empty Vulkan stubs of the Quest jar (MC 26.3 reads struct offsets like
#     VkPhysicalDeviceProperties2.PNEXT at startup and crashed on the stubs); with VK missing the
#     game still finds no Vulkan loader and falls back to OpenGL, as before
#   * src/: MineQuest classes compiled against the Quest's core:
#       org.lwjgl.util.shaderc.SPV          (LWJGL 3.4 class Minecraft 26.4+ uses; SPIRV-Tools API)
#       org.lwjgl.sdl.SDL_LogOutputFunction(I) (3.4 callback rewritten in 3.3.3 libffi style)
# The native side (libshaderc.so, libspirv-cross.so) is in ../release-assets/quest-natives.
#
#   JAVA_HOME=/path/to/jdk QUEST_LWJGL=/path/to/lwjgl-glfw-classes.jar ./build.sh
# QUEST_LWJGL = assets/lwjgl/lwjgl-glfw-classes.jar extracted from a MineQuest/QuestCraft APK.
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?set JAVA_HOME}"
: "${QUEST_LWJGL:?set QUEST_LWJGL to the Quest LWJGL jar (assets/lwjgl/lwjgl-glfw-classes.jar from the APK)}"
JAVAC="$JAVA_HOME/bin/javac"; JAR="$JAVA_HOME/bin/jar"
V=3.3.3
mkdir -p deps
for a in lwjgl-shaderc lwjgl-spvc lwjgl-vulkan; do
  [ -f "deps/$a-$V.jar" ] || curl -fsSL -o "deps/$a-$V.jar" "https://repo1.maven.org/maven2/org/lwjgl/$a/$V/$a-$V.jar"
done
SEP=":"; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";";; esac
rm -rf build && mkdir -p build/classes build/jar
"$JAVAC" --release 17 -nowarn -encoding UTF-8 -cp "$QUEST_LWJGL${SEP}deps/lwjgl-shaderc-$V.jar" \
  -d build/classes $(find src -name '*.java')
(cd build/jar && "$JAR" xf ../../deps/lwjgl-shaderc-$V.jar && "$JAR" xf ../../deps/lwjgl-spvc-$V.jar \
  && "$JAR" xf ../../deps/lwjgl-vulkan-$V.jar)
rm -rf build/jar/META-INF build/jar/org/lwjgl/vulkan/VK.class
cp -r build/classes/. build/jar/
"$JAR" cf ../release-assets/quest-lwjgl-extras.jar -C build/jar .
echo "OK -> ../release-assets/quest-lwjgl-extras.jar"

#!/usr/bin/env bash
# Builds sdl3-bridge.jar: the official LWJGL lwjgl-sdl classes (structs, callbacks, constants)
# with the SDL *function* classes replaced by GLFW-backed implementations.
#
#   JAVA_HOME=/path/to/jdk-25 ./build.sh
#
# Output: build/sdl3-bridge.jar
set -euo pipefail
cd "$(dirname "$0")"

: "${JAVA_HOME:?set JAVA_HOME to a JDK 24+ (java.lang.classfile is needed by the generator)}"
JAVA="$JAVA_HOME/bin/java"; JAVAC="$JAVA_HOME/bin/javac"; JAR="$JAVA_HOME/bin/jar"
LWJGL=3.4.3
MAVEN=https://repo1.maven.org/maven2/org/lwjgl

# SDL classes whose functions we reimplement (every one Minecraft 26.3+ calls into).
REPLACED="SDL SDLClipboard SDLError SDLEvents SDLHints SDLInit SDLKeyboard SDLLog SDLMessageBox \
SDLMisc SDLMouse SDLPixels SDLPlatform SDLProperties SDLStdinc SDLSurface SDLTimer SDLVideo SDLVulkan"

mkdir -p deps
for a in lwjgl lwjgl-glfw lwjgl-opengl lwjgl-sdl lwjgl-vulkan; do
  f="deps/$a-$LWJGL.jar"
  [ -f "$f" ] || curl -fsSL -o "$f" "$MAVEN/$a/$LWJGL/$a-$LWJGL.jar"
done
CP="deps/lwjgl-$LWJGL.jar;deps/lwjgl-glfw-$LWJGL.jar;deps/lwjgl-opengl-$LWJGL.jar;deps/lwjgl-sdl-$LWJGL.jar;deps/lwjgl-vulkan-$LWJGL.jar"
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) ;; *) CP="${CP//;/:}";; esac

rm -rf build && mkdir -p build/gen build/classes build/jar
"$JAVA" GenSkeletons.java "deps/lwjgl-sdl-$LWJGL.jar" bodies build/gen $REPLACED

"$JAVAC" --release 21 -nowarn -encoding UTF-8 -cp "$CP" -d build/classes \
  $(find build/gen src -name '*.java')

# official lwjgl-sdl classes, minus the replaced function classes (and their nested classes)
(cd build/jar && "$JAR" xf "../../deps/lwjgl-sdl-$LWJGL.jar")
rm -rf build/jar/META-INF/versions build/jar/module-info.class
for c in $REPLACED; do rm -f "build/jar/org/lwjgl/sdl/$c.class" build/jar/org/lwjgl/sdl/"$c"\$*.class; done
# LWJGL 3.4 callback classes Minecraft uses, which need Callback$Descriptor (missing from the Quest's
# LWJGL 3.3.3 core): rewritten in 3.3.3 style in ../quest-lwjgl (shipped in quest-lwjgl-extras.jar)
OVERRIDDEN="SDL_LogOutputFunction SDL_LogOutputFunctionI"
for c in $OVERRIDDEN; do rm -f "build/jar/org/lwjgl/sdl/$c.class" build/jar/org/lwjgl/sdl/"$c"\$*.class; done
cp -r build/classes/. build/jar/

cat > build/MANIFEST.MF <<EOF
Manifest-Version: 1.0
Implementation-Title: MineQuest SDL3 bridge (LWJGL lwjgl-sdl $LWJGL structs + GLFW-backed functions)
EOF
"$JAR" cfm build/sdl3-bridge.jar build/MANIFEST.MF -C build/jar .
echo "OK -> build/sdl3-bridge.jar ($(du -k build/sdl3-bridge.jar | cut -f1) KB)"

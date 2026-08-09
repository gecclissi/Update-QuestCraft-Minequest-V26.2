The bundled coreMod jars go here at build time:
  pojlib/coremods/vivecraft-26.2-VR.jar
  pojlib/coremods/vivecraft-26.1.2-VR.jar
  pojlib/coremods/sodium-26.2-fixed.jar     (GLSL ES 320 terrain-shader fix)
  pojlib/coremods/sodium-26.1.2-fixed.jar   (GLSL ES 320 terrain-shader fix + GlProgram bindUniform bytecode patch)
They are large binaries shipped in the repo's release-assets/ folder (copy them here before building).
The bundled JRE-25.zip (Java 25 for MC 26.x) goes one level up, at src/main/resources/JRE-25.zip.

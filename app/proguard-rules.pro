# Spark Vision Phase 1 — keep debug symbols for OpenGL / Camera diagnostics
-keepattributes SourceFile,LineNumberTable
-keep class com.feathertech.sparkvision.core.renderer.** { *; }
-keep class com.feathertech.sparkvision.core.camera.** { *; }

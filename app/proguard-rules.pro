# Reglas propias de JDCT Reproductor.
# Media3, Compose y coroutines traen sus propias reglas.
-keep class com.jdct.reproductor.playback.PlaybackService { *; }
-keep class com.jdct.reproductor.widget.** { *; }

# Whisper: el puente nativo debe conservar su nombre
-keep class com.jdct.reproductor.ai.WhisperNative { *; }

# Descargar (NewPipeExtractor): usa reflexión y Rhino para leer YouTube
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-keep class com.grack.nanojson.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn javax.script.**
-dontwarn java.beans.**
-dontwarn jdk.dynalink.**
-dontwarn com.google.re2j.**
-dontwarn javax.annotation.**

# jaudiotagger (etiquetas de los M4A descargados)
-keep class org.jaudiotagger.** { *; }
-dontwarn org.jaudiotagger.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.swing.**

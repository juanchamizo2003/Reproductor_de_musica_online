# Música — Reproductor de música online

Reproductor para Android con biblioteca de música local y búsqueda en línea. Permite descargar canciones como audio o como video, ver videos, cantar con karaoke y personalizar el reproductor.

## APK

La última versión compilada es [apk/Musica-9.2.apk](apk/Musica-9.2.apk) (versión 9.2).

- Funciona desde Android 8.0.
- Sirve para celulares de 64 y de 32 bits.

## Compilar

Se necesita JDK 17 y el SDK de Android con el NDK 27.2.12479018.

```
git clone --recursive https://github.com/juanchamizo2003/Reproductor_de_musica_online
./gradlew assembleRelease
```

`third_party/whisper.cpp` es un submódulo. La firma de la versión release se toma de `keystore/keystore.properties`, que no está en el repositorio.

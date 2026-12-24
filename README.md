# Música — Reproductor de música online

Reproductor para Android con biblioteca de música local y búsqueda en línea. Permite descargar canciones como audio o como video, ver videos, cantar con karaoke y personalizar el reproductor.

## APK

La última versión es la 10.0: [apk/Musica-10.0.apk](apk/Musica-10.0.apk). También está en [Releases](https://github.com/juanchamizo2003/Reproductor_de_musica_online/releases/latest).

- Funciona desde Android 8.0.
- Sirve para celulares de 64 y de 32 bits.
- Desde la 10.0, la app avisa sola cuando sale una versión nueva (Ajustes › Buscar actualizaciones) y la instala encima sin borrar nada.

## Novedades de la 10.0

- Despertador con música: empieza bajito y sube en un minuto.
- Android Auto: favoritas, recientes, más escuchadas y tus listas en la pantalla del carro.
- Búsqueda por voz en Biblioteca y en Descargar.
- Importar listas y álbumes de Spotify pegando o compartiendo el enlace.
- Mezclas «Para cada momento»: novedades de tus artistas, descubrir, para entrenar y para dormir. Lista automática «Tus olvidadas».
- Tu año en música, con imagen para compartir.
- Historial día por día y «Guardar como lista» en la cola.
- Compartir una canción con enlace o código QR.
- Con Wi-Fi guarda completas tus favoritas y tu biblioteca en línea para escucharlas sin internet.
- Registro de errores para enviar desde Ajustes.
- En celulares con poca memoria empieza con el reproductor «Simple» y prepara menos canciones por adelantado.
- En tabletas se puede usar acostada.

## Compilar

Se necesita JDK 17 y el SDK de Android con el NDK 27.2.12479018.

```
git clone --recursive https://github.com/juanchamizo2003/Reproductor_de_musica_online
./gradlew assembleRelease
```

`third_party/whisper.cpp` es un submódulo. La firma de la versión release se toma de `keystore/keystore.properties`, que no está en el repositorio.

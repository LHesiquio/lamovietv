# LaMovie TV (Android TV)

App nativa Android TV no oficial para explorar y reproducir el catálogo de lamovie.org. Sin login/registro; favoritos guardados localmente.

## Qué hace
- **Inicio estilo lamovie.org**: sidebar con navegación (Inicio, Películas, Series, Animes, Próximamente, Favoritos), header con logo, buscador y acceso a Ajustes, hero con slider destacado + miniaturas y filas por sección (Películas recién añadidas, Series recién añadidas, Series actualizadas, Animes recién añadidos, Próximamente). Cada fila pagina de 21 en 21 al desplazarse.
- **Tarjetas** con clasificación, idiomas, badge TMDB + rating, año, título y título original. Mantener pulsado (o tecla MENÚ) alterna favorito.
- **Películas / Series / Animes / Próximamente**: cuadrícula paginada (21 por página).
- **Búsqueda** (>=3 letras, paginada).
- **Detalle** con póster, backdrop, título original, metadatos (fecha, géneros, rating, votos, duración, idiomas), sinopsis y episodios/temporadas para series y animes.
- **Reproducción nativa** con ExoPlayer/Media3 (HLS/MP4 a la máxima calidad disponible): un WebView oculto resuelve el stream del embed y ExoPlayer lo reproduce en pantalla completa; si ningún embed se resuelve, cae al reproductor WebView anterior como respaldo.
- **Favoritos locales** (SharedPreferences).
- **Caché acotada**: imágenes/HTTP con tope (Coil/OkHttp) y el caché del WebView se limpia al salir del reproductor. Botón "Borrar caché" en Ajustes.
- `endpoints.json` (versión 2) empaquetado + override descargable (botón "Actualizar endpoints"). El override solo se usa si su versión es >= a la empaquetada. Botón "Buscar actualización de la app" abre el último release de GitHub.

## Actualizaciones (repo configurado)
`app/src/main/assets/endpoints.json` apunta a `LHesiquio/lamovietv`:
- `endpoints_url`: `https://raw.githubusercontent.com/LHesiquio/lamovietv/main/app/src/main/assets/endpoints.json`
- `releases_url`: `https://api.github.com/repos/LHesiquio/lamovietv/releases/latest`

Si haces fork, cambia `LHesiquio/lamovietv` por tu `usuario/repo`.

## Build / probar
Requiere JDK 17 + Android SDK (platform 34).

```bash
# con Android Studio: abrir la carpeta y correr en un dispositivo/AVD Android TV
# o con SDK instalado:
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Para TV real: activar depuración por red/ADB en la TV y `adb connect <ip>:5555`.

## Licencia
El código de este proyecto se distribuye bajo la licencia **MIT** (ver [`LICENSE`](LICENSE)).

La fuente **Work Sans** incluida en `app/src/main/res/font/` está bajo la **SIL Open Font License 1.1** (ver [`licenses/WorkSans-OFL.txt`](licenses/WorkSans-OFL.txt)).

### Aviso
Proyecto personal/no oficial, sin relación ni respaldo de lamovie.org ni de los titulares de sus contenidos. El nombre, logotipo, catálogo, marcas y contenido mostrado pertenecen a sus respectivos dueños. La API usada no es pública/oficial; si cambian rutas, actualiza `endpoints.json` (o el override desde Ajustes). Los embeds son de terceros; la app intenta resolverlos automáticamente y usa el reproductor WebView como respaldo. `search` requiere >= 3 caracteres (limitación de la API).

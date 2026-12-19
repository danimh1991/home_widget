# Compilación Android

Requisitos: Node.js 24, npm, JDK 21, Android SDK 36 y acceso a Maven Central/Google Maven.

```powershell
npm ci --ignore-scripts --workspaces=false
cd android
./gradlew.bat testDebugUnitTest assembleDebug
```

La APK queda en `app/build/outputs/apk/debug/`. Para release cree `signing.properties` (excluido de Git) con `storeFile`, `storePassword`, `keyAlias` y `keyPassword`, coloque el keystore fuera del repositorio o en `android/app/` ignorado y ejecute `assembleRelease`. Use siempre la misma clave: Android rechazará una actualización con firma diferente.


## Iconos MDI

Gradle ejecuta `generateMdi` antes de compilar. El generador comprueba que las versiones y los códigos de los dos paquetes coincidan. Para actualizar, ejecute en la raíz `npm install --save-dev --save-exact @mdi/font@VERSION @mdi/svg@VERSION` con la misma versión publicada en ambos paquetes. Versione ambos manifiestos de npm y ejecute las pruebas Android.

`@mdi/font` proporciona la fuente TTF para Canvas. `@mdi/svg` aporta los alias de meta.json durante la compilación. Se descartó `@mdi/js` porque sus rutas SVG exigirían convertirlas o interpretarlas en Android. La APK incluye la fuente, el índice de nombres y las licencias, sin los SVG ni un motor JavaScript. Consulte el [catálogo de Pictogrammers](https://pictogrammers.com/library/mdi/).

Los nombres oficiales prevalecen frente a los alias. Para alias compartidos se conserva la primera entrada del catálogo. Use `IconCatalog.bitmap` con el tamaño en píxeles y el color ARGB para nuevos componentes o `RemoteViews.bindIcon` para tarjetas. La caché LRU comparte hasta 4 MiB por proceso. Los fondos se aplican aparte y el lado del mapa de bits se limita a 256 px para limitar el consumo del widget.

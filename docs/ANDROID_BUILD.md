# Compilación Android

Requisitos: JDK 21, Android SDK 36 y acceso a Maven Central/Google Maven.

```powershell
cd android
./gradlew.bat testDebugUnitTest assembleDebug
```

La APK queda en `app/build/outputs/apk/debug/`. Para release cree `signing.properties` (excluido de Git) con `storeFile`, `storePassword`, `keyAlias` y `keyPassword`, coloque el keystore fuera del repositorio o en `android/app/` ignorado y ejecute `assembleRelease`. Use siempre la misma clave: Android rechazará una actualización con firma diferente.


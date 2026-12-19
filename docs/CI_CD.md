# CI/CD

Cada push ejecuta type-check/lint/pruebas del Worker, pruebas de integración HA, empaquetado ZIP y build/test de APK debug. Los artefactos se conservan 30 días. Los tags `v*` crean un borrador de GitHub Release con APK release firmada, ZIP y SHA-256.

Secrets de GitHub necesarios: `CLOUDFLARE_API_TOKEN`, `CLOUDFLARE_ACCOUNT_ID`, `ANDROID_KEYSTORE_BASE64`, `ANDROID_STORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Use entornos protegidos para producción y permisos mínimos.

Si falta ANDROID_KEYSTORE_BASE64, el flujo de etiquetas compila y prueba con un aviso. En ese caso la firma y el borrador de GitHub se preparan localmente con el certificado del canal estable. No se distribuye la APK sin firmar.

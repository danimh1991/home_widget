# Informe de validación

## Rediseño 1.0.2 — 8 de diciembre de 2026

Ejecutado en este checkout:

- Worker: 9 pruebas superadas; TypeScript y ESLint sin errores. Incluye validación de los siete JSON de ejemplo con el validador de producción.
- Home Assistant: sintaxis Python compilada y tarjeta JavaScript verificada con `node --check`.
- Recursos Android: todos los XML y vectores nuevos son XML bien formado.
- `git diff --check`: sin errores de whitespace.

No ejecutado en este equipo:

- Gradle y las pruebas JVM Android: no existe Java ni `JAVA_HOME`.
- `pytest`: el intérprete Python disponible no tiene `pytest` instalado.
- Instalación, redimensionado y pulsaciones en un App Widget real: no hay emulador ni launcher Android accesible.
- APK 1.0.2 firmada: no se generó; no se modificaron ni solicitaron credenciales de firma.

Por tanto, el rediseño 1.0.2 no debe considerarse validado visualmente hasta completar esos cuatro puntos. Los resultados históricos siguientes corresponden a 1.0.0, no a este cambio.

## Histórico 1.0.0

- Análisis de `config.rar` en solo lectura: HA 2026.11.3, Programador 1.2.1, dashboards/recursos YAML y entidades reales.
- Type-check y ESLint del Worker.
- Pruebas unitarias Worker: 4 superadas.
- Auditoría de dependencias de producción Worker.
- Pruebas Home Assistant en CI contra 2026.11.3: superadas.
- Compilación y pruebas Android en GitHub Actions: superadas.
- APK debug generada: `DanietaHomeWidgets-1.0.0-6c9086b-debug.apk`.
- SHA-256 APK: `731f80960d25f1085595d2f95ed3a9b50e4a2a7c23bd966e08cad5aee960f698`.
- ZIP de integración generado: `danieta-widget-manager-1.0.0.zip`.
- SHA-256 ZIP: `6e141264ee5f52f218478a80c7493bd06331e81608597327463332fe81be4b75`.
- Worker desplegado y `/health` verificado en producción.
- D1 migrado hasta `0003_collection_item_sources.sql`; R2 y KV enlazados.

## Pendiente de infraestructura

- Firma release, instalación física y 35 pruebas domésticas.
- Instalación del ZIP dentro del Home Assistant Container real.
- Configuración del proyecto Firebase/FCM y verificación push en un móvil real.
- Publicación de APK estable en R2; la APK actual es debug y no se promociona a stable.

Este archivo debe actualizarse con resultados reales; no representa pruebas aún no ejecutadas.


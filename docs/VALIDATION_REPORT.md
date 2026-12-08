# Informe de validación

## Ejecutado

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


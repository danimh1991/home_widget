# Proceso de release

1. Ejecute todos los checks y el plan funcional aplicable.
2. Actualice `CHANGELOG.md`, versionName/versionCode y versiones de integración/Worker.
3. Haga backup D1, aplique migraciones no destructivas y despliegue Worker.
4. Cree tag `v1.0.0`; revise el borrador de Release, firma y SHA-256.
5. Suba la APK a R2, registre metadatos en D1 y promueva a stable únicamente tras verificar instalación encima de la versión anterior.
6. Conserve la versión estable anterior para rollback.


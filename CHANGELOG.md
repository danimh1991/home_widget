# Changelog

## 1.0.1

- Corrige el inicio de sesión OAuth con Home Assistant usando el Worker HTTPS como identificador de cliente IndieAuth.
- Publica en el portal del Worker el retorno autorizado `danieta-widgets://auth/callback` para abrir de nuevo la aplicación.
- Acepta el identificador de instancia de 32 caracteres que entrega Home Assistant durante el registro.
- Adapta las operaciones de guardar y eliminar colecciones al decorador de permisos de Home Assistant 2026.11.
- Añade creación, edición, validación, importación y exportación de colecciones mediante JSON desde el panel.

## 1.0.0 - En desarrollo

- Arquitectura inicial del Worker, integración Home Assistant y aplicación Android.
- Contratos versionados, colecciones dinámicas, sincronización y distribución privada.


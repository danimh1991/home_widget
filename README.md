# Danieta Home Widgets

Widgets Android dinámicos administrados desde Home Assistant, con Cloudflare como
plano de configuración y Home Assistant como fuente de verdad de estados y acciones.

## Componentes

- `worker/`: API v1, sesiones, D1, R2, FCM y portal privado de descargas.
- `home-assistant/`: integración `danieta_widget_manager` y tarjeta de gestión.
- `android/`: aplicación y widgets nativos para Android 10 o superior.
- `shared/`: contratos JSON y catálogo de capacidades.
- `docs/`: instalación, seguridad, operación, pruebas y recuperación.

La aplicación continúa controlando Home Assistant directamente cuando el Worker no
está disponible. El Worker no almacena tokens de Home Assistant.

Worker desplegado: <https://danieta-home-widgets.dani-mh1991.workers.dev>

## Inicio rápido de desarrollo

```bash
npm install
npm test
cd home-assistant && python -m pytest
cd ../android && ./gradlew testDebugUnitTest
```

La puesta en producción requiere recursos D1/R2, secretos Cloudflare, un proyecto
FCM y una clave privada de firma. Consulte `docs/` antes de desplegar.


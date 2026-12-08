# API

La especificación OpenAPI está en [`shared/openapi.yaml`](../shared/openapi.yaml). Todas las respuestas de error contienen `code`, `message` y `requestId`. Las rutas de usuario requieren `Authorization: Bearer`; las rutas de integración usan una credencial distinta. Las actualizaciones de colecciones exigen `If-Match: "<revision>"` y devuelven `409 revision_conflict` ante edición concurrente.

Rutas principales: salud/capacidades, registro de integración, vinculación, sesiones, viviendas, colecciones, sincronización, dispositivos, suscripciones push y releases. Los recursos ajenos se responden como 404 para impedir enumeración.


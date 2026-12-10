# Arquitectura

## Fuentes de verdad

- Home Assistant conserva estados, permisos y ejecución de servicios.
- D1 conserva usuarios, viviendas, colecciones, preferencias, dispositivos y revisiones.
- Android mantiene una caché Room para renderizar inmediatamente y seguir controlando Home Assistant si el Worker no responde.

El móvil recibe estados por un único WebSocket de Home Assistant (`state_changed`) y reconcilia mediante REST al inicio, tras recuperar conectividad, al recibir FCM y cada 15 minutos como respaldo. FCM solo transporta invalidaciones; no transporta estados sensibles.

## Autenticación

Home Assistant autoriza al móvil en el navegador del sistema y devuelve un código a `danieta-widgets://auth/callback`. Sus tokens se cifran con Android Keystore y nunca llegan al Worker. La integración genera códigos de vinculación de 8 caracteres, de un solo uso y cinco minutos. El Worker emite sesiones propias de 15 minutos con refresh revocable.

## Compatibilidad

Los tres componentes anuncian protocolo `1.0`. Los cambios aditivos permanecen en `/api/v1`; una eliminación o cambio semántico exige `/api/v2`. Los widgets se asocian al UUID estable de la colección, nunca al nombre.

## Decisiones

- RemoteViews para listas desplazables, redimensionamiento y acciones por fila compatibles desde API 29.
- D1 para relaciones y control de revisiones; R2 para APK; KV únicamente para rate limiting.
- Sin Durable Objects: una vivienda familiar no justifica su coste ni complejidad.
- Sin WebView, polling agresivo, tokens HA en Cloudflare ni duplicación del Programador.
- Los estados visuales declarativos derivan sus dependencias de entidades explícitas, `entityGroups` y referencias `valueFrom`, y las unen a cualquier dependencia declarada. Android las lee de la misma caché Room alimentada por REST/WebSocket; no requieren endpoints, sondeos ni almacenamiento nuevos.
- El evaluador es agnóstico del dominio: desconoce climatización, estaciones, temperaturas, identificadores, cantidades y paletas. Solo interpreta el contrato declarativo y produce un diagnóstico copiable sin secretos.
- La posición de un `cover` solo se considera real al recibir `current_position` de Home Assistant. El diálogo envía `cover.set_cover_position`, pero no altera la caché de forma optimista.


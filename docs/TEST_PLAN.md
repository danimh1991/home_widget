# Plan de pruebas

Automatizadas: validación, autorización, aislamiento, revisiones y cifrado Worker; Config Flow/inventario/reglas/descarga HA; modelos, persistencia, autenticación, WebSocket, acciones y widgets Android. CI usa mocks solo en pruebas.

La validación doméstica debe seguir los 35 casos de la especificación: cambios físicos/otro móvil/automatización, altas/bajas/renombrado, resize, Wi‑Fi/datos, pantalla bloqueada, proceso cerrado, ahorro, pérdidas de Worker/HA, reinicios, botones de climatización del Programador, actualización de APK y dos móviles. Registre fecha, dispositivo, versión y evidencia. No marque como superado un caso no ejecutado.

## Climatización dinámica 1.0.11

- Probar en invierno: todos a consigna de encendido, una consigna distinta, todos apagados, mezcla encendido/apagado y un termostato `unavailable`.
- Repetir en verano para refrigeración y comprobar que el indicador fuera de temporada tiene prioridad.
- Cambiar desde Home Assistant el selector, las consignas de referencia y cada termostato; el widget debe actualizarse por WebSocket sin pulsación local.
- Forzar una ejecución parcial y comprobar que el color se deriva del estado confirmado, sin cambio optimista.
- Repetir en la colección individual y en la sección de la colección compuesta.
- Confirmar que cada uno de los cuatro botones conserva exclusivamente su servicio original.
- Verificar semántica por entidad con mezcla: un termostato `off` sin `temperature`, otro con `8` y otro con `"8.0"`, frente a referencia `8.0`; debe coincidir `apagada`, no `error`.
- Probar grupo inexistente/vacío, entidad ausente, referencia ausente, atributo ausente, `unknown`, `unavailable` y datos antiguos; revisar el diagnóstico copiado.
- Confirmar prioridad fuera de temporada → error → encendida → apagada → parcial y primera coincidencia.
- Comprobar píxeles finales de colores opacos y semitransparentes, además de transparencia alfa cero, sin atenuación por el drawable base.

## Posición de toldos 1.0.11

- Verificar apertura, parada y cierre existentes, y posiciones 0, 100 e intermedias desde el diálogo.
- Cancelar, dejar el campo vacío e introducir valores fuera de rango; no debe ejecutarse ningún servicio.
- Mover el toldo desde Home Assistant y comprobar la progresión de `current_position` sin inversión ni posición optimista.
- Probar un `cover` sin bit `SET_POSITION`, otro sin `current_position`, uno `unavailable` y otro con `positionEditable: false`.
- Repetir en la colección individual y en la sección compuesta, con y sin `positionBar` explícita.
- Verificar el diálogo renovado en tema oscuro: nombre, posición actual, presets 0/50/100, foco/teclado, error en línea, cancelar y aplicar.


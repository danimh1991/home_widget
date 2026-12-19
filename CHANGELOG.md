# Changelog

## 1.0.14

- Android (versionCode 15) incorpora los 7.447 iconos de MDI 7.4.47 y 6.212 alias adicionales. Los widgets y la configuración de secciones usan el mismo catálogo local. No hace falta importar de nuevo las colecciones.
- Los nombres desconocidos muestran un signo de interrogación. Se mantienen los colores, fondos, tamaños y estados configurados.

## 1.0.13

- Android (versionCode 14) añade tarjetas configurables para climate, controles de consigna agrupados por entidad, modo y encendido opcionales. Se conserva el paquete estable.
- Worker 1.0.7 y esquema v1 aceptan thermostat en appearance y overrides sin migraciones.
- Danieta Widget Manager 1.0.6 conserva opciones avanzadas de apariencia y grupos en el editor. Incluye la edición de favoritos.
- Danieta Home añade cuatro tarjetas sin cambiar las reglas de las cinco zonas. Se incluyen dos ejemplos independientes.

## 1.0.12

- Favoritos Roomba y compatibilidad con el paquete estable.

## 1.0.11

- Corrige la aplicación exacta de colores dinámicos, incluida la transparencia real, sin atenuación del fondo base.
- Hace genérico el evaluador, añade grupos reutilizables, dependencias automáticas, comparación numérica normalizada y diagnóstico copiable.
- Corrige el estado apagado por termostato para que equipos distintos puedan cumplir checks distintos y un equipo `off` sin temperatura no sea error.
- Renueva el diálogo de posición de toldos con diseño Danieta, posición actual, presets 0/50/100 y validación en línea.
- Incluye la configuración definitiva de Danieta Home con las cinco zonas reales de suelo radiante y los dos toldos actuales.

## 1.0.10

- Añade indicadores de climatización declarativos, con reglas prioritarias y referencias a estados o atributos de Home Assistant.
- Convierte el porcentaje confirmado de toldos compatibles en un control editable de 0 a 100 sin ampliar la tarjeta.
- Aplica identidad turquesa configurable a toldos y mantiene la barra de posición solo cuando se solicita explícitamente.

## 1.0.8

- Corrige el inflado de las secciones compuestas en launchers Samsung usando únicamente clases compatibles con `RemoteViews`.
- Evita que el estado vacío del adaptador simple se superponga a las colecciones compuestas.
- Mantiene controles táctiles directos para luces, climatización y toldos dentro del widget unificado.

## 1.0.4

- Añade configuración declarativa de medidas, componentes y acciones mediante JSON validado estrictamente.
- Compacta iluminación y climatización y añade filas especializadas de toldos con posición y controles independientes.
- Muestra estados de procesamiento, envío y error en acciones momentáneas, manteniendo toda la tarjeta como objetivo táctil.
- Amplía el editor visual y los ejemplos importables sin exigir recrear los widgets existentes.

## 1.0.3

- Corrige la pulsación de las tarjetas en launchers que no despachan acciones asociadas al contenedor raíz de un elemento remoto.
- Añade un objetivo táctil interno que cubre toda la tarjeta y conserva el diseño visual completo como zona pulsable.
- Aísla la plantilla de acción de cada instancia del widget para evitar reutilizar `PendingIntent` antiguos en caché.

## 1.0.2

- Sustituye la lista genérica del launcher por un motor de tarjetas y cuadrículas `RemoteViews` responsive.
- Separa el dominio real de Home Assistant del tipo visual, con alias, iconos y acciones por elemento.
- Aplica `appearance`, `overrides` y ajustes locales con precedencia explícita, paletas clara y oscura y estados accesibles.
- Hace pulsable toda la tarjeta y muestra procesamiento hasta la confirmación de estado por Home Assistant.
- Añade catálogo MDI vectorial seguro, editor visual, JSON Schema estricto, ejemplos importables y pruebas de aceptación del caso de nueve luces.

## 1.0.1

- Corrige el inicio de sesión OAuth con Home Assistant usando el Worker HTTPS como identificador de cliente IndieAuth.
- Publica en el portal del Worker el retorno autorizado `danieta-widgets://auth/callback` para abrir de nuevo la aplicación.
- Acepta el identificador de instancia de 32 caracteres que entrega Home Assistant durante el registro.
- Adapta las operaciones de guardar y eliminar colecciones al decorador de permisos de Home Assistant 2026.11.
- Añade creación, edición, validación, importación y exportación de colecciones mediante JSON desde el panel.

## 1.0.0 - En desarrollo

- Arquitectura inicial del Worker, integración Home Assistant y aplicación Android.
- Contratos versionados, colecciones dinámicas, sincronización y distribución privada.


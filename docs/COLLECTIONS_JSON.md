# Colecciones JSON v1

El contrato formal está en `shared/schemas/collection.schema.json` y la validación de producción en `worker/src/validation.ts`. Ambos rechazan propiedades desconocidas. El cambio es aditivo dentro del protocolo 1.0: un documento antiguo con `appearance: {}` y `overrides: {}` sigue siendo válido y adopta los valores visuales nuevos.

## Precedencia

De menor a mayor prioridad: valores del sistema, `appearance` de la colección, `overrides` del elemento y `appearanceJson` local de la instancia Android. El último nivel sólo vive en la base local del móvil y no modifica la colección remota.

## Appearance

- `layout`: `auto`, `compact-grid`, `standard-grid`, `detailed-grid` o `list`. Predeterminado: `auto`.
- `defaultVisualType`: uno de los tipos visuales descritos abajo. Predeterminado: `auto`.
- `theme`: `dark`, `light` o `system`. Predeterminado: `dark`.
- `columns`: entero de 1 a 8. Se utiliza cuando `automaticColumns` es `false`.
- `automaticColumns`: booleano. Predeterminado: `true` si no existe `columns`.
- Colores `#RRGGBB` o `#RRGGBBAA`: `widgetBackground`, `activeBackground`, `inactiveBackground`, `errorBackground`, `unavailableBackground`, `activeIconColor`, `inactiveIconColor`, `primaryTextColor`, `secondaryTextColor`.
- Visibilidad: `showTitle`, `showNames`, `showStates`, `showSecondaryValues` y `showConnectionIndicator`.

La paleta oscura predeterminada es `#19232F`, `#2B3745`, `#62502E`, `#AAB5C5`, `#FFD36A`, `#FFFFFF` y `#B9C9DF`. Existe una paleta clara integrada cuando `theme` es `light`.

## Overrides

Cada elemento puede definir `name`, `visualType`, `icon`, `activeIcon`, `inactiveIcon`, `errorIcon`, `activeColor`, `inactiveColor`, `activeBackground`, `inactiveBackground`, `iconColor`, `iconBackground`, `showName`, `showState`, `primaryAction`, `secondaryInformation`, `unit`, `positionEditable` y `dynamicState`. Eliminar una propiedad restablece la herencia.

Los iconos aceptan nombres `mdi:*`. Android resuelve primero icono de estado, icono del elemento, tipo visual, icono recibido de Home Assistant, dominio y finalmente el icono genérico. Un nombre no catalogado nunca se convierte en un marcador de ubicación.

`iconColor` fija un color independiente del estado e `iconBackground` configura el fondo del propio icono. En toldos y persianas el valor predeterminado de `iconColor` es `#14B8A6` y el de `iconBackground` es transparente. La representación general de no disponible conserva prioridad sobre el turquesa predeterminado.

`primaryAction` admite `auto`, `toggle`, `turn-on`, `turn-off`, `execute`, `open-details`, `open-advanced` y `none`. La acción se ejecuta siempre contra el dominio real del `entityId`; `visualType: "light"` en un `switch` no cambia `switch.toggle` por `light.toggle`.

## Estados visuales dinámicos

`dynamicState` es opcional; si no existe, la entidad conserva exactamente el comportamiento anterior. Contiene `dependencies` (entidades que deben leerse además de la entidad representada) y `rules`. Las reglas se evalúan en orden y se aplican los colores `background` e `iconColor` de la primera coincidencia.

Cada regla combina sus `conditions` con `match: "all"` (predeterminado) o `"any"`. Una condición incluye `entities`, `quantifier` (`all`/`any`) y uno o más `checks`, combinados también con `match`. Un check puede leer `state` o cualquier atributo y admite `equals`, `not-equals`, `in`, `not-in`, `exists` y `missing`. El valor esperado se expresa con `value`, `values` o `valueFrom: {"entityId":"…","attribute":"state"}`. Omitir `attribute` equivale a leer el estado principal.

Esto permite mantener la prioridad temporada → error → configuración correcta → apagada → parcial y obtener las consignas desde `input_number`, sensores u otras entidades, sin codificar temperaturas en Android. Para consignas distintas por termostato se crean condiciones separadas, cada una con su propio `valueFrom`. Véase `docs/examples/climatizacion.json`.

## Posición de cubiertas

En `cover-list`, `positionValue` muestra el porcentaje confirmado por Home Assistant y es pulsable cuando `positionEditable` no es `false`, existe `current_position` y `supported_features` incluye `SET_POSITION` (bit 4). El diálogo solo acepta enteros de 0 a 100 y llama a `cover.set_cover_position`. Cancelar o introducir un valor inválido no ejecuta servicios. No se inventa `0 %` cuando falta la posición y no se actualiza de forma optimista.

La barra grande queda oculta por defecto. Puede conservarse una línea informativa incluyendo explícitamente `positionBar` en `components`; el porcentaje sigue siendo la fuente funcional. Los valores predeterminados son `positionEditable: true`, `iconColor: #14B8A6` e `iconBackground: #00000000` para cubiertas compatibles.

## Tipos visuales

`auto`, `light`, `switch`, `outlet`, `button`, `heating`, `cooling`, `thermostat`, `awning`, `blind`, `fan`, `sensor`, `temperature`, `humidity`, `presence`, `weather`, `media` y `generic`.

## Rules

Una regla tiene `kind` (`domain`, `area`, `label`, `device_class` o `entity`), `operator` (`include` o `exclude`) y `value`. Home Assistant materializa las reglas; los elementos generados se guardan con `source: "rule"`. Los elementos explícitos tienen prioridad y no se duplican.

## Compatibilidad y revisión

Para crear, se omiten `id` y `revision`. Para editar deben conservarse ambos; el Worker aplica control optimista de revisión y pertenencia a vivienda. `source` predetermina a `explicit` y `overrides` a `{}`. El esquema permite los campos de respuesta `homeId`, `id` y `revision`, pero `homeId` es de sólo lectura.

## Ejemplos

Los JSON importables están en `docs/examples/`. `lighting.json` usa las nueve entidades verificadas facilitadas para esta vivienda. Los identificadores que empiezan por `example_` en los demás archivos son marcadores deliberados y deben sustituirse por entidades del inventario real antes de importar.

## Restricciones verificadas de RemoteViews

La versión 1.0.2 rechaza tamaños, radios, opacidad, confirmación y controles globales arbitrarios en vez de aceptar opciones que el launcher ignoraría. Los tamaños se expresan mediante los presets de `layout`. Los controles secundarios usan layouts con acciones independientes. La edición porcentual se enruta mediante una actividad de diálogo porque `RemoteViews` no admite campos numéricos embebidos.

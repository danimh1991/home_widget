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

`dynamicState` es opcional; si no existe, la entidad conserva exactamente el comportamiento anterior. Contiene `dependencies` opcionales y `rules`. Android deriva automáticamente las dependencias de `entities`, grupos y `valueFrom`, y une las declaradas explícitamente. Las reglas se evalúan en orden y se aplican los colores `background` e `iconColor` de la primera coincidencia.

Cada regla combina sus `conditions` con `match: "all"` (predeterminado) o `"any"`. Una condición selecciona `entities`, `entityGroup`, `entityGroups` o una combinación de ellos; `quantifier` (`all`/`any`) combina entidades y `match` combina los checks **dentro de cada entidad**. Por tanto, con `quantifier: "all"` y `match: "any"`, cada entidad debe cumplir al menos un check, pero pueden cumplir checks distintos. Un check puede leer `state` o cualquier atributo y admite `equals`, `not-equals`, `in`, `not-in`, `exists` y `missing`. El valor esperado se expresa con `value`, `values` o `valueFrom: {"entityId":"…","attribute":"state"}`. Omitir `attribute` equivale al estado principal. Las comparaciones numéricas normalizan `8`, `8.0` y `"8.0"`.

`entityGroups` puede declararse en la colección o en una sección compuesta, por ejemplo `{"sueloRadiante":["climate.salon_salon", "climate.dormitorio_habitacion_principal"]}`. Un grupo inexistente o vacío invalida la importación en el Worker y, como protección adicional, nunca coincide en Android. Los grupos heredados se pueden reutilizar en varios elementos sin repetir listas.

Los colores dinámicos admiten exclusivamente `#RRGGBB` y `#RRGGBBAA`. Android materializa el ARGB final sin filtros ni mezcla implícita: `#RRGGBB` es opaco y `#00000000` es totalmente transparente.

Esto permite mantener la prioridad temporada → error → configuración correcta → apagada → parcial y obtener las consignas desde `input_number`, sensores u otras entidades, sin codificar temperaturas en Android. Para consignas distintas por termostato se crean condiciones separadas, cada una con su propio `valueFrom`. Véase `docs/examples/climatizacion.json`.

## Posición de cubiertas

En `cover-list`, `positionValue` muestra el porcentaje confirmado por Home Assistant y es pulsable cuando `positionEditable` no es `false`, existe `current_position` y `supported_features` incluye `SET_POSITION` (bit 4). El diálogo solo acepta enteros de 0 a 100 y llama a `cover.set_cover_position`. Cancelar o introducir un valor inválido no ejecuta servicios. No se inventa `0 %` cuando falta la posición y no se actualiza de forma optimista.

La barra grande queda oculta por defecto. Puede conservarse una línea informativa incluyendo explícitamente `positionBar` en `components`; el porcentaje sigue siendo la fuente funcional. Los valores predeterminados son `positionEditable: true`, `iconColor: #14B8A6` e `iconBackground: #00000000` para cubiertas compatibles. El diálogo muestra nombre, posición confirmada, campo destacado, accesos 0/50/100 y validación en línea.

## Diagnóstico dinámico

La pantalla principal de Android ofrece **Copiar diagnóstico dinámico**. El JSON copiado incluye reglas y orden, grupo resuelto, dependencias, estados y atributos usados, antigüedad, resultados por check/entidad/condición, regla elegida y colores finales. Los mismos datos se escriben en Logcat con la etiqueta `DynamicState`. Nunca se incluyen URL, credenciales ni tokens.

## Tipos visuales

`auto`, `light`, `switch`, `outlet`, `button`, `heating`, `cooling`, `thermostat`, `awning`, `blind`, `fan`, `sensor`, `temperature`, `humidity`, `presence`, `weather`, `media` y `generic`.

## Rules

Una regla tiene `kind` (`domain`, `area`, `label`, `device_class` o `entity`), `operator` (`include` o `exclude`) y `value`. Home Assistant materializa las reglas; los elementos generados se guardan con `source: "rule"`. Los elementos explícitos tienen prioridad y no se duplican.

## Compatibilidad y revisión

Para crear, se omiten `id` y `revision`. Para editar deben conservarse ambos; el Worker aplica control optimista de revisión y pertenencia a vivienda. `source` predetermina a `explicit` y `overrides` a `{}`. El esquema permite los campos de respuesta `homeId`, `id` y `revision`, pero `homeId` es de sólo lectura.

## Ejemplos

Los JSON importables están en `docs/examples/`. `danieta-home-self-contained.json` es la configuración completa definitiva para esta vivienda; conserva las nueve luces, los cuatro botones de climatización y los dos toldos reales. Tras actualizar Android, reimporte ese archivo para aplicar grupos y reglas nuevos.

## Restricciones verificadas de RemoteViews

La versión 1.0.2 rechaza tamaños, radios, opacidad, confirmación y controles globales arbitrarios en vez de aceptar opciones que el launcher ignoraría. Los tamaños se expresan mediante los presets de `layout`. Los controles secundarios usan layouts con acciones independientes. La edición porcentual se enruta mediante una actividad de diálogo porque `RemoteViews` no admite campos numéricos embebidos.

## Termostatos desde Android 1.0.13

Importa [Danieta Home](examples/danieta-home-self-contained.json), [Climatización](examples/thermostats.json) o [Salón](examples/thermostat-single.json) en el editor JSON. Si sustituyes una colección existente conserva su id y revision. Una importación sin ellos crea otra colección. Amplía la altura del widget compuesto si el lanzador recorta la última sección.

El objeto `appearance.thermostat` activa las tarjetas para las entidades climate de una colección o sección. También se puede activar solo en `items[].overrides.thermostat`. Se fusionan objetos por clave, gana el elemento y los arrays se sustituyen completos. Sin este objeto sigue vigente la tarjeta anterior. Para cambiar el nombre usa `overrides.name`, por defecto el nombre de HA o el identificador legible. Ordena por position empezando en cero.

### Cuadrícula

Usa layout standard-grid y columns de 1 a 8. automaticColumns se activa si no hay columns. minCardWidthDp vale 76 (56–240). horizontalGapDp y verticalGapDp valen 4 (0–24). list fuerza una columna. cardHeightDp vale 96 (48–180) y admite override. Dentro de una sección usa showTitle false en la sección y showSectionSeparators false y sectionGapDp 0 en su appearance para unirla a la anterior. Por defecto se heredan la separación y el divisor del contenedor.

### Propiedades de thermostat

| Clave | Valor inicial y efecto |
| --- | --- |
| rows | [["name","ambient"],["minus","target","plus"]]. Cada array interno es una fila horizontal. Una celda por fila forma una columna. Se admiten de 1 a 11 filas, sin repetir componentes. |
| styles | Objeto vacío. Cada clave es el nombre de una celda de rows. |
| editable | true. false impide cambiar la consigna. |
| step | target_temp_step. Solo se usa un valor positivo hasta 100 que sea múltiplo del paso nativo. |
| widthDp | Ancho de la columna. Opcional entre 56 y 600 en Android 12 o superior. Debe caber en la columna. |
| radiusDp, marginDp, paddingDp | 12, 0 e itemPaddingDp (4). De 0 a 64. |
| rowGapDp, columnGapDp | 0 y 0, de 0 a 64. Espacio interno entre filas y celdas. |
| borderDp, borderColor | 0 (hasta 12) y secondaryTextColor. |

Componentes disponibles en rows y styles

- name e icon usan la presentación habitual. ambient y target muestran current_temperature y temperature. humidity lee current_humidity.
- minus y plus cambian únicamente temperature. Sin límites, paso, consigna o capacidad de ajuste se desactivan. No se envían pasos fuera de rango. Las pulsaciones consecutivas se aplican en orden y se agrupan antes de enviar. Solo se muestran datos de HA. Un dato ausente se representa con —.
- state muestra hvac_action o el estado resumido. mode muestra el modo HVAC. power alterna turn_on y turn_off si se admiten. selector avanza al siguiente hvac_modes y vuelve al primero al final. Para quitar una acción omítela de rows.

### styles por componente

| Clave | Predeterminado y opciones |
| --- | --- |
| visible, bold | true y false. |
| label | Prefijo vacío. Incluye espacio final si lo necesitas. |
| decimals, unit | Sin ceros finales, o 0–4 decimales fijos. ° para temperaturas y % para humedad. Una cadena vacía oculta la unidad. |
| align | center, también start y end. |
| size | 8–64. Texto en sp con textSizeSp o 14. Ambiente con valueTextSizeSp o 20. Iconos en dp con iconSizeDp o 22. |
| widthDp, heightDp | Ancho fijo 12–480 y alto 12–64 para celdas fijas. Los textos sin ancho comparten el espacio sobrante. Los botones usan secondaryButtonSizeDp (40) y los iconos su tamaño. |
| icon, glyph | Recurso mdi del catálogo o texto sustitutivo. Por defecto −, +, ON/OFF o ↻. El icono tiene prioridad. |
| background | Transparente o iconBackground para icon. |
| color, activeColor, inactiveColor, unavailableColor | La variante aplicable gana sobre color. Por defecto primaryTextColor, secondaryTextColor para consigna o controles deshabilitados y color habitual para iconos. |

Los colores admiten #RRGGBB y #RRGGBBAA. Se mantienen activeBackground, inactiveBackground, unavailableBackground, errorBackground y los colores de icono de la colección. Las reglas dynamicState del elemento tienen prioridad para fondo e icono. Ajusta la altura y el ancho al contenido y al tamaño de fuente del teléfono. Para cambios posteriores de diseño basta editar el JSON.

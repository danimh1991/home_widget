# Colecciones mediante JSON

El panel **Gestor de Widgets** permite crear una colección con **Nueva desde JSON**, importar un archivo con **Importar JSON**, modificar una existente con **Editar JSON** y descargarla con **Exportar**.

```json
{
  "name": "Climatización y persianas",
  "visibility": "shared",
  "rules": [
    {
      "kind": "domain",
      "operator": "include",
      "value": "climate"
    }
  ],
  "items": [
    {
      "entityId": "button.encender_calefaccion",
      "position": 0,
      "source": "explicit",
      "overrides": {}
    },
    {
      "entityId": "button.apagar_calefaccion",
      "position": 1,
      "source": "explicit",
      "overrides": {}
    }
  ],
  "appearance": {}
}
```

Las reglas admiten `kind`: `domain`, `area`, `label`, `device_class` o `entity`; y `operator`: `include` o `exclude`. Para modificar una colección, conserve los campos `id` y `revision` incluidos en la exportación. Para crear una colección nueva o una copia, elimine `id` y `revision` antes de guardar. Los elementos generados por reglas no deben añadirse manualmente: Home Assistant los recalcula al guardar.

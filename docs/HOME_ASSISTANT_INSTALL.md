# Instalación en Home Assistant Container

La configuración analizada usa Home Assistant 2026.11.3, dashboards y recursos Lovelace en YAML. La instalación es aditiva:

1. Copie `custom_components/danieta_widget_manager` a `/config/custom_components/`.
2. Copie `home-assistant/www/danieta-widget-manager-card.js` a `/config/www/`.
3. Añada, sin reemplazar el bloque existente, este recurso a `lovelace.resources` de `configuration.yaml`:

```yaml
- url: /local/danieta-widget-manager-card.js?v=1.0.0
  type: module
```

4. Copie `home-assistant/dashboards/danieta-widget-manager.yaml` a `/config/dashboards/` y añada bajo `lovelace.dashboards`:

```yaml
danieta-widget-manager:
  mode: yaml
  filename: dashboards/danieta-widget-manager.yaml
  title: Gestor de Widgets
  icon: mdi:widgets
  show_in_sidebar: true
  require_admin: false
```

5. Valide la configuración, reinicie el contenedor y añada la integración desde Ajustes → Dispositivos y servicios. Introduzca la URL del Worker y el token bootstrap.

No se modifica `.storage`, `programador`, ni los dashboards existentes. Los botones `button.encender_calefaccion`, `button.apagar_calefaccion`, `button.encender_refrigeracion` y `button.apagar_refrigeracion` se descubren como botones nativos.

Para actualizar, sustituya solo la carpeta de la integración y el JS, incremente `?v=` y reinicie. Para rollback restaure esos mismos archivos. Para desinstalar elimine la entrada desde la UI, quite únicamente los dos bloques añadidos y después borre los archivos propios.


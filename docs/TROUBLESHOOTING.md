# Solución de problemas

- **Sin conexión al Worker:** compruebe `/health`, el túnel y la sesión; el control directo HA sigue disponible.
- **Estados antiguos:** abra Diagnóstico, fuerce sincronización y compruebe WebSocket/ahorro de batería.
- **No llega FCM:** compruebe `google-services.json`, el Secret de cuenta de servicio y el registro del dispositivo.
- **401 de HA:** vuelva a autorizar; no cree un token de larga duración como sustituto.
- **409 al guardar:** otro cliente editó la colección; recargue y reaplique el cambio.
- **Botón Programador no actúa:** verifique permisos del usuario y pruebe `button.press` desde Herramientas de desarrollador.
- **Programador muestra `Unknown command`:** compruebe en Configuración → Paneles de control → Recursos que no convivan la tarjeta antigua `/local/programador-card.js?v=1.1.1` y la actual `/local/programador-card-v2.js?v=1.2.1`. La tarjeta 1.1.1 llama a `programador/list` y `programador/inventory`, comandos que no pertenecen al contrato actual. Retire el recurso antiguo desde la interfaz, recargue recursos y haga una recarga completa del navegador. No edite `.storage` ni `custom_components/programador` para resolver este caso.
- **Widget vacío:** confirme que la colección contiene elementos explícitos; las reglas dinámicas se resuelven desde HA y se materializan en la sincronización.


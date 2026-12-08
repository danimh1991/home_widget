# Copia de seguridad y restauración

Exporte D1 antes de migraciones y conserve objetos R2 referenciados. El backup de Home Assistant debe incluir solo la carpeta de integración, la tarjeta y los bloques YAML añadidos. Android se recupera reinstalando una APK con la misma firma y volviendo a vincular; no exporte tokens.

Las colecciones usan UUID estables, por lo que un restore D1 mantiene asociaciones. Si se restaura una base antigua, fuerce reconciliación en todos los móviles. Pruebe trimestralmente la restauración en recursos Cloudflare de staging.


# Danieta Home Widgets

## Alcance

Monorepo de la versión 1.0.0. Los cambios deben mantener compatibles `android`,
`worker`, `home-assistant` y los contratos de `shared`.

## Reglas

- Nunca versionar credenciales, URLs domésticas, tokens, `config.rar`, APK firmadas ni `google-services.json`.
- No modificar `custom_components/programador`; se consume como entidades nativas de Home Assistant.
- No editar `.storage` de Home Assistant directamente.
- Toda mutación de API debe validar pertenencia a la vivienda, revisión e idempotencia cuando aplique.
- Los cambios de protocolo son aditivos dentro de v1; una ruptura exige una nueva versión de API.
- Ejecutar `npm test` en `worker`, `pytest` en `home-assistant` y las pruebas Gradle disponibles en `android`.


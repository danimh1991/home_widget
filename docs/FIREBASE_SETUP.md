# Configuración de Firebase Cloud Messaging

1. Cree un proyecto Firebase y registre `com.danieta.homewidgets` (y opcionalmente `.debug`).
2. Descargue `google-services.json` en `android/app/`; está excluido de Git.
3. Active FCM HTTP v1.
4. Cree una cuenta de servicio dedicada con el permiso mínimo `cloudmessaging.messages.create` / Firebase Cloud Messaging API Admin.
5. Guarde el JSON completo con `wrangler secret put FCM_SERVICE_ACCOUNT_JSON` y configure `FCM_PROJECT_ID`.
6. Compile, vincule un móvil y fuerce un evento desde el gestor. El diagnóstico debe registrar recepción y reconciliación.

Rote y revoque la clave desde Google Cloud IAM. No use la cuenta de servicio predeterminada ni incluya su JSON en GitHub Secrets como archivo sin cifrar.


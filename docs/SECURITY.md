# Seguridad y privacidad

- Todos los endpoints de producción requieren HTTPS; Android bloquea tráfico claro.
- `JWT_SECRET`, `INTEGRATION_BOOTSTRAP_SECRET`, `FCM_TOKEN_KEY` y la cuenta de servicio FCM son Secrets de Cloudflare.
- Los tokens FCM se cifran con AES-256-GCM; los tokens HA solo existen cifrados en el dispositivo.
- Las consultas D1 son parametrizadas, las entradas se validan con Zod y el cuerpo máximo es 1 MiB.
- CORS usa una lista explícita y KV aplica limitación por IP/minuto.
- Los diagnósticos de HA eliminan URL, token, nombres e identificadores de entidades.

Para revocar un móvil, elimínelo desde la API/gestor: se revoca el dispositivo y se borra su token push. Rote inmediatamente cualquier secreto que aparezca en un log o commit. Nunca adjunte `config.rar` a una incidencia.


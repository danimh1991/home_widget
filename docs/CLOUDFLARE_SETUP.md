# Configuración de Cloudflare

```powershell
cd worker
npx wrangler d1 create danieta-home-widgets
npx wrangler r2 bucket create danieta-home-widgets-releases
npx wrangler kv namespace create RATE_LIMITS
```

Copie los identificadores devueltos en `wrangler.jsonc`; no cambie los nombres de binding `DB`, `RELEASES` y `RATE_LIMITS`. Después:

```powershell
npx wrangler d1 migrations apply danieta-home-widgets --remote
npx wrangler secret put JWT_SECRET
npx wrangler secret put PAIRING_HMAC_SECRET
npx wrangler secret put INTEGRATION_BOOTSTRAP_SECRET
npx wrangler secret put FCM_TOKEN_KEY
npx wrangler secret put FCM_SERVICE_ACCOUNT_JSON
npx wrangler deploy
```

`JWT_SECRET`, `PAIRING_HMAC_SECRET` y el token bootstrap deben ser aleatorios (32 bytes o más). `FCM_TOKEN_KEY` es exactamente 32 bytes codificados en Base64. Cambie `ALLOWED_ORIGINS`, `FCM_PROJECT_ID` y, si procede, añada una ruta de dominio propio. Antes de producción cree recursos de preview separados. Para rollback use `wrangler deployments list` y `wrangler rollback <deployment-id>`; las migraciones D1 se recuperan desde un backup, nunca con una migración destructiva improvisada.

En este checkout los secretos generados se conservan únicamente en `worker/.dev.vars` (ignorado por Git). Para copiar el token que solicita el Config Flow:

```powershell
(Select-String '^INTEGRATION_BOOTSTRAP_SECRET=' worker/.dev.vars).Line.Split('=',2)[1]
```


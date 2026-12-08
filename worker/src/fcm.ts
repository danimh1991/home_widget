import { importPKCS8, SignJWT } from 'jose';
import type { Env } from './types';
import { decryptToken } from './crypto';

interface ServiceAccount { project_id: string; client_email: string; private_key: string; token_uri?: string }
let cached: { token: string; expiresAt: number } | undefined;

async function accessToken(env: Env): Promise<string> {
  if (cached && cached.expiresAt > Date.now() + 60_000) return cached.token;
  if (!env.FCM_SERVICE_ACCOUNT_JSON) throw new Error('FCM no configurado');
  const account = JSON.parse(env.FCM_SERVICE_ACCOUNT_JSON) as ServiceAccount;
  const tokenUri = account.token_uri ?? 'https://oauth2.googleapis.com/token';
  const key = await importPKCS8(account.private_key, 'RS256');
  const now = Math.floor(Date.now() / 1000);
  const assertion = await new SignJWT({ scope: 'https://www.googleapis.com/auth/firebase.messaging' })
    .setProtectedHeader({ alg: 'RS256', typ: 'JWT' }).setIssuer(account.client_email)
    .setAudience(tokenUri).setIssuedAt(now).setExpirationTime(now + 3600).sign(key);
  const response = await fetch(tokenUri, {
    method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion }),
  });
  if (!response.ok) throw new Error(`OAuth FCM HTTP ${response.status}`);
  const result = await response.json<{ access_token: string; expires_in: number }>();
  cached = { token: result.access_token, expiresAt: Date.now() + result.expires_in * 1000 };
  return cached.token;
}

export async function dispatchPush(env: Env, homeId: string, eventType: string, revision: number): Promise<void> {
  if (!env.FCM_SERVICE_ACCOUNT_JSON || env.FCM_PROJECT_ID === 'configure-me') return;
  const rows = await env.DB.prepare(
    `SELECT p.token_ciphertext,d.id AS device_id FROM push_registrations p
     JOIN devices d ON d.id=p.device_id JOIN device_subscriptions s ON s.device_id=d.id
     WHERE s.home_id=? AND d.revoked_at IS NULL`,
  ).bind(homeId).all<{ token_ciphertext: string; device_id: string }>();
  if (!rows.results.length) return;
  const bearer = await accessToken(env);
  await Promise.all(rows.results.map(async (row) => {
    const token = await decryptToken(row.token_ciphertext, env.FCM_TOKEN_KEY);
    const response = await fetch(`https://fcm.googleapis.com/v1/projects/${env.FCM_PROJECT_ID}/messages:send`, {
      method: 'POST',
      headers: { authorization: `Bearer ${bearer}`, 'content-type': 'application/json' },
      body: JSON.stringify({ message: { token, data: { type: eventType, homeId, revision: String(revision) }, android: { priority: 'high', ttl: '300s' } } }),
    });
    if (response.status === 404 || response.status === 400) {
      await env.DB.prepare('DELETE FROM push_registrations WHERE device_id=?').bind(row.device_id).run();
    } else if (!response.ok) {
      throw new Error(`FCM HTTP ${response.status}`);
    }
  }));
}


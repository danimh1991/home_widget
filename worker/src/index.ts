import { Hono, type Context } from 'hono';
import { cors } from 'hono/cors';
import { secureHeaders } from 'hono/secure-headers';
import { zValidator } from '@hono/zod-validator';
import { z } from 'zod';
import type { Env, Variables } from './types';
import { ApiError } from './errors';
import { authMiddleware, issueAccessToken, requireMembership, sha256 } from './security';
import { collectionDocument, replaceCollectionChildren, validateCollectionReferences, type CollectionRow } from './collections';
import { collectionInput, deviceInput, homeInput } from './validation';
import { encryptToken } from './crypto';
import { dispatchPush } from './fcm';

const app = new Hono<{ Bindings: Env; Variables: Variables }>();

interface DeviceRow { id: string; user_id: string }
interface ReleaseRow { object_key: string; sha256: string }

app.use('*', secureHeaders());
app.use('*', async (c, next) => {
  const requestId = c.req.header('cf-ray') ?? crypto.randomUUID();
  c.set('requestId', requestId);
  c.header('x-request-id', requestId);
  await next();
});
app.use('/api/*', async (c, next) => {
  const allowed = c.env.ALLOWED_ORIGINS.split(',').map((value) => value.trim());
  return cors({
    origin: (origin) => allowed.includes(origin) ? origin : null,
    allowHeaders: ['authorization', 'content-type', 'if-match', 'idempotency-key'],
    allowMethods: ['GET', 'POST', 'PUT', 'DELETE', 'OPTIONS'],
    maxAge: 86400,
  })(c, next);
});
app.use('/api/*', async (c, next) => {
  if (Number(c.req.header('content-length') ?? 0) > 1_048_576) throw new ApiError(413, 'payload_too_large', 'La petición supera 1 MiB');
  const ip = c.req.header('cf-connecting-ip') ?? 'unknown';
  const bucket = Math.floor(Date.now() / 60_000);
  const key = `rl:${ip}:${bucket}`;
  const count = Number(await c.env.RATE_LIMITS.get(key) ?? 0) + 1;
  if (count === 1) await c.env.RATE_LIMITS.put(key, '1', { expirationTtl: 120 });
  else await c.env.RATE_LIMITS.put(key, String(count), { expirationTtl: 120 });
  if (count > 180) throw new ApiError(429, 'rate_limited', 'Demasiadas peticiones');
  await next();
});

app.get('/health', (c) => c.json({ status: 'ok', version: '1.0.5', protocolVersion: '1.0', environment: c.env.ENVIRONMENT }));
app.get('/api/v1/capabilities', (c) => c.json({
  apiVersion: 'v1', protocolVersion: '1.0', minimumAndroidVersion: '1.0.0', minimumIntegrationVersion: '1.0.0',
  domains: ['light','switch','button','input_button','script','scene','automation','climate','cover','fan','sensor','binary_sensor','person','device_tracker','weather'],
}));

const integrationRegistration = homeInput.extend({ integrationVersion: z.string().min(1), protocolVersion: z.string().min(1) });
app.post('/api/v1/integrations/register', zValidator('json', integrationRegistration), async (c) => {
  if (c.req.header('authorization') !== `Bearer ${c.env.INTEGRATION_BOOTSTRAP_SECRET}`) {
    throw new ApiError(401, 'unauthorized', 'Token de instalación no válido');
  }
  const body = c.req.valid('json');
  const homeId = crypto.randomUUID();
  const connectorToken = `${crypto.randomUUID()}${crypto.randomUUID().replaceAll('-', '')}`;
  await c.env.DB.batch([
    c.env.DB.prepare('INSERT INTO homes(id,name,ha_instance_id) VALUES(?,?,?)').bind(homeId, body.name, body.haInstanceId),
    c.env.DB.prepare('INSERT INTO home_connections(home_id,connector_hash,integration_version,protocol_version) VALUES(?,?,?,?)')
      .bind(homeId, await sha256(connectorToken), body.integrationVersion, body.protocolVersion),
    c.env.DB.prepare('INSERT INTO sync_revisions(home_id) VALUES(?)').bind(homeId),
  ]);
  return c.json({ homeId, connectorToken }, 201);
});

async function authenticateConnector(c: Context<{ Bindings: Env; Variables: Variables }>, homeId: string) {
  const token = c.req.header('authorization')?.replace(/^Bearer /, '');
  if (!token) throw new ApiError(401, 'unauthorized', 'Falta la credencial de integración');
  const connection = await c.env.DB.prepare(
    'SELECT home_id FROM home_connections WHERE home_id=? AND connector_hash=? AND revoked_at IS NULL',
  ).bind(homeId, await sha256(token)).first();
  if (!connection) throw new ApiError(401, 'unauthorized', 'Credencial de integración no válida');
}

async function ensureCollectionReferences(
  c: Context<{ Bindings: Env; Variables: Variables }>, homeId: string, collectionId: string,
  visibility: 'shared' | 'personal', ownerUserId: string | null, sections: unknown[],
) {
  try {
    await validateCollectionReferences(c.env, homeId, collectionId, visibility, ownerUserId, sections);
  } catch (reason) {
    const message = reason instanceof Error ? reason.message : '';
    if (message === 'circular_reference') throw new ApiError(400, 'circular_reference', 'La referencia crearía un ciclo entre colecciones');
    if (message.startsWith('missing_reference:')) throw new ApiError(400, 'missing_reference', 'Una sección referencia una colección inexistente', { collectionId: message.split(':')[1] });
    if (message.startsWith('private_reference:')) throw new ApiError(403, 'forbidden_reference', 'La colección referenciada no es accesible para este ámbito');
    throw reason;
  }
}

const pairingInput = z.object({ homeId: z.string().uuid(), haUserId: z.string().min(1).max(255), displayName: z.string().min(1).max(120) });
app.post('/api/v1/integrations/pairing-codes', zValidator('json', pairingInput), async (c) => {
  const body = c.req.valid('json');
  await authenticateConnector(c, body.homeId);
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let code = '';
  const random = crypto.getRandomValues(new Uint8Array(8));
  for (const byte of random) code += alphabet[byte % alphabet.length];
  const id = crypto.randomUUID();
  await c.env.DB.prepare(
    'INSERT INTO pairing_credentials(id,home_id,code_hash,issued_by_ha_user_id,expires_at) VALUES(?,?,?,?,unixepoch()+300)',
  ).bind(id, body.homeId, await sha256(code), `${body.haUserId}\u0000${body.displayName}`).run();
  return c.json({ code, expiresIn: 300 }, 201);
});

app.get('/api/v1/integrations/homes/:homeId/collections', async (c) => {
  const homeId = c.req.param('homeId');
  await authenticateConnector(c, homeId);
  const rows = await c.env.DB.prepare(
    "SELECT * FROM collections WHERE home_id=? AND deleted_at IS NULL AND visibility='shared' ORDER BY updated_at DESC LIMIT 500",
  ).bind(homeId).all();
  return c.json({ items: await Promise.all(rows.results.map((row) => collectionDocument(c.env, row as never))) });
});

app.post('/api/v1/integrations/homes/:homeId/collections', zValidator('json', collectionInput), async (c) => {
  const homeId = c.req.param('homeId'); const input = c.req.valid('json');
  await authenticateConnector(c, homeId);
  if (input.visibility !== 'shared') throw new ApiError(400, 'validation_error', 'Home Assistant solo administra colecciones compartidas');
  const id = crypto.randomUUID();
  await ensureCollectionReferences(c, homeId, id, 'shared', null, input.sections);
  await c.env.DB.prepare(
    'INSERT INTO collections(id,home_id,name,visibility,collection_type,appearance_json,sections_json) VALUES(?,?,?,?,?,?,?)',
  ).bind(id, homeId, input.name, 'shared', input.type, JSON.stringify(input.appearance), JSON.stringify(input.sections)).run();
  await replaceCollectionChildren(c.env, id, input.rules, input.items);
  await c.env.DB.prepare('UPDATE homes SET revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(homeId).run();
  const row = await c.env.DB.prepare('SELECT * FROM collections WHERE id=?').bind(id).first();
  return c.json(await collectionDocument(c.env, row as never), 201, { ETag: '"1"' });
});

app.put('/api/v1/integrations/collections/:id', zValidator('json', collectionInput), async (c) => {
  const input = c.req.valid('json');
  const row = await c.env.DB.prepare('SELECT * FROM collections WHERE id=? AND deleted_at IS NULL').bind(c.req.param('id')).first<CollectionRow>();
  if (!row) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  await authenticateConnector(c, row.home_id);
  if (row.visibility !== 'shared' || input.visibility !== 'shared') throw new ApiError(400, 'validation_error', 'Home Assistant solo administra colecciones compartidas');
  await ensureCollectionReferences(c, row.home_id, row.id, 'shared', null, input.sections);
  const expected = Number(c.req.header('if-match')?.replaceAll('"', ''));
  if (!expected || expected !== row.revision) throw new ApiError(409, 'revision_conflict', 'La colección cambió en otro dispositivo', { currentRevision: row.revision });
  const result = await c.env.DB.prepare(
    'UPDATE collections SET name=?,collection_type=?,appearance_json=?,sections_json=?,revision=revision+1,updated_at=unixepoch() WHERE id=? AND revision=?',
  ).bind(input.name, input.type, JSON.stringify(input.appearance), JSON.stringify(input.sections), row.id, expected).run();
  if (!result.meta.changes) throw new ApiError(409, 'revision_conflict', 'Conflicto de edición');
  await replaceCollectionChildren(c.env, row.id, input.rules, input.items);
  await c.env.DB.prepare('UPDATE homes SET revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(row.home_id).run();
  const updated = await c.env.DB.prepare('SELECT * FROM collections WHERE id=?').bind(row.id).first<CollectionRow>();
  if (!updated) throw new ApiError(500, 'internal_error', 'No se pudo leer la colección actualizada');
  return c.json(await collectionDocument(c.env, updated), 200, { ETag: `"${updated.revision}"` });
});

app.delete('/api/v1/integrations/homes/:homeId/collections/:id', async (c) => {
  const homeId = c.req.param('homeId');
  await authenticateConnector(c, homeId);
  const result = await c.env.DB.prepare(
    "UPDATE collections SET deleted_at=unixepoch(),revision=revision+1,updated_at=unixepoch() WHERE id=? AND home_id=? AND visibility='shared' AND deleted_at IS NULL",
  ).bind(c.req.param('id'), homeId).run();
  if (!result.meta.changes) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  await c.env.DB.prepare('UPDATE homes SET revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(homeId).run();
  return c.body(null, 204);
});

const integrationEvent = z.object({
  homeId: z.string().uuid(), eventId: z.string().uuid(), revision: z.number().int().nonnegative(),
  eventType: z.enum(['collections_changed', 'inventory_changed', 'reconcile_requested']),
});
app.post('/api/v1/integrations/events', zValidator('json', integrationEvent), async (c) => {
  const body = c.req.valid('json');
  await authenticateConnector(c, body.homeId);
  const result = await c.env.DB.prepare(
    'INSERT OR IGNORE INTO ha_events(home_id,event_id,revision,event_type) VALUES(?,?,?,?)',
  ).bind(body.homeId, body.eventId, body.revision, body.eventType).run();
  if (result.meta.changes) {
    const column = body.eventType === 'inventory_changed' ? 'inventory_revision' : 'config_revision';
    await c.env.DB.prepare(`UPDATE sync_revisions SET ${column}=max(${column},?),updated_at=unixepoch() WHERE home_id=?`).bind(body.revision, body.homeId).run();
    c.executionCtx.waitUntil(dispatchPush(c.env, body.homeId, body.eventType, body.revision).catch((error: unknown) => {
      console.error(JSON.stringify({ level: 'error', code: 'fcm_delivery_failed', message: error instanceof Error ? error.message : 'unknown' }));
    }));
  }
  return c.json({ accepted: Boolean(result.meta.changes), duplicate: !result.meta.changes }, 202);
});

const exchangeInput = z.object({ code: z.string().length(8), installationId: z.string().uuid() });
app.post('/api/v1/pairing/exchange', zValidator('json', exchangeInput), async (c) => {
  const body = c.req.valid('json');
  const hash = await sha256(body.code.toUpperCase());
  const pairing = await c.env.DB.prepare(
    'SELECT id,home_id,issued_by_ha_user_id FROM pairing_credentials WHERE code_hash=? AND consumed_at IS NULL AND expires_at>unixepoch() AND attempts<8',
  ).bind(hash).first<{ id: string; home_id: string; issued_by_ha_user_id: string }>();
  if (!pairing) throw new ApiError(400, 'invalid_pairing_code', 'Código caducado o no válido');
  const [haUserId, displayName] = pairing.issued_by_ha_user_id.split('\u0000');
  const existing = await c.env.DB.prepare('SELECT id FROM users WHERE ha_user_id=?').bind(`${pairing.home_id}:${haUserId}`).first<{ id: string }>();
  const userId = existing?.id ?? crypto.randomUUID();
  const sessionId = crypto.randomUUID();
  const refreshToken = `${crypto.randomUUID()}${crypto.randomUUID().replaceAll('-', '')}`;
  const memberCount = await c.env.DB.prepare('SELECT count(*) AS total FROM home_memberships WHERE home_id=?').bind(pairing.home_id).first<{ total: number }>();
  const statements = [];
  if (!existing) statements.push(c.env.DB.prepare('INSERT INTO users(id,ha_user_id,display_name) VALUES(?,?,?)').bind(userId, `${pairing.home_id}:${haUserId}`, displayName ?? 'Usuario'));
  statements.push(
    c.env.DB.prepare('INSERT OR IGNORE INTO home_memberships(home_id,user_id,role) VALUES(?,?,?)').bind(pairing.home_id, userId, memberCount?.total ? 'member' : 'admin'),
    c.env.DB.prepare('UPDATE pairing_credentials SET consumed_at=unixepoch() WHERE id=?').bind(pairing.id),
    c.env.DB.prepare('INSERT INTO sessions(id,user_id,refresh_hash,expires_at) VALUES(?,?,?,unixepoch()+2592000)').bind(sessionId, userId, await sha256(refreshToken)),
  );
  await c.env.DB.batch(statements);
  return c.json({ accessToken: await issueAccessToken(c.env, userId, sessionId), refreshToken, expiresIn: 900, homeId: pairing.home_id });
});

app.post('/api/v1/sessions/refresh', zValidator('json', z.object({ refreshToken: z.string().min(32) })), async (c) => {
  const hash = await sha256(c.req.valid('json').refreshToken);
  const session = await c.env.DB.prepare(
    'SELECT id,user_id FROM sessions WHERE refresh_hash=? AND revoked_at IS NULL AND expires_at>unixepoch()',
  ).bind(hash).first<{ id: string; user_id: string }>();
  if (!session) throw new ApiError(401, 'invalid_refresh_token', 'Sesión caducada o revocada');
  return c.json({ accessToken: await issueAccessToken(c.env, session.user_id, session.id), expiresIn: 900 });
});

const releaseInput = z.object({
  versionName: z.string().regex(/^\d+\.\d+\.\d+([+-][A-Za-z0-9.-]+)?$/),
  versionCode: z.number().int().positive(), channel: z.enum(['stable', 'beta', 'development']),
  objectKey: z.string().min(1).max(255), sha256: z.string().regex(/^[a-f0-9]{64}$/i),
  sizeBytes: z.number().int().positive(), changelog: z.string().max(20_000),
  commitSha: z.string().regex(/^[a-f0-9]{7,40}$/i), signatureSha256: z.string().regex(/^[a-f0-9]{64}$/i),
});
app.post('/api/v1/admin/releases', zValidator('json', releaseInput), async (c) => {
  if (c.req.header('authorization') !== `Bearer ${c.env.RELEASE_ADMIN_TOKEN}`) throw new ApiError(401, 'unauthorized', 'Credencial de publicación no válida');
  const input = c.req.valid('json');
  const object = await c.env.RELEASES.head(input.objectKey);
  if (!object || object.size !== input.sizeBytes) throw new ApiError(400, 'invalid_release_object', 'El objeto R2 no existe o su tamaño no coincide');
  const id = crypto.randomUUID();
  await c.env.DB.prepare(
    `INSERT INTO releases(id,version_name,version_code,channel,object_key,sha256,size_bytes,changelog,commit_sha,signature_sha256)
     VALUES(?,?,?,?,?,?,?,?,?,?) ON CONFLICT(version_name,channel) DO UPDATE SET object_key=excluded.object_key,sha256=excluded.sha256,
     size_bytes=excluded.size_bytes,changelog=excluded.changelog,commit_sha=excluded.commit_sha,signature_sha256=excluded.signature_sha256,published_at=unixepoch()`,
  ).bind(id,input.versionName,input.versionCode,input.channel,input.objectKey,input.sha256.toLowerCase(),input.sizeBytes,input.changelog,input.commitSha,input.signatureSha256.toLowerCase()).run();
  return c.json({ id, published: true }, 201);
});

const api = new Hono<{ Bindings: Env; Variables: Variables }>();
api.use('*', authMiddleware);
api.get('/me', async (c) => {
  const auth = c.get('auth');
  const user = await c.env.DB.prepare('SELECT id,display_name,created_at FROM users WHERE id=?').bind(auth.userId).first();
  return c.json(user);
});
api.get('/homes', async (c) => {
  const auth = c.get('auth');
  const rows = await c.env.DB.prepare(
    'SELECT h.id,h.name,h.revision,m.role FROM homes h JOIN home_memberships m ON m.home_id=h.id WHERE m.user_id=? ORDER BY h.name',
  ).bind(auth.userId).all();
  return c.json({ items: rows.results });
});
api.get('/homes/:homeId/collections', async (c) => {
  const auth = c.get('auth'); const homeId = c.req.param('homeId');
  await requireMembership(c.env, auth.userId, homeId);
  const rows = await c.env.DB.prepare(
    "SELECT * FROM collections WHERE home_id=? AND deleted_at IS NULL AND (visibility='shared' OR owner_user_id=?) ORDER BY updated_at DESC LIMIT 500",
  ).bind(homeId, auth.userId).all();
  return c.json({ items: await Promise.all(rows.results.map((row) => collectionDocument(c.env, row as never))) });
});
api.post('/homes/:homeId/collections', zValidator('json', collectionInput), async (c) => {
  const auth = c.get('auth'); const homeId = c.req.param('homeId'); const input = c.req.valid('json');
  const role = await requireMembership(c.env, auth.userId, homeId);
  if (input.visibility === 'shared' && role !== 'admin') throw new ApiError(403, 'forbidden', 'Solo un administrador puede crear colecciones compartidas');
  const id = crypto.randomUUID();
  await ensureCollectionReferences(c, homeId, id, input.visibility, input.visibility === 'personal' ? auth.userId : null, input.sections);
  await c.env.DB.prepare(
    'INSERT INTO collections(id,home_id,owner_user_id,name,visibility,collection_type,appearance_json,sections_json) VALUES(?,?,?,?,?,?,?,?)',
  ).bind(id, homeId, input.visibility === 'personal' ? auth.userId : null, input.name, input.visibility, input.type, JSON.stringify(input.appearance), JSON.stringify(input.sections)).run();
  await replaceCollectionChildren(c.env, id, input.rules, input.items);
  await c.env.DB.prepare('UPDATE homes SET revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(homeId).run();
  const row = await c.env.DB.prepare('SELECT * FROM collections WHERE id=?').bind(id).first();
  return c.json(await collectionDocument(c.env, row as never), 201, { ETag: '"1"' });
});
api.get('/collections/:id', async (c) => {
  const auth = c.get('auth');
  const row = await c.env.DB.prepare('SELECT * FROM collections WHERE id=? AND deleted_at IS NULL').bind(c.req.param('id')).first<CollectionRow>();
  if (!row) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  await requireMembership(c.env, auth.userId, row.home_id);
  if (row.visibility === 'personal' && row.owner_user_id !== auth.userId) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  return c.json(await collectionDocument(c.env, row), 200, { ETag: `"${row.revision}"` });
});
api.put('/collections/:id', zValidator('json', collectionInput), async (c) => {
  const auth = c.get('auth'); const input = c.req.valid('json');
  const row = await c.env.DB.prepare('SELECT * FROM collections WHERE id=? AND deleted_at IS NULL').bind(c.req.param('id')).first<CollectionRow>();
  if (!row) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  const role = await requireMembership(c.env, auth.userId, row.home_id);
  if ((row.visibility === 'shared' || input.visibility === 'shared') && role !== 'admin') throw new ApiError(403, 'forbidden', 'Se requiere rol administrador');
  if (row.visibility === 'personal' && row.owner_user_id !== auth.userId) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  await ensureCollectionReferences(c, row.home_id, row.id, input.visibility, input.visibility === 'personal' ? auth.userId : null, input.sections);
  const expected = Number(c.req.header('if-match')?.replaceAll('"', ''));
  if (!expected || expected !== row.revision) throw new ApiError(409, 'revision_conflict', 'La colección cambió en otro dispositivo', { currentRevision: row.revision });
  const result = await c.env.DB.prepare(
    'UPDATE collections SET name=?,visibility=?,owner_user_id=?,collection_type=?,appearance_json=?,sections_json=?,revision=revision+1,updated_at=unixepoch() WHERE id=? AND revision=?',
  ).bind(input.name, input.visibility, input.visibility === 'personal' ? auth.userId : null, input.type, JSON.stringify(input.appearance), JSON.stringify(input.sections), row.id, expected).run();
  if (!result.meta.changes) throw new ApiError(409, 'revision_conflict', 'Conflicto de edición');
  await replaceCollectionChildren(c.env, row.id, input.rules, input.items);
  await c.env.DB.prepare('UPDATE homes SET revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(row.home_id).run();
  const updated = await c.env.DB.prepare('SELECT * FROM collections WHERE id=?').bind(row.id).first<CollectionRow>();
  if (!updated) throw new ApiError(500, 'internal_error', 'No se pudo leer la colección actualizada');
  return c.json(await collectionDocument(c.env, updated), 200, { ETag: `"${updated.revision}"` });
});
api.delete('/collections/:id', async (c) => {
  const auth = c.get('auth'); const row = await c.env.DB.prepare('SELECT * FROM collections WHERE id=? AND deleted_at IS NULL').bind(c.req.param('id')).first<CollectionRow>();
  if (!row) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  const role = await requireMembership(c.env, auth.userId, row.home_id);
  if (row.visibility === 'shared' && role !== 'admin') throw new ApiError(403, 'forbidden', 'Se requiere rol administrador');
  if (row.visibility === 'personal' && row.owner_user_id !== auth.userId) throw new ApiError(404, 'not_found', 'Colección no encontrada');
  await c.env.DB.batch([
    c.env.DB.prepare('UPDATE collections SET deleted_at=unixepoch(),revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(row.id),
    c.env.DB.prepare('UPDATE homes SET revision=revision+1,updated_at=unixepoch() WHERE id=?').bind(row.home_id),
  ]);
  return c.body(null, 204);
});
api.get('/sync', async (c) => {
  const auth = c.get('auth'); const homeId = c.req.query('homeId');
  if (!homeId) throw new ApiError(400, 'validation_error', 'homeId es obligatorio');
  await requireMembership(c.env, auth.userId, homeId);
  const home = await c.env.DB.prepare('SELECT revision,updated_at FROM homes WHERE id=?').bind(homeId).first();
  return c.json({ homeId, revision: home?.revision, updatedAt: home?.updated_at });
});
api.post('/devices/register', zValidator('json', deviceInput), async (c) => {
  const auth = c.get('auth'); const input = c.req.valid('json');
  const existing = await c.env.DB.prepare('SELECT id,user_id FROM devices WHERE installation_id=?').bind(input.installationId).first<DeviceRow>();
  if (existing && existing.user_id !== auth.userId) throw new ApiError(409, 'device_conflict', 'La instalación ya pertenece a otro usuario');
  const id = existing?.id ?? crypto.randomUUID();
  await c.env.DB.prepare(
    `INSERT INTO devices(id,user_id,installation_id,name,platform,app_version,protocol_version)
     VALUES(?,?,?,?,?,?,?) ON CONFLICT(installation_id) DO UPDATE SET name=excluded.name,app_version=excluded.app_version,
     protocol_version=excluded.protocol_version,last_seen_at=unixepoch(),revoked_at=NULL`,
  ).bind(id, auth.userId, input.installationId, input.name, input.platform, input.appVersion, input.protocolVersion).run();
  return c.json({ id }, existing ? 200 : 201);
});
api.post('/devices/:id/push-token', zValidator('json', z.object({ token: z.string().min(20).max(4096) })), async (c) => {
  const auth = c.get('auth');
  const device = await c.env.DB.prepare('SELECT id FROM devices WHERE id=? AND user_id=? AND revoked_at IS NULL').bind(c.req.param('id'), auth.userId).first();
  if (!device) throw new ApiError(404, 'not_found', 'Dispositivo no encontrado');
  const ciphertext = await encryptToken(c.req.valid('json').token, c.env.FCM_TOKEN_KEY);
  await c.env.DB.prepare(
    'INSERT INTO push_registrations(device_id,token_ciphertext) VALUES(?,?) ON CONFLICT(device_id) DO UPDATE SET token_ciphertext=excluded.token_ciphertext,updated_at=unixepoch()',
  ).bind(c.req.param('id'), ciphertext).run();
  return c.body(null, 204);
});
api.put('/devices/:id/subscriptions/:homeId', async (c) => {
  const auth = c.get('auth'); const deviceId = c.req.param('id'); const homeId = c.req.param('homeId');
  await requireMembership(c.env, auth.userId, homeId);
  const device = await c.env.DB.prepare('SELECT id FROM devices WHERE id=? AND user_id=? AND revoked_at IS NULL').bind(deviceId, auth.userId).first();
  if (!device) throw new ApiError(404, 'not_found', 'Dispositivo no encontrado');
  await c.env.DB.prepare('INSERT OR IGNORE INTO device_subscriptions(device_id,home_id) VALUES(?,?)').bind(deviceId, homeId).run();
  return c.body(null, 204);
});
api.delete('/devices/:id', async (c) => {
  const auth = c.get('auth');
  await c.env.DB.prepare('UPDATE devices SET revoked_at=unixepoch() WHERE id=? AND user_id=?').bind(c.req.param('id'), auth.userId).run();
  await c.env.DB.prepare('DELETE FROM push_registrations WHERE device_id=?').bind(c.req.param('id')).run();
  return c.body(null, 204);
});
api.get('/releases/latest', async (c) => {
  const channel = c.req.query('channel') ?? 'stable';
  const release = await c.env.DB.prepare('SELECT id,version_name,version_code,channel,sha256,size_bytes,changelog,commit_sha,signature_sha256,published_at FROM releases WHERE channel=? ORDER BY version_code DESC LIMIT 1').bind(channel).first();
  if (!release) throw new ApiError(404, 'not_found', 'No hay versiones publicadas');
  return c.json(release);
});
api.get('/releases', async (c) => {
  const channel = c.req.query('channel') ?? 'stable';
  const releases = await c.env.DB.prepare('SELECT id,version_name,version_code,channel,sha256,size_bytes,changelog,commit_sha,signature_sha256,published_at FROM releases WHERE channel=? ORDER BY version_code DESC LIMIT 20').bind(channel).all();
  return c.json({ items: releases.results });
});
api.get('/releases/:version/download', async (c) => {
  const release = await c.env.DB.prepare('SELECT object_key,sha256 FROM releases WHERE version_name=?').bind(c.req.param('version')).first<ReleaseRow>();
  if (!release) throw new ApiError(404, 'not_found', 'Versión no encontrada');
  const object = await c.env.RELEASES.get(release.object_key);
  if (!object) throw new ApiError(503, 'release_unavailable', 'El archivo no está disponible');
  return new Response(object.body, { headers: { 'content-type': 'application/vnd.android.package-archive', 'content-disposition': `attachment; filename="DanietaHomeWidgets-${c.req.param('version')}.apk"`, 'x-content-sha256': release.sha256 } });
});

app.route('/api/v1', api);

app.get('/', (c) => c.html(`<!doctype html><html lang="es"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width"><link rel="redirect_uri" href="danieta-widgets://auth/callback"><title>Danieta Home Widgets</title><style>body{font-family:system-ui;max-width:760px;margin:10vh auto;padding:24px;color:#17212b;background:#f4f7f9}main{background:white;border-radius:20px;padding:32px;box-shadow:0 12px 40px #17324d18}h1{color:#006c4c}code{background:#edf3f0;padding:.2rem .4rem;border-radius:.3rem}</style></head><body><main><h1>Danieta Home Widgets</h1><p>Portal privado de distribución.</p><p>Inicia sesión desde la aplicación para consultar y descargar versiones autorizadas.</p><p>Estado del servicio: <code>operativo</code></p></main></body></html>`));

app.notFound((c) => c.json({ error: { code: 'not_found', message: 'Ruta no encontrada', requestId: c.get('requestId') } }, 404));
app.onError((error, c) => {
  const apiError = error instanceof ApiError ? error : new ApiError(500, 'internal_error', 'Error interno');
  console.error(JSON.stringify({ level: 'error', requestId: c.get('requestId'), code: apiError.code, path: c.req.path }));
  return c.json({ error: { code: apiError.code, message: apiError.message, details: apiError.details, requestId: c.get('requestId') } }, apiError.status as 400);
});

export default app;

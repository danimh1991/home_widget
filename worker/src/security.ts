import { jwtVerify, SignJWT } from 'jose';
import type { Context, Next } from 'hono';
import type { Env, Variables } from './types';
import { ApiError } from './errors';

const encoder = new TextEncoder();

export async function issueAccessToken(env: Env, userId: string, sessionId: string): Promise<string> {
  return new SignJWT({ sid: sessionId })
    .setProtectedHeader({ alg: 'HS256', typ: 'JWT' })
    .setSubject(userId)
    .setIssuer('danieta-home-widgets')
    .setAudience('danieta-api')
    .setIssuedAt()
    .setExpirationTime('15m')
    .sign(encoder.encode(env.JWT_SECRET));
}

export async function authMiddleware(c: Context<{ Bindings: Env; Variables: Variables }>, next: Next) {
  const header = c.req.header('authorization');
  if (!header?.startsWith('Bearer ')) throw new ApiError(401, 'unauthorized', 'Falta el token de acceso');
  try {
    const { payload } = await jwtVerify(header.slice(7), encoder.encode(c.env.JWT_SECRET), {
      issuer: 'danieta-home-widgets', audience: 'danieta-api',
    });
    if (!payload.sub || typeof payload.sid !== 'string') throw new Error('invalid claims');
    const session = await c.env.DB.prepare(
      'SELECT id FROM sessions WHERE id = ? AND user_id = ? AND revoked_at IS NULL AND expires_at > unixepoch()',
    ).bind(payload.sid, payload.sub).first();
    if (!session) throw new Error('revoked session');
    c.set('auth', { userId: payload.sub, sessionId: payload.sid });
    await next();
  } catch {
    throw new ApiError(401, 'invalid_token', 'Token no válido o revocado');
  }
}

export async function requireMembership(env: Env, userId: string, homeId: string, admin = false) {
  const membership = await env.DB.prepare(
    'SELECT role FROM home_memberships WHERE home_id = ? AND user_id = ?',
  ).bind(homeId, userId).first<{ role: string }>();
  if (!membership || (admin && membership.role !== 'admin')) {
    throw new ApiError(404, 'not_found', 'Vivienda no encontrada');
  }
  return membership.role;
}

export async function sha256(value: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', encoder.encode(value));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, '0')).join('');
}


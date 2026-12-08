export interface Env {
  DB: D1Database;
  RELEASES: R2Bucket;
  RATE_LIMITS: KVNamespace;
  ENVIRONMENT: string;
  ALLOWED_ORIGINS: string;
  FCM_PROJECT_ID: string;
  JWT_SECRET: string;
  PAIRING_HMAC_SECRET: string;
  INTEGRATION_BOOTSTRAP_SECRET: string;
  FCM_TOKEN_KEY: string;
  RELEASE_ADMIN_TOKEN: string;
  FCM_SERVICE_ACCOUNT_JSON?: string;
}

export type Role = 'admin' | 'member';

export interface AuthContext {
  userId: string;
  sessionId: string;
}

export interface Variables {
  auth: AuthContext;
  requestId: string;
}


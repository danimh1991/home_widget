import { z } from 'zod';

export const collectionRule = z.object({
  kind: z.enum(['domain', 'area', 'label', 'device_class', 'entity']),
  operator: z.enum(['include', 'exclude']),
  value: z.string().min(1).max(255),
}).strict();

export const collectionItem = z.object({
  entityId: z.string().regex(/^[a-z0-9_]+\.[a-z0-9_]+$/),
  position: z.number().int().nonnegative(),
  source: z.enum(['explicit', 'rule']).default('explicit'),
  overrides: z.record(z.string(), z.unknown()).default({}),
}).strict();

export const collectionInput = z.object({
  name: z.string().trim().min(1).max(80),
  visibility: z.enum(['shared', 'personal']).default('shared'),
  rules: z.array(collectionRule).max(100).default([]),
  items: z.array(collectionItem).max(500).default([]),
  appearance: z.record(z.string(), z.unknown()).default({}),
}).strict();

export const homeInput = z.object({
  name: z.string().trim().min(1).max(80),
  haInstanceId: z.string().regex(/^(?:[0-9a-f]{32}|[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12})$/i),
}).strict();

export const deviceInput = z.object({
  installationId: z.string().uuid(),
  platform: z.literal('android'),
  appVersion: z.string().min(1).max(40),
  protocolVersion: z.string().min(1).max(20),
  name: z.string().trim().min(1).max(80),
}).strict();


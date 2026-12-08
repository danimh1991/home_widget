import type { Env } from './types';

export interface CollectionRow {
  id: string; home_id: string; owner_user_id: string | null; name: string;
  visibility: 'shared' | 'personal'; appearance_json: string; revision: number;
  created_at: number; updated_at: number;
}

export async function collectionDocument(env: Env, row: CollectionRow) {
  const [rules, items] = await Promise.all([
    env.DB.prepare('SELECT kind, operator, value FROM collection_rules WHERE collection_id = ? ORDER BY position').bind(row.id).all(),
    env.DB.prepare('SELECT entity_id, position, source, overrides_json FROM collection_items WHERE collection_id = ? ORDER BY position').bind(row.id).all(),
  ]);
  return {
    id: row.id,
    homeId: row.home_id,
    ownerUserId: row.owner_user_id,
    name: row.name,
    visibility: row.visibility,
    appearance: JSON.parse(row.appearance_json),
    revision: row.revision,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    rules: rules.results.map((rule) => ({ kind: rule.kind, operator: rule.operator, value: rule.value })),
    items: items.results.map((item) => ({
      entityId: item.entity_id,
      position: item.position,
      source: item.source,
      overrides: JSON.parse(String(item.overrides_json)),
    })),
  };
}

export async function replaceCollectionChildren(
  env: Env,
  collectionId: string,
  rules: Array<{ kind: string; operator: string; value: string }>,
  items: Array<{ entityId: string; position: number; source: 'explicit' | 'rule'; overrides: Record<string, unknown> }>,
) {
  const statements = [
    env.DB.prepare('DELETE FROM collection_rules WHERE collection_id = ?').bind(collectionId),
    env.DB.prepare('DELETE FROM collection_items WHERE collection_id = ?').bind(collectionId),
    ...rules.map((rule, position) => env.DB.prepare(
      'INSERT INTO collection_rules(id,collection_id,kind,operator,value,position) VALUES(?,?,?,?,?,?)',
    ).bind(crypto.randomUUID(), collectionId, rule.kind, rule.operator, rule.value, position)),
    ...items.map((item) => env.DB.prepare(
      'INSERT INTO collection_items(id,collection_id,entity_id,position,source,overrides_json) VALUES(?,?,?,?,?,?)',
    ).bind(crypto.randomUUID(), collectionId, item.entityId, item.position, item.source, JSON.stringify(item.overrides))),
  ];
  await env.DB.batch(statements);
}


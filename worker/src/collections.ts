import type { Env } from './types';

export interface CollectionRow {
  id: string; home_id: string; owner_user_id: string | null; name: string;
  visibility: 'shared' | 'personal'; collection_type: 'simple' | 'composite'; appearance_json: string; sections_json: string; revision: number;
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
    type: row.collection_type ?? 'simple',
    appearance: JSON.parse(row.appearance_json),
    sections: JSON.parse(row.sections_json ?? '[]'),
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

type SectionReference = { collectionId?: string };

export async function validateCollectionReferences(
  env: Env,
  homeId: string,
  collectionId: string | null,
  visibility: 'shared' | 'personal',
  ownerUserId: string | null,
  sections: unknown[],
) {
  const typedSections = sections.filter((section): section is SectionReference => typeof section === 'object' && section !== null);
  const references = typedSections.flatMap((section) => section.collectionId ? [section.collectionId] : []);
  const uniqueReferences = [...new Set(references)];
  for (const referenceId of uniqueReferences) {
    const target = await env.DB.prepare(
      'SELECT id,home_id,visibility,owner_user_id FROM collections WHERE id=? AND deleted_at IS NULL',
    ).bind(referenceId).first<{ id: string; home_id: string; visibility: 'shared' | 'personal'; owner_user_id: string | null }>();
    if (!target || target.home_id !== homeId) throw new Error(`missing_reference:${referenceId}`);
    if (visibility === 'shared' && target.visibility !== 'shared') throw new Error(`private_reference:${referenceId}`);
    if (target.visibility === 'personal' && target.owner_user_id !== ownerUserId) throw new Error(`private_reference:${referenceId}`);
  }
  if (!collectionId) return;
  const rows = await env.DB.prepare(
    "SELECT id,sections_json FROM collections WHERE home_id=? AND deleted_at IS NULL AND collection_type='composite'",
  ).bind(homeId).all<{ id: string; sections_json: string }>();
  const graph = new Map<string, string[]>();
  for (const row of rows.results) {
    const saved = row.id === collectionId ? typedSections : JSON.parse(row.sections_json ?? '[]') as SectionReference[];
    graph.set(row.id, saved.flatMap((section) => section.collectionId ? [section.collectionId] : []));
  }
  graph.set(collectionId, uniqueReferences);
  const visiting = new Set<string>(); const visited = new Set<string>();
  const visit = (id: string): boolean => {
    if (visiting.has(id)) return true;
    if (visited.has(id)) return false;
    visiting.add(id);
    for (const next of graph.get(id) ?? []) if (visit(next)) return true;
    visiting.delete(id); visited.add(id); return false;
  };
  if (visit(collectionId)) throw new Error('circular_reference');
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


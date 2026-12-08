import { describe, expect, it } from 'vitest';
import { collectionInput, deviceInput } from '../src/validation';

describe('collection validation', () => {
  it('accepts a mixed dynamic collection', () => {
    const value = collectionInput.parse({
      name: 'Favoritos',
      visibility: 'shared',
      rules: [{ kind: 'domain', operator: 'include', value: 'light' }],
      items: [{ entityId: 'button.encender_calefaccion', position: 0 }],
    });
    expect(value.items[0]?.entityId).toBe('button.encender_calefaccion');
  });

  it('rejects malformed entity ids and unknown fields', () => {
    expect(() => collectionInput.parse({ name: 'x', items: [{ entityId: '../secret', position: 0 }] })).toThrow();
    expect(() => collectionInput.parse({ name: 'x', privilege: 'admin' })).toThrow();
  });
});

describe('device validation', () => {
  it('requires a stable UUID installation id', () => {
    expect(() => deviceInput.parse({ installationId: 'phone', platform: 'android', appVersion: '1', protocolVersion: '1', name: 'Móvil' })).toThrow();
  });
});


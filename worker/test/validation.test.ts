import { describe, expect, it } from 'vitest';
import { collectionInput, deviceInput, homeInput } from '../src/validation';
import { readdirSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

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

  it('accepts legacy empty appearance and strict visual overrides', () => {
    expect(collectionInput.parse({ name: 'Luces', appearance: {}, items: [{
      entityId: 'switch.salon_lampara_enchufe', position: 0,
      overrides: { name: 'Lámpara', visualType: 'light', activeIcon: 'mdi:lightbulb-on' },
    }] }).appearance).toEqual({});
  });

  it('rejects visual properties that no renderer implements', () => {
    expect(() => collectionInput.parse({ name: 'x', appearance: { magicGlow: true } })).toThrow();
    expect(() => collectionInput.parse({ name: 'x', appearance: { cornerRadius: 12 } })).toThrow();
    expect(() => collectionInput.parse({ name: 'x', items: [{ entityId: 'light.salon', position: 0, overrides: { mysteryIcon: 'x' } }] })).toThrow();
    expect(() => collectionInput.parse({ name: 'x', items: [{ entityId: 'light.salon', position: 0, overrides: { confirmation: true } }] })).toThrow();
  });

  it('validates every documented import example against production code', () => {
    const directory = resolve(process.cwd(), '..', 'docs', 'examples');
    for (const file of readdirSync(directory).filter((name) => name.endsWith('.json'))) {
      expect(() => collectionInput.parse(JSON.parse(readFileSync(resolve(directory, file), 'utf8'))), file).not.toThrow();
    }
  });

  it('accepts responsive dimensions and functional cover components', () => {
    const value = collectionInput.parse({
      name: 'Toldos',
      appearance: { layout: 'cover-list', cardHeightDp: 72, progressBarHeightDp: 5 },
      items: [{ entityId: 'cover.salon', position: 0, overrides: { components: ['positionBar', 'openButton', 'stopButton', 'closeButton'] } }],
    });
    expect(value.appearance.layout).toBe('cover-list');
  });

  it('accepts declarative dynamic state rules and cover position editing', () => {
    const value = collectionInput.parse({ name: 'Clima y toldo', items: [
      { entityId: 'button.calefaccion_on', position: 0, overrides: { dynamicState: {
        dependencies: ['input_select.temporada', 'climate.salon'],
        rules: [{ id: 'season', background: '#00000000', iconColor: '#dc2626', conditions: [{
          entities: ['input_select.temporada'], checks: [{ attribute: 'state', operator: 'not-equals', value: 'Invierno' }],
        }] }],
      } } },
      { entityId: 'cover.toldo', position: 1, overrides: { positionEditable: true, iconColor: '#14b8a6', iconBackground: '#00000000' } },
    ] });
    expect(value.items[0]?.overrides.dynamicState?.rules[0]?.id).toBe('season');
    expect(value.items[1]?.overrides.positionEditable).toBe(true);
  });

  it('resolves reusable entity groups and rejects missing or empty groups', () => {
    const base = {
      name: 'Clima', entityGroups: { zones: ['climate.one', 'climate.two'] }, items: [{
        entityId: 'button.clima', position: 0, overrides: { dynamicState: { rules: [{
          id: 'ok', background: '#00000000', iconColor: '#ffffff', conditions: [{
            entityGroup: 'zones', entities: ['climate.extra'], quantifier: 'all', match: 'any',
            checks: [{ attribute: 'state', operator: 'equals', value: 'off' }],
          }],
        }] } },
      }],
    };
    expect(collectionInput.parse(base).entityGroups.zones).toHaveLength(2);
    expect(() => collectionInput.parse({ ...base, entityGroups: {} })).toThrow(/Grupo inexistente/);
    expect(() => collectionInput.parse({ ...base, entityGroups: { zones: [] } })).toThrow();
  });

  it('accepts independently configured referenced and embedded sections', () => {
    const value = collectionInput.parse({
      name: 'Danieta Home', type: 'composite', rules: [], items: [], appearance: {},
      sections: [
        { id: '5db3f4a1-ae64-4ac7-a548-245171eb5501', name: 'Luces', position: 0, collectionId: '5db3f4a1-ae64-4ac7-a548-245171eb5511', appearance: { layout: 'compact-grid', columns: 4, automaticColumns: false } },
        { id: '5db3f4a1-ae64-4ac7-a548-245171eb5502', name: 'Toldos', position: 1, rules: [], items: [{ entityId: 'cover.salon', position: 0 }], appearance: { layout: 'cover-list', columns: 1 } },
      ],
    });
    expect(value.sections[0]?.appearance.columns).toBe(4);
    expect(value.sections[1]?.appearance.layout).toBe('cover-list');
  });

  it('rejects duplicate section ids and simple collections with sections', () => {
    const section = { id: '5db3f4a1-ae64-4ac7-a548-245171eb5501', name: 'Luces', position: 0, collectionId: '5db3f4a1-ae64-4ac7-a548-245171eb5511' };
    expect(() => collectionInput.parse({ name: 'x', type: 'composite', sections: [section, { ...section, position: 1 }] })).toThrow();
    expect(() => collectionInput.parse({ name: 'x', type: 'simple', sections: [section] })).toThrow();
  });
});

describe('device validation', () => {
  it('requires a stable UUID installation id', () => {
    expect(() => deviceInput.parse({ installationId: 'phone', platform: 'android', appVersion: '1', protocolVersion: '1', name: 'Móvil' })).toThrow();
  });
});

describe('Home Assistant registration validation', () => {
  it('accepts the 32-character instance id returned by Home Assistant', () => {
    expect(homeInput.parse({
      name: 'Casa',
      haInstanceId: '0b6d3e16659d4a98aef122aed4dbf5f1',
    }).haInstanceId).toBe('0b6d3e16659d4a98aef122aed4dbf5f1');
  });
});


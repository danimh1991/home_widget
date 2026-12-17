import { z } from 'zod';

export const collectionRule = z.object({
  kind: z.enum(['domain', 'area', 'label', 'device_class', 'entity']),
  operator: z.enum(['include', 'exclude']),
  value: z.string().min(1).max(255),
}).strict();

const layout = z.enum(['auto', 'compact-grid', 'standard-grid', 'detailed-grid', 'list', 'cover-list']);
const visualType = z.enum(['auto', 'light', 'switch', 'outlet', 'button', 'heating', 'cooling', 'thermostat', 'awning', 'blind', 'fan', 'sensor', 'temperature', 'humidity', 'presence', 'weather', 'media', 'generic']);
const primaryAction = z.enum(['auto', 'toggle', 'turn-on', 'turn-off', 'execute', 'open', 'stop', 'close', 'open-details', 'open-advanced', 'none']);
const component = z.enum(['icon','name','state','value','unit','secondaryValue','positionValue','positionBar','toggleButton','pressButton','openButton','stopButton','closeButton','syncIndicator','availabilityIndicator']);
const color = z.string().regex(/^#[0-9a-f]{6}([0-9a-f]{2})?$/i);
const icon = z.string().regex(/^mdi:[a-z0-9-]+$/).max(80);
const entityId = z.string().regex(/^[a-z0-9_]+\.[a-z0-9_]+$/);
const entityGroupName = z.string().regex(/^[a-zA-Z][a-zA-Z0-9_-]{0,63}$/);
const entityGroups = z.record(entityGroupName, z.array(entityId).min(1).max(200)).default({});
const dynamicValue = z.union([z.string().max(255), z.number(), z.boolean()]);
const dynamicValueFrom = z.object({ entityId, attribute: z.string().min(1).max(80).optional() }).strict();
const dynamicCheck = z.object({
  attribute: z.string().min(1).max(80).optional(),
  operator: z.enum(['equals', 'not-equals', 'in', 'not-in', 'exists', 'missing']),
  value: dynamicValue.optional(), values: z.array(dynamicValue).min(1).max(20).optional(), valueFrom: dynamicValueFrom.optional(),
}).strict();
const dynamicCondition = z.object({
  entities: z.array(entityId).max(100).default([]), entityGroup: entityGroupName.optional(),
  entityGroups: z.array(entityGroupName).max(20).optional(), quantifier: z.enum(['all', 'any']).default('all'),
  match: z.enum(['all', 'any']).default('all'), checks: z.array(dynamicCheck).min(1).max(20),
}).strict().superRefine((value, context) => {
  if (!value.entities.length && !value.entityGroup && !value.entityGroups?.length) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ['entities'], message: 'La condición necesita entidades o grupos' });
  }
});
const dynamicState = z.object({
  dependencies: z.array(entityId).max(200).default([]),
  rules: z.array(z.object({
    id: z.string().min(1).max(80), match: z.enum(['all', 'any']).default('all'),
    conditions: z.array(dynamicCondition).min(1).max(20), background: color, iconColor: color,
  }).strict()).min(1).max(20),
}).strict();

const part = z.enum(['name','icon','ambient','target','minus','plus','state','mode','power','selector','humidity']);
const dimension = z.number().int().min(0).max(64);
const partStyle = z.object({
  visible: z.boolean(), label: z.string().max(40), unit: z.string().max(12),
  decimals: z.number().int().min(0).max(4), bold: z.boolean(),
  align: z.enum(['start','center','end']), size: dimension.min(8),
  color, background: color, icon, glyph: z.string().min(1).max(12),
  widthDp: z.number().int().min(12).max(480), heightDp: dimension.min(12),
  unavailableColor: color, activeColor: color, inactiveColor: color,
}).partial().strict();
export const thermostat = z.object({
  rows: z.array(z.array(part).min(1).max(11)).min(1).max(11)
    .refine(rows => new Set(rows.flat()).size === rows.flat().length, 'Componente repetido'),
  styles: z.partialRecord(part, partStyle),
  step: z.number().positive().max(100), editable: z.boolean(),
  radiusDp: dimension, marginDp: dimension, paddingDp: dimension,
  borderDp: dimension.max(12), borderColor: color,
  widthDp: z.number().int().min(56).max(600),
  rowGapDp: dimension, columnGapDp: dimension,
}).partial().strict();

export const collectionAppearance = z.object({
  layout: layout.optional(),
  defaultVisualType: visualType.optional(),
  theme: z.enum(['dark', 'light', 'system']).optional(),
  columns: z.number().int().min(1).max(8).optional(),
  automaticColumns: z.boolean().optional(),
  widgetBackground: color.optional(),
  activeBackground: color.optional(),
  inactiveBackground: color.optional(),
  errorBackground: color.optional(),
  unavailableBackground: color.optional(),
  activeIconColor: color.optional(),
  inactiveIconColor: color.optional(),
  primaryTextColor: color.optional(),
  secondaryTextColor: color.optional(),
  showTitle: z.boolean().optional(),
  showNames: z.boolean().optional(),
  showStates: z.boolean().optional(),
  showSecondaryValues: z.boolean().optional(),
  showConnectionIndicator: z.boolean().optional(),
  showSummary: z.boolean().optional(), showIcons: z.boolean().optional(),
  icon: icon.optional(), showRefreshButton: z.boolean().optional(),
  sectionGapDp: z.number().int().min(0).max(32).optional(), showSectionSeparators: z.boolean().optional(),
  separatorColor: color.optional(), separatorThicknessDp: z.number().int().min(1).max(4).optional(), outerCornerRadiusDp: z.number().int().min(0).max(48).optional(),
  cardHeightDp: z.number().int().min(48).max(180).optional(), minCardWidthDp: z.number().int().min(56).max(240).optional(),
  iconSizeDp: z.number().int().min(18).max(64).optional(), textSizeSp: z.number().int().min(9).max(24).optional(), valueTextSizeSp: z.number().int().min(9).max(24).optional(),
  secondaryButtonSizeDp: z.number().int().min(36).max(64).optional(), progressBarHeightDp: z.number().int().min(2).max(16).optional(),
  horizontalGapDp: z.number().int().min(0).max(24).optional(), verticalGapDp: z.number().int().min(0).max(24).optional(), itemPaddingDp: z.number().int().min(0).max(24).optional(), widgetPaddingDp: z.number().int().min(0).max(32).optional(),
  thermostat: thermostat.optional(),
  components: z.array(component).max(15).optional(),
}).strict();

export const itemOverrides = z.object({
  name: z.string().trim().min(1).max(80).optional(),
  visualType: visualType.optional(),
  icon: icon.optional(), activeIcon: icon.optional(), inactiveIcon: icon.optional(), errorIcon: icon.optional(),
  activeColor: color.optional(), inactiveColor: color.optional(), activeBackground: color.optional(), inactiveBackground: color.optional(),
  iconColor: color.optional(), iconBackground: color.optional(), positionEditable: z.boolean().optional(), dynamicState: dynamicState.optional(),
  showName: z.boolean().optional(), showState: z.boolean().optional(), showIcon: z.boolean().optional(),
  iconSizeDp: z.number().int().min(18).max(64).optional(), textSizeSp: z.number().int().min(9).max(24).optional(), cardHeightDp: z.number().int().min(48).max(180).optional(),
  thermostat: thermostat.optional(),
  components: z.array(component).max(15).optional(),
  primaryAction: primaryAction.optional(),
  secondaryInformation: z.enum(['auto', 'state', 'value', 'unit', 'none']).optional(),
  unit: z.string().max(20).optional(),
}).strict();

export const collectionItem = z.object({
  entityId,
  position: z.number().int().nonnegative(),
  source: z.enum(['explicit', 'rule']).default('explicit'),
  overrides: itemOverrides.default({}),
}).strict();

const sectionBase = {
  id: z.string().uuid(),
  name: z.string().trim().min(1).max(80),
  position: z.number().int().nonnegative(),
  visible: z.boolean().default(true),
  showTitle: z.boolean().optional(),
  icon: icon.optional(),
  appearance: collectionAppearance.default({}),
  entityGroups,
};

export const collectionSection = z.union([
  z.object({ ...sectionBase, collectionId: z.string().uuid() }).strict(),
  z.object({
    ...sectionBase,
    rules: z.array(collectionRule).max(100).default([]),
    items: z.array(collectionItem).max(500).default([]),
  }).strict(),
]);

export const collectionInput = z.object({
  name: z.string().trim().min(1).max(80),
  type: z.enum(['simple', 'composite']).default('simple'),
  visibility: z.enum(['shared', 'personal']).default('shared'),
  rules: z.array(collectionRule).max(100).default([]),
  items: z.array(collectionItem).max(500).default([]),
  appearance: collectionAppearance.default({}),
  entityGroups,
  sections: z.array(collectionSection).max(24).default([]),
}).strict().superRefine((value, context) => {
  if (value.type === 'composite') {
    if (value.sections.length === 0) context.addIssue({ code: z.ZodIssueCode.custom, path: ['sections'], message: 'Una colección compuesta necesita al menos una sección' });
    if (value.items.length || value.rules.length) context.addIssue({ code: z.ZodIssueCode.custom, path: ['items'], message: 'Las colecciones compuestas definen entidades dentro de sections' });
  } else if (value.sections.length) {
    context.addIssue({ code: z.ZodIssueCode.custom, path: ['sections'], message: 'Una colección simple no puede contener sections' });
  }
  const ids = value.sections.map((section) => section.id);
  if (new Set(ids).size !== ids.length) context.addIssue({ code: z.ZodIssueCode.custom, path: ['sections'], message: 'Los identificadores de sección deben ser únicos' });
  const validateGroupReferences = (items: z.infer<typeof collectionItem>[], groups: Record<string, string[]>, path: (string | number)[]) => {
    items.forEach((item, itemIndex) => item.overrides.dynamicState?.rules.forEach((rule, ruleIndex) =>
      rule.conditions.forEach((condition, conditionIndex) => {
        const names = [condition.entityGroup, ...(condition.entityGroups ?? [])].filter((name): name is string => Boolean(name));
        names.forEach((name) => {
          if (!groups[name]) context.addIssue({ code: z.ZodIssueCode.custom, path: [...path, itemIndex, 'overrides', 'dynamicState', 'rules', ruleIndex, 'conditions', conditionIndex, 'entityGroup'], message: `Grupo inexistente: ${name}` });
        });
      })));
  };
  validateGroupReferences(value.items, value.entityGroups, ['items']);
  value.sections.forEach((section, sectionIndex) => {
    if ('items' in section) validateGroupReferences(section.items, { ...value.entityGroups, ...section.entityGroups }, ['sections', sectionIndex, 'items']);
  });
});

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


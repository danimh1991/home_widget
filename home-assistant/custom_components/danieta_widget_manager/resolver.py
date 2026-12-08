from __future__ import annotations

from collections.abc import Iterable

from .models import EntityDescriptor, Rule


def _matches(entity: EntityDescriptor, rule: Rule) -> bool:
    if rule.kind == "domain":
        return entity.domain == rule.value
    if rule.kind == "area":
        return entity.area_id == rule.value
    if rule.kind == "label":
        return rule.value in entity.labels
    if rule.kind == "device_class":
        return entity.device_class == rule.value
    if rule.kind == "entity":
        return entity.entity_id == rule.value
    return False


def resolve_entities(
    inventory: Iterable[EntityDescriptor],
    rules: Iterable[Rule],
    explicit_entities: Iterable[str] = (),
) -> list[EntityDescriptor]:
    entities = {entity.entity_id: entity for entity in inventory}
    rule_list = list(rules)
    includes = [rule for rule in rule_list if rule.operator == "include"]
    excludes = [rule for rule in rule_list if rule.operator == "exclude"]
    selected = set(explicit_entities)
    if includes:
        selected.update(
            entity.entity_id for entity in entities.values()
            if any(_matches(entity, rule) for rule in includes)
        )
    selected.difference_update(
        entity.entity_id for entity in entities.values()
        if any(_matches(entity, rule) for rule in excludes)
    )
    return [entities[entity_id] for entity_id in selected if entity_id in entities]


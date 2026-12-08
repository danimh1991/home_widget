from __future__ import annotations

from homeassistant.core import HomeAssistant
from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er

from .const import SUPPORTED_DOMAINS
from .models import EntityDescriptor


def async_inventory(hass: HomeAssistant) -> list[EntityDescriptor]:
    entity_registry = er.async_get(hass)
    device_registry = dr.async_get(hass)
    area_registry = ar.async_get(hass)
    result: list[EntityDescriptor] = []
    for state in hass.states.async_all():
        domain = state.domain
        if domain not in SUPPORTED_DOMAINS:
            continue
        entity = entity_registry.async_get(state.entity_id)
        device = device_registry.async_get(entity.device_id) if entity and entity.device_id else None
        area_id = (entity.area_id if entity else None) or (device.area_id if device else None)
        labels = set(entity.labels if entity else []) | set(device.labels if device else [])
        name = state.name or (entity.name if entity else None) or state.entity_id
        result.append(EntityDescriptor(
            entity_id=state.entity_id,
            name=name,
            domain=domain,
            state=state.state,
            device_class=state.attributes.get("device_class"),
            area_id=area_id,
            device_id=entity.device_id if entity else None,
            labels=tuple(sorted(labels)),
            icon=state.attributes.get("icon"),
            attributes={
                key: value for key, value in state.attributes.items()
                if key in {"friendly_name", "device_class", "unit_of_measurement", "supported_features", "hvac_modes", "current_temperature", "temperature", "current_position"}
            },
        ))
    return sorted(result, key=lambda item: (item.domain, item.name.casefold()))


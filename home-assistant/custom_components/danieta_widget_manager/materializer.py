from __future__ import annotations

from typing import Any

from homeassistant.core import HomeAssistant

from .inventory import async_inventory
from .models import collection_rules
from .resolver import resolve_entities


def materialize_collection(hass: HomeAssistant, source: dict[str, Any]) -> dict[str, Any]:
    collection = dict(source)
    explicit = [
        dict(item, source="explicit") for item in collection.get("items", [])
        if item.get("source", "explicit") == "explicit"
    ]
    explicit_ids = [item["entityId"] for item in explicit]
    resolved = resolve_entities(
        async_inventory(hass), collection_rules(collection.get("rules", [])), explicit_ids
    )
    generated = [
        {
            "entityId": item.entity_id,
            "position": len(explicit) + index,
            "source": "rule",
            "overrides": {},
        }
        for index, item in enumerate(resolved)
        if item.entity_id not in explicit_ids
    ]
    collection["items"] = explicit + generated
    return collection


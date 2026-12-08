from __future__ import annotations

from homeassistant.components.diagnostics import async_redact_data

TO_REDACT = {"connector_token", "worker_url", "entity_id", "name", "display_name"}


async def async_get_config_entry_diagnostics(hass, entry):
    runtime = entry.runtime_data
    return async_redact_data({
        "entry": dict(entry.data),
        "status": {
            "connected": runtime.last_error is None,
            "last_error": runtime.last_error,
            "collection_count": len(runtime.cached_collections),
            "revision": runtime.revision,
        },
    }, TO_REDACT)


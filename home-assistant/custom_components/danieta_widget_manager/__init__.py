from __future__ import annotations

import logging

from homeassistant.config_entries import ConfigEntry
from homeassistant.const import EVENT_HOMEASSISTANT_STOP
from homeassistant.core import HomeAssistant
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.storage import Store

from .api import WorkerClient
from .const import (
    CONF_CONNECTOR_TOKEN, CONF_HOME_ID, CONF_WORKER_URL, DOMAIN, STORAGE_KEY, STORAGE_VERSION,
)
from .runtime import RuntimeData
from .websocket import async_register_websocket_commands

_LOGGER = logging.getLogger(__name__)


async def async_setup(hass: HomeAssistant, config: dict) -> bool:
    hass.data.setdefault(DOMAIN, {})
    async_register_websocket_commands(hass)
    return True


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    client = WorkerClient(
        async_get_clientsession(hass),
        entry.data[CONF_WORKER_URL],
        entry.data[CONF_CONNECTOR_TOKEN],
    )
    store = Store(hass, STORAGE_VERSION, f"{STORAGE_KEY}.{entry.entry_id}")
    cached = await store.async_load() or {}
    runtime = RuntimeData(
        hass=hass,
        client=client,
        home_id=entry.data[CONF_HOME_ID],
        store=store,
        cached_collections=cached.get("collections", []),
        revision=cached.get("revision", 0),
    )
    hass.data[DOMAIN][entry.entry_id] = runtime
    entry.runtime_data = runtime
    await runtime.async_refresh()

    async def _shutdown(_event) -> None:
        await store.async_save({"collections": runtime.cached_collections, "revision": runtime.revision})

    entry.async_on_unload(hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STOP, _shutdown))
    return True


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    hass.data[DOMAIN].pop(entry.entry_id, None)
    return True


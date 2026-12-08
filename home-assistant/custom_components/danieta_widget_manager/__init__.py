from __future__ import annotations

import logging
from uuid import uuid4

from homeassistant.config_entries import ConfigEntry
from homeassistant.const import EVENT_HOMEASSISTANT_STOP
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.storage import Store
from homeassistant.helpers.debounce import Debouncer

from .api import WorkerClient
from .api import WorkerError
from .const import (
    CONF_CONNECTOR_TOKEN, CONF_HOME_ID, CONF_WORKER_URL, DOMAIN, STORAGE_KEY, STORAGE_VERSION,
)
from .runtime import RuntimeData
from .materializer import materialize_collection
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

    async def _rematerialize() -> None:
        changed = False
        for source in list(runtime.cached_collections):
            if not source.get("rules"):
                continue
            materialized = materialize_collection(hass, source)
            old_ids = [(item["entityId"], item.get("source", "explicit")) for item in source.get("items", [])]
            new_ids = [(item["entityId"], item.get("source", "explicit")) for item in materialized.get("items", [])]
            if old_ids == new_ids:
                continue
            try:
                await runtime.client.save_collection(runtime.home_id, materialized)
                changed = True
            except WorkerError as err:
                runtime.last_error = str(err)
                _LOGGER.warning("No se pudo rematerializar la colección %s: %s", source.get("id"), err)
        if changed:
            await runtime.async_refresh()
            await runtime.client.event(
                runtime.home_id, str(uuid4()), runtime.revision, "collections_changed"
            )

    debouncer = Debouncer(
        hass, _LOGGER, cooldown=5.0, immediate=False, function=_rematerialize
    )
    @callback
    def _schedule_rematerialization(_event) -> None:
        hass.async_create_task(debouncer.async_call())

    for event_type in (
        "entity_registry_updated",
        "device_registry_updated",
        "area_registry_updated",
        "label_registry_updated",
    ):
        entry.async_on_unload(hass.bus.async_listen(event_type, _schedule_rematerialization))

    async def _shutdown(_event) -> None:
        await store.async_save({"collections": runtime.cached_collections, "revision": runtime.revision})

    entry.async_on_unload(hass.bus.async_listen_once(EVENT_HOMEASSISTANT_STOP, _shutdown))
    return True


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    hass.data[DOMAIN].pop(entry.entry_id, None)
    return True


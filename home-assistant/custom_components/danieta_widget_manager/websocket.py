from __future__ import annotations

from typing import Any
from uuid import uuid4

import voluptuous as vol
from homeassistant.components import websocket_api
from homeassistant.core import HomeAssistant

from .api import WorkerError
from .const import DOMAIN, EVENT_COLLECTIONS_CHANGED
from .inventory import async_inventory
from .materializer import materialize_collection
from .resolver import resolve_entities
from .models import collection_rules


def _runtime(hass: HomeAssistant, msg: dict[str, Any]):
    runtimes = hass.data.get(DOMAIN, {})
    entry_id = msg.get("entry_id")
    if entry_id and entry_id in runtimes:
        return runtimes[entry_id]
    if len(runtimes) == 1:
        return next(iter(runtimes.values()))
    raise ValueError("Debe indicarse entry_id")


def _error(connection, msg, err: Exception) -> None:
    connection.send_error(msg["id"], "worker_error", str(err))


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/inventory", vol.Optional("entry_id"): str})
@websocket_api.async_response
async def ws_inventory(hass, connection, msg):
    try:
        _runtime(hass, msg)
        connection.send_result(msg["id"], {"items": [item.as_dict() for item in async_inventory(hass)]})
    except ValueError as err:
        _error(connection, msg, err)


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/collections/list", vol.Optional("entry_id"): str, vol.Optional("refresh", default=True): bool})
@websocket_api.async_response
async def ws_collections(hass, connection, msg):
    try:
        runtime = _runtime(hass, msg)
        items = await runtime.async_refresh() if msg["refresh"] else runtime.cached_collections
        connection.send_result(msg["id"], {"items": items, "stale": runtime.last_error is not None, "error": runtime.last_error})
    except (ValueError, WorkerError) as err:
        _error(connection, msg, err)


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/collections/resolve", vol.Optional("entry_id"): str, vol.Required("collection"): dict})
@websocket_api.async_response
async def ws_resolve(hass, connection, msg):
    try:
        _runtime(hass, msg)
        collection = msg["collection"]
        explicit = [item["entityId"] for item in collection.get("items", [])]
        resolved = resolve_entities(async_inventory(hass), collection_rules(collection.get("rules", [])), explicit)
        connection.send_result(msg["id"], {"items": [item.as_dict() for item in resolved]})
    except (ValueError, KeyError) as err:
        _error(connection, msg, err)


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/collections/save", vol.Optional("entry_id"): str, vol.Required("collection"): dict})
@websocket_api.async_response
async def ws_save_collection(hass, connection, msg):
    connection.require_admin()
    try:
        runtime = _runtime(hass, msg)
        collection = materialize_collection(hass, msg["collection"])
        saved = await runtime.client.save_collection(runtime.home_id, collection)
        await runtime.async_refresh()
        await runtime.client.event(runtime.home_id, str(uuid4()), saved["revision"], "collections_changed")
        hass.bus.async_fire(EVENT_COLLECTIONS_CHANGED, {"home_id": runtime.home_id, "collection_id": saved["id"], "revision": saved["revision"]})
        connection.send_result(msg["id"], saved)
    except (ValueError, WorkerError) as err:
        _error(connection, msg, err)


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/collections/delete", vol.Optional("entry_id"): str, vol.Required("collection_id"): str})
@websocket_api.async_response
async def ws_delete_collection(hass, connection, msg):
    connection.require_admin()
    try:
        runtime = _runtime(hass, msg)
        await runtime.client.delete_collection(runtime.home_id, msg["collection_id"])
        await runtime.async_refresh()
        await runtime.client.event(runtime.home_id, str(uuid4()), runtime.revision + 1, "collections_changed")
        hass.bus.async_fire(EVENT_COLLECTIONS_CHANGED, {"home_id": runtime.home_id, "collection_id": msg["collection_id"], "deleted": True})
        connection.send_result(msg["id"])
    except (ValueError, WorkerError) as err:
        _error(connection, msg, err)


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/pairing/create", vol.Optional("entry_id"): str})
@websocket_api.async_response
async def ws_pairing(hass, connection, msg):
    try:
        runtime = _runtime(hass, msg)
        user = connection.user
        result = await runtime.client.pairing_code(runtime.home_id, user.id, user.name or "Usuario")
        connection.send_result(msg["id"], result)
    except (ValueError, WorkerError) as err:
        _error(connection, msg, err)


@websocket_api.websocket_command({vol.Required("type"): f"{DOMAIN}/diagnostics", vol.Optional("entry_id"): str})
@websocket_api.async_response
async def ws_diagnostics(hass, connection, msg):
    try:
        runtime = _runtime(hass, msg)
        connection.send_result(msg["id"], {
            "connected": runtime.last_error is None,
            "last_error": runtime.last_error,
            "collections": len(runtime.cached_collections),
            "entities": len(async_inventory(hass)),
            "revision": runtime.revision,
            "version": "1.0.0",
        })
    except ValueError as err:
        _error(connection, msg, err)


def async_register_websocket_commands(hass: HomeAssistant) -> None:
    for command in (ws_inventory, ws_collections, ws_resolve, ws_save_collection, ws_delete_collection, ws_pairing, ws_diagnostics):
        websocket_api.async_register_command(hass, command)


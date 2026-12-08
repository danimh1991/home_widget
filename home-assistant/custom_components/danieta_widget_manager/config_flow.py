from __future__ import annotations

from typing import Any

import voluptuous as vol
from homeassistant import config_entries
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.instance_id import async_get

from .api import WorkerClient, WorkerError
from .const import (
    CONF_BOOTSTRAP_TOKEN, CONF_CONNECTOR_TOKEN, CONF_HOME_ID, CONF_WORKER_URL,
    DOMAIN,
)


class DanietaConfigFlow(config_entries.ConfigFlow, domain=DOMAIN):
    VERSION = 1

    async def async_step_user(self, user_input: dict[str, Any] | None = None):
        errors: dict[str, str] = {}
        if user_input:
            worker_url = user_input[CONF_WORKER_URL].rstrip("/")
            client = WorkerClient(async_get_clientsession(self.hass), worker_url)
            try:
                await client.health()
                registration = await client.register(
                    user_input[CONF_BOOTSTRAP_TOKEN],
                    user_input["home_name"],
                    await async_get(self.hass),
                )
            except WorkerError:
                errors["base"] = "cannot_connect"
            else:
                await self.async_set_unique_id(registration["homeId"])
                self._abort_if_unique_id_configured()
                return self.async_create_entry(
                    title=user_input["home_name"],
                    data={
                        CONF_WORKER_URL: worker_url,
                        CONF_HOME_ID: registration["homeId"],
                        CONF_CONNECTOR_TOKEN: registration["connectorToken"],
                    },
                )
        schema = vol.Schema({
            vol.Required(CONF_WORKER_URL): str,
            vol.Required(CONF_BOOTSTRAP_TOKEN): str,
            vol.Required("home_name", default=self.hass.config.location_name): str,
        })
        return self.async_show_form(step_id="user", data_schema=schema, errors=errors)


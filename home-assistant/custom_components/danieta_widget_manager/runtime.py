from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any

from homeassistant.core import HomeAssistant
from homeassistant.helpers.storage import Store

from .api import WorkerClient, WorkerError


@dataclass(slots=True)
class RuntimeData:
    hass: HomeAssistant
    client: WorkerClient
    home_id: str
    store: Store[dict[str, Any]]
    cached_collections: list[dict[str, Any]] = field(default_factory=list)
    last_error: str | None = None
    revision: int = 0

    async def async_refresh(self) -> list[dict[str, Any]]:
        try:
            self.cached_collections = await self.client.collections(self.home_id)
            self.revision = max((item.get("revision", 0) for item in self.cached_collections), default=0)
            self.last_error = None
            await self.store.async_save({"collections": self.cached_collections, "revision": self.revision})
        except WorkerError as err:
            self.last_error = str(err)
        return self.cached_collections


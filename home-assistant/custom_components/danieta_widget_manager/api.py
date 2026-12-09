from __future__ import annotations

from typing import Any

from aiohttp import ClientError, ClientSession, ClientTimeout


class WorkerError(Exception):
    """Error estructurado del Worker."""


class WorkerClient:
    def __init__(self, session: ClientSession, base_url: str, connector_token: str | None = None) -> None:
        self._session = session
        self._base_url = base_url.rstrip("/")
        self._token = connector_token
        self._timeout = ClientTimeout(total=15)

    async def _request(self, method: str, path: str, **kwargs: Any) -> Any:
        headers = dict(kwargs.pop("headers", {}))
        if self._token:
            headers["Authorization"] = f"Bearer {self._token}"
        try:
            async with self._session.request(
                method, f"{self._base_url}{path}", headers=headers,
                timeout=self._timeout, **kwargs,
            ) as response:
                data = await response.json(content_type=None) if response.content_length != 0 else None
                if response.status >= 400:
                    message = (data or {}).get("error", {}).get("message", f"HTTP {response.status}")
                    raise WorkerError(message)
                return data
        except (ClientError, TimeoutError) as err:
            raise WorkerError("No se puede conectar con el Worker") from err

    async def health(self) -> dict[str, Any]:
        return await self._request("GET", "/health")

    async def register(self, bootstrap_token: str, name: str, instance_id: str) -> dict[str, Any]:
        return await self._request(
            "POST", "/api/v1/integrations/register",
            headers={"Authorization": f"Bearer {bootstrap_token}"},
            json={"name": name, "haInstanceId": instance_id, "integrationVersion": "1.0.5", "protocolVersion": "1.0"},
        )

    async def collections(self, home_id: str) -> list[dict[str, Any]]:
        data = await self._request("GET", f"/api/v1/integrations/homes/{home_id}/collections")
        return data["items"]

    async def save_collection(self, home_id: str, collection: dict[str, Any]) -> dict[str, Any]:
        collection_id = collection.get("id")
        payload = {
            key: collection[key] for key in ("name", "visibility", "type", "rules", "items", "appearance", "sections")
            if key in collection
        }
        if collection_id:
            return await self._request(
                "PUT", f"/api/v1/integrations/collections/{collection_id}",
                headers={"If-Match": f'"{collection["revision"]}"'}, json=payload,
            )
        return await self._request("POST", f"/api/v1/integrations/homes/{home_id}/collections", json=payload)

    async def delete_collection(self, home_id: str, collection_id: str) -> None:
        await self._request("DELETE", f"/api/v1/integrations/homes/{home_id}/collections/{collection_id}")

    async def pairing_code(self, home_id: str, user_id: str, display_name: str) -> dict[str, Any]:
        return await self._request(
            "POST", "/api/v1/integrations/pairing-codes",
            json={"homeId": home_id, "haUserId": user_id, "displayName": display_name},
        )

    async def event(self, home_id: str, event_id: str, revision: int, event_type: str) -> None:
        await self._request(
            "POST", "/api/v1/integrations/events",
            json={"homeId": home_id, "eventId": event_id, "revision": revision, "eventType": event_type},
        )


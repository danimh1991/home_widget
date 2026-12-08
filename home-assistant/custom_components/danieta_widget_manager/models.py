from __future__ import annotations

from dataclasses import asdict, dataclass, field
from typing import Any


@dataclass(slots=True, frozen=True)
class EntityDescriptor:
    entity_id: str
    name: str
    domain: str
    state: str
    device_class: str | None = None
    area_id: str | None = None
    device_id: str | None = None
    labels: tuple[str, ...] = ()
    icon: str | None = None
    attributes: dict[str, Any] = field(default_factory=dict)

    def as_dict(self) -> dict[str, Any]:
        value = asdict(self)
        value["labels"] = list(self.labels)
        return value


@dataclass(slots=True, frozen=True)
class Rule:
    kind: str
    operator: str
    value: str


def collection_rules(raw: list[dict[str, Any]]) -> list[Rule]:
    return [Rule(kind=item["kind"], operator=item["operator"], value=item["value"]) for item in raw]


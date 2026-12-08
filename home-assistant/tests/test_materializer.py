from danieta_widget_manager.materializer import materialize_collection
from danieta_widget_manager.models import EntityDescriptor


def test_materializer_keeps_explicit_and_marks_rule_items(monkeypatch):
    inventory = [
        EntityDescriptor("button.modo_noche", "Modo noche", "button", "unknown"),
        EntityDescriptor("light.salon", "Salón", "light", "on"),
        EntityDescriptor("light.cocina", "Cocina", "light", "off"),
    ]
    monkeypatch.setattr(
        "danieta_widget_manager.materializer.async_inventory", lambda _hass: inventory
    )
    result = materialize_collection(object(), {
        "name": "Mixta",
        "rules": [{"kind": "domain", "operator": "include", "value": "light"}],
        "items": [{"entityId": "button.modo_noche", "position": 0, "source": "explicit"}],
    })
    assert [(item["entityId"], item["source"]) for item in result["items"]] == [
        ("button.modo_noche", "explicit"),
        ("light.salon", "rule"),
        ("light.cocina", "rule"),
    ]

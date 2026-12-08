from danieta_widget_manager.models import EntityDescriptor, Rule
from danieta_widget_manager.resolver import resolve_entities


INVENTORY = [
    EntityDescriptor("light.salon", "Salón", "light", "on", area_id="salon", labels=("favorita",)),
    EntityDescriptor("light.cocina", "Cocina", "light", "off", area_id="cocina"),
    EntityDescriptor("button.encender_calefaccion", "Encender calefacción", "button", "unknown"),
]


def test_include_domain_and_exclude_area():
    result = resolve_entities(INVENTORY, [Rule("domain", "include", "light"), Rule("area", "exclude", "cocina")])
    assert [item.entity_id for item in result] == ["light.salon"]


def test_programador_button_is_generic_native_button():
    result = resolve_entities(INVENTORY, [], ["button.encender_calefaccion"])
    assert result[0].domain == "button"


def test_no_duplicates_between_rule_and_explicit_item():
    result = resolve_entities(INVENTORY, [Rule("label", "include", "favorita")], ["light.salon"])
    assert [item.entity_id for item in result] == ["light.salon"]


def test_explicit_order_is_preserved_before_dynamic_matches():
    result = resolve_entities(
        INVENTORY,
        [Rule("domain", "include", "light")],
        ["button.encender_calefaccion", "light.cocina"],
    )
    assert [item.entity_id for item in result] == [
        "button.encender_calefaccion", "light.cocina", "light.salon"
    ]


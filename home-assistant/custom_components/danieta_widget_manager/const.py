DOMAIN = "danieta_widget_manager"
VERSION = "1.0.0"
PROTOCOL_VERSION = "1.0"
CONF_WORKER_URL = "worker_url"
CONF_HOME_ID = "home_id"
CONF_CONNECTOR_TOKEN = "connector_token"
CONF_BOOTSTRAP_TOKEN = "bootstrap_token"
STORAGE_KEY = f"{DOMAIN}.cache"
STORAGE_VERSION = 1
EVENT_COLLECTIONS_CHANGED = f"{DOMAIN}_collections_changed"
SUPPORTED_DOMAINS = {
    "light", "switch", "button", "input_button", "script", "scene", "automation",
    "climate", "cover", "fan", "sensor", "binary_sensor", "person", "device_tracker",
    "weather",
}


import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

root = Path(__file__).resolve().parents[1]
source = root / "home-assistant" / "custom_components" / "danieta_widget_manager"
www = root / "home-assistant" / "www" / "danieta-widget-manager-card.js"
dist = root / "dist"
dist.mkdir(exist_ok=True)
version = json.loads((source / "manifest.json").read_text(encoding="utf-8"))["version"]
target = dist / f"danieta-widget-manager-{version}.zip"
with ZipFile(target, "w", ZIP_DEFLATED) as archive:
    for path in source.rglob("*"):
        if path.is_file() and "__pycache__" not in path.parts:
            archive.write(path, Path("custom_components/danieta_widget_manager") / path.relative_to(source))
    archive.write(www, "www/danieta-widget-manager-card.js")
print(target)


"""Check actual AGP APK output metadata of the four variants."""
import json
from pathlib import Path

base = "com.gregmking.modemade.podcasts"
outputs = Path("app/build/outputs/apk")
release_versions = set()

for skin in ("material", "nothing"):
    for build_type in ("debug", "release"):
        path = outputs / skin / build_type / "output-metadata.json"
        metadata = json.loads(path.read_text(encoding="utf-8"))
        expected = f"{base}.{skin}.debug" if build_type == "debug" else base
        if metadata["applicationId"] != expected:
            raise SystemExit(f"{path}: expected {expected}, got {metadata['applicationId']}")
        for element in metadata["elements"]:
            if not (path.parent / element["outputFile"]).is_file():
                raise SystemExit(f"{path}: missing APK {element['outputFile']}")
            if build_type == "release":
                release_versions.add((element["versionCode"], element["versionName"]))
        if not metadata["elements"]:
            raise SystemExit(f"{path}: no APKs")
        print(f"{skin} {build_type}: {expected}")

if len(release_versions) != 1:
    raise SystemExit(f"Release version mismatch: {release_versions}")

"""Check actual AGP APK output metadata of the four variants."""
import json
from zipfile import ZipFile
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
            apk_path = path.parent / element["outputFile"]
            if not apk_path.is_file():
                raise SystemExit(f"{path}: missing APK {element['outputFile']}")
            license_files = list(Path("app/src/main/res/raw").glob("license_*.txt"))
            if skin == "material":
                license_files += [Path("modemade-ui/licenses") / name for name in
                    ("GoogleSansFlex-OFL.txt", "Apache-2.0.txt", "MaterialKolor-MIT.txt")]
            else:
                license_files += [Path("modemade-ui/licenses") / name for name in
                    ("Geist-OFL.txt", "Geist-Legacy-OFL.txt", "Lucide-ISC-MIT.txt")]
            with ZipFile(apk_path) as apk:
                for notice in license_files:
                    expected_bytes = notice.read_bytes()
                    if not any(entry.file_size == len(expected_bytes) and apk.read(entry) == expected_bytes
                               for entry in apk.infolist()):
                        raise SystemExit(f"{apk_path}: missing exact notice {notice.name}")
                if apk.read("assets/silero_vad.onnx") != Path("app/src/main/assets/silero_vad.onnx").read_bytes():
                    raise SystemExit(f"{apk_path}: Silero VAD model differs from source")
            if build_type == "release":
                release_versions.add((element["versionCode"], element["versionName"]))
        if not metadata["elements"]:
            raise SystemExit(f"{path}: no APKs")
        print(f"{skin} {build_type}: {expected}")

if len(release_versions) != 1:
    raise SystemExit(f"Release version mismatch: {release_versions}")

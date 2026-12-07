#!/usr/bin/env python3
"""Generate incremental-only blueline.json for PixelOS-blueline-ota."""

from __future__ import annotations

import argparse
import hashlib
import json
import zipfile
from pathlib import Path


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def read_metadata(zip_path: Path) -> dict[str, str]:
    with zipfile.ZipFile(zip_path) as zf:
        raw = zf.read("META-INF/com/android/metadata").decode("utf-8")
    meta: dict[str, str] = {}
    for line in raw.splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            meta[k.strip()] = v.strip()
    return meta


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("deltas", nargs="+", type=Path, help="1 or 2 incremental OTA .zip files")
    parser.add_argument("--tag", required=True, help="GitHub Release tag (e.g. 20261208-0000)")
    parser.add_argument("--repo", default="indecently/PixelOS-blueline-ota", help="GitHub owner/repo")
    parser.add_argument("--version", default="17.0", help="PixelOS version")
    parser.add_argument("--output", type=Path, required=True, help="Output blueline.json path")
    args = parser.parse_args()

    incremental_entries = []
    post_timestamp = None

    for delta in args.deltas:
        meta = read_metadata(delta)
        ts = int(meta["post-timestamp"])
        if post_timestamp is None:
            post_timestamp = ts
        entry = {
            "filename": delta.name,
            "os_patch_level": meta["post-security-patch-level"],
            "os_sdk_level": int(meta["post-sdk-level"]),
            "sha256": sha256_file(delta),
            "size": delta.stat().st_size,
            "url": f"https://github.com/{args.repo}/releases/download/{args.tag}/{delta.name}",
        }
        if "pre-build" in meta:
            entry["pre_build"] = meta["pre-build"]
        if "ota-property-files" in meta:
            entry["ota_property_files"] = meta["ota-property-files"]
        incremental_entries.append(entry)

    feed = [
        {
            "datetime": post_timestamp,
            "files": [],
            "incremental": incremental_entries,
            "type": "ci",
            "version": args.version,
        }
    ]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(feed, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {args.output} with {len(incremental_entries)} incremental delta(s).")


if __name__ == "__main__":
    main()

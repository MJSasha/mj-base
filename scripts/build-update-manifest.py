#!/usr/bin/env python3
"""Write update.json and SHA256SUMS.txt next to an already signed mobile APK."""
import argparse
import hashlib
import json
import re
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository", required=True)
    parser.add_argument("--tag", required=True)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--application-id", required=True)
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--version-code", type=int, required=True)
    parser.add_argument("--channel", default="stable")
    args = parser.parse_args()

    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9-]*/[A-Za-z0-9_-][A-Za-z0-9_.-]*", args.repository):
        parser.error("--repository must be OWNER/REPOSITORY")
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", args.tag):
        parser.error("--tag must be a simple release tag without a slash")
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]*", args.channel):
        parser.error("--channel must be a simple channel name")
    if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+", args.application_id):
        parser.error("--application-id must be an Android application ID")
    if not 0 < args.version_code < 2**31 or not 0 < len(args.version_name.strip()) <= 80 or len(args.version_name) > 80:
        parser.error("Invalid release version")
    if any(ord(char) < 32 or 127 <= ord(char) <= 159 for char in args.version_name):
        parser.error("Version name contains a control character")
    if args.channel == "stable" and (not re.fullmatch(r"(0|[1-9][0-9]{0,8})(\.(0|[1-9][0-9]{0,8})){2}", args.version_name)
                                     or args.tag != f"v{args.version_name}"):
        parser.error("Stable releases require a vMAJOR.MINOR.PATCH tag matching --version-name")
    if not args.apk.is_file() or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]*\.apk", args.apk.name):
        parser.error("--apk must be a file named like App-mobile.apk")
    if not 0 < args.apk.stat().st_size <= 150 * 1024 * 1024:
        parser.error("APK exceeds the supported size or is empty")

    digest = hashlib.sha256()
    size = 0
    with args.apk.open("rb") as apk:
        for block in iter(lambda: apk.read(65536), b""):
            digest.update(block)
            size += len(block)
    if size != args.apk.stat().st_size or size > 150 * 1024 * 1024:
        parser.error("APK changed while generating update metadata")

    checksum = digest.hexdigest()
    releases = f"https://github.com/{args.repository}/releases"
    manifest = {
        "schemaVersion": 1,
        "channel": args.channel,
        "versionName": args.version_name,
        "versionCode": args.version_code,
        "releaseUrl": f"{releases}/tag/{args.tag}",
        "packages": {"mobile": {
            "packageName": args.application_id,
            "url": f"{releases}/download/{args.tag}/{args.apk.name}",
            "sha256": checksum,
            "size": size,
        }},
    }
    args.apk.with_name("update.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    args.apk.with_name("SHA256SUMS.txt").write_text(f"{checksum}  {args.apk.name}\n", encoding="utf-8")


if __name__ == "__main__":
    main()

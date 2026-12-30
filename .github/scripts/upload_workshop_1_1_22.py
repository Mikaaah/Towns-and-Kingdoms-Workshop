"""Publish the Workshop 1.1.22 TNK3 bundle to its CurseForge project."""

import hashlib
import json
import os
from pathlib import Path
import urllib.error
import urllib.request
import uuid

FILE = Path("release/1.1.22/towns-and-kingdoms-workshop-1.1.22-neoforge-1.21.1.jar")
SHA256 = "9a93b7ddc41d7d12e276a634029ce2340888f34428fc1d92394ace789a6efbb9"
BASE = "https://minecraft.curseforge.com"
PROJECT_ID = 1789377
GAME_VERSIONS = [11779, 10150, 11135]
RELATIONS = [
    {"slug":"balm","projectID":531761,"type":"requiredDependency"},
    {"slug":"waystones","projectID":245755,"type":"requiredDependency"},
    {"slug":"the-twilight-forest","projectID":227639,"type":"requiredDependency"},
    {"slug":"idas","projectID":605375,"type":"requiredDependency"},
    {"slug":"integrated-villages","projectID":661376,"type":"requiredDependency"},
    {"slug":"integrated-api","projectID":817709,"type":"requiredDependency"},
    {"slug":"lithostitched","projectID":936015,"type":"requiredDependency"},
    {"slug":"deeperdarker","projectID":659011,"type":"requiredDependency"},
    {"slug":"natures-spirit","projectID":1044992,"type":"requiredDependency"},
    {"slug":"regions-unexplored","projectID":659110,"type":"requiredDependency"},
    {"slug":"biomes-o-plenty","projectID":220318,"type":"requiredDependency"},
    {"slug":"lets-do-bloomingnature","projectID":962885,"type":"requiredDependency"},
    {"slug":"jadens-nether-expansion","projectID":1111833,"type":"requiredDependency"},
    {"slug":"enderscape","projectID":536638,"type":"requiredDependency"},
    {"slug":"the-beyond","projectID":658435,"type":"requiredDependency"},
    {"slug":"just-another-witchery-remake","projectID":1125946,"type":"requiredDependency"},
    {"slug":"ars-nouveau","projectID":401955,"type":"requiredDependency"},
    {"slug":"irons-spells-n-spellbooks","projectID":855414,"type":"requiredDependency"},
    {"slug":"thaumaturge","projectID":1628024,"type":"requiredDependency"},
    {"slug":"lendercataclysm","projectID":551586,"type":"requiredDependency"},
    {"slug":"mowzies-mobs","projectID":250498,"type":"requiredDependency"},
    {"slug":"quark","projectID":243121,"type":"requiredDependency"},
    {"slug":"supplementaries","projectID":412082,"type":"requiredDependency"},
    {"slug":"amendments","projectID":896746,"type":"requiredDependency"},
    {"slug":"create","projectID":328085,"type":"requiredDependency"},
    {"slug":"epic-structures-jungle-temples","projectID":1600197,"type":"requiredDependency"},
    {"slug":"integrated-dungeons-arise","projectID":1325457,"type":"requiredDependency"},
    {"slug":"epic-structures-witch-huts","projectID":1335768,"type":"requiredDependency"},
    {"slug":"streams-reflowing","projectID":1581408,"type":"optionalDependency"},
    {"slug":"immersive-engineering","projectID":231951,"type":"optionalDependency"},
    {"slug":"athena","projectID":841890,"type":"optionalDependency"},
    {"slug":"sophisticated-core","projectID":618298,"type":"optionalDependency"},
    {"slug":"sophisticated-backpacks","projectID":422301,"type":"optionalDependency"},
    {"slug":"create-enchantment-industry","projectID":688768,"type":"optionalDependency"},
]

def main():
    if os.environ.get("GITHUB_REPOSITORY") != "Mikaaah/Towns-and-Kingdoms-Workshop" or os.environ.get("GITHUB_REF") != "refs/heads/publish/workshop-1.1.22":
        raise SystemExit("Unexpected publishing repository or branch")
    jar = FILE.read_bytes()
    if hashlib.sha256(jar).hexdigest() != SHA256:
        raise SystemExit("Workshop 1.1.22 JAR checksum mismatch")
    token = os.environ.get("CURSEFORGE_TOKEN")
    if not token:
        raise SystemExit("The repository's CurseForge publishing token is unavailable")
    check = urllib.request.Request(
        f"https://www.curseforge.com/api/v1/mods/{PROJECT_ID}/files?pageSize=50&index=0",
        headers={"Accept": "application/json", "User-Agent": "Workshop-Release/1.1.22"},
    )
    with urllib.request.urlopen(check, timeout=60) as response:
        existing = json.load(response)
    rows = existing["data"] if isinstance(existing, dict) else existing
    for row in rows:
        if row.get("fileName") == FILE.name:
            hashes = {h["value"].lower() for h in row.get("hashes", []) if h.get("algo") == 1}
            if hashes and hashlib.sha1(jar).hexdigest() not in hashes:
                raise SystemExit("A file with this name and a different hash is already on CurseForge")
            if row.get("fileLength") and row["fileLength"] != len(jar):
                raise SystemExit("A file with this name and a different size is already on CurseForge")
            receipt = {"status": "already_uploaded", "file_id": int(row["id"]), "filename": FILE.name}
            Path("curseforge-upload-result.json").write_text(json.dumps(receipt, indent=2) + "\n")
            print(json.dumps(receipt))
            return
    headers = {"X-Api-Token": token, "User-Agent": "Workshop-Release/1.1.22"}
    request = urllib.request.Request(BASE + "/api/game/versions", headers=headers)
    with urllib.request.urlopen(request, timeout=60) as response:
        versions = json.load(response)
    environment = {entry["name"].lower(): entry["id"] for entry in versions
                   if entry["name"].lower() in {"client", "server"}}
    if set(environment) != {"client", "server"}:
        raise SystemExit("CurseForge Client and Server version tags are unavailable")
    if not set(GAME_VERSIONS).issubset({entry["id"] for entry in versions}):
        raise SystemExit("The Minecraft, NeoForge or Java version tag is unavailable")

    metadata = {
        "displayName": FILE.name,
        "releaseType": "release",
        "isMarkedForManualRelease": False,
        "changelogType": "html",
        "changelog": FILE.with_name("CHANGELOG.html").read_text(encoding="utf-8"),
        "gameVersions": GAME_VERSIONS + [environment["client"], environment["server"]],
        "relations": {"projects": RELATIONS},
    }
    boundary = uuid.uuid4().hex
    body = (
        f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n'
        "Content-Type: application/json\r\n\r\n"
        + json.dumps(metadata) + f'\r\n--{boundary}\r\n'
        + f'Content-Disposition: form-data; name="file"; filename="{FILE.name}"\r\n'
        + "Content-Type: application/java-archive\r\n\r\n"
    ).encode() + jar + f"\r\n--{boundary}--\r\n".encode()
    upload = urllib.request.Request(
        f"{BASE}/api/projects/{PROJECT_ID}/upload-file", data=body, method="POST",
        headers={**headers, "Content-Type": f"multipart/form-data; boundary={boundary}"},
    )
    # Send the upload once. Check CurseForge before retrying an ambiguous response.
    try:
        with urllib.request.urlopen(upload, timeout=180) as response:
            result = json.load(response)
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace").replace(token, "[redacted]")[:1500]
        raise SystemExit(f"CurseForge upload failed with HTTP {error.code}: {detail}") from None
    file_id = result.get("id", result.get("data", {}).get("id"))
    if not isinstance(file_id, int) or file_id <= 0:
        raise SystemExit("CurseForge did not return a valid file ID")
    url = f"https://www.curseforge.com/minecraft/mc-mods/towns-kingdoms-workshop/files/{file_id}"
    receipt = {
        "file_id": file_id, "url": url, "filename": FILE.name, "sha256": SHA256,
        "gameVersions": metadata["gameVersions"], "releaseType": metadata["releaseType"],
        "required_dependencies": sum(p["type"] == "requiredDependency" for p in RELATIONS),
    }
    Path("curseforge-upload-result.json").write_text(json.dumps(receipt, indent=2) + "\n")
    print(json.dumps(receipt))
    with Path(os.environ["GITHUB_STEP_SUMMARY"]).open("a") as summary:
        summary.write(f"CurseForge accepted Workshop 1.1.22 (release).\n\n{url}\n")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""친구들이 받는 모드팩(modpack/)을 갱신하고, 처음 한 번 가져올 Prism Launcher 묶음을 만든다.

사용법:
    ./gradlew -p client build
    python3 tools/build_modpack.py          # modpack/ 갱신 + build/ZBS-Prism.zip
    python3 tools/build_modpack.py --url http://127.0.0.1:8000/pack.toml   # 시험용 주소

modpack/을 저장소 기본 브랜치에 올리면 그때 배포된다. 플레이어는 다음 실행 때 자동으로 받는다.
묶음은 시작할 때 갱신을 받는 역할만 하므로 버전이 바뀌어도 다시 나눠줄 필요가 없다.
"""

import argparse
import hashlib
import json
import re
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK = ROOT / "modpack"

MINECRAFT = "26.4"
FABRIC_LOADER = "0.20.1"
PACK_URL = "https://raw.githubusercontent.com/sx2xoox/ZBS/HEAD/modpack/pack.toml"

RELEASES = "https://github.com/packwiz"
UPDATER = {
    "packwiz-installer-bootstrap.jar": (
        f"{RELEASES}/packwiz-installer-bootstrap/releases/download/v0.0.3/packwiz-installer-bootstrap.jar",
        "a8fbb24dc604278e97f4688e82d3d91a318b98efc08d5dbfcbcbcab6443d116c"),
    "packwiz-installer.jar": (
        f"{RELEASES}/packwiz-installer/releases/download/v0.5.14/packwiz-installer.jar",
        "c9f646908d340d84773948a9a7d98bc1dae250d35e1016dc6e2b8459760b5598"),
}


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def write(path: Path, text: str) -> bytes:
    data = text.encode()
    path.write_bytes(data)
    return data


def refresh_pack() -> str:
    version = re.search(r'^version = "(.+)"', (ROOT / "client/build.gradle.kts").read_text(), re.M).group(1)
    jar = (ROOT / f"client/build/libs/zbs-client-{version}.jar").read_bytes()
    # 파일 이름에 버전을 넣지 않아 저장소에 옛 파일이 쌓이지 않는다.
    (PACK / "mods/zbs-client.jar").write_bytes(jar)

    entries = []
    for path in sorted((PACK / "mods").iterdir()):
        meta = "metafile = true\n" if path.name.endswith(".pw.toml") else ""
        entries.append(f'[[files]]\nfile = "mods/{path.name}"\nhash = "{sha256(path.read_bytes())}"\n{meta}')
    index = write(PACK / "index.toml", 'hash-format = "sha256"\n\n' + "\n".join(entries))
    write(PACK / "pack.toml", f'''name = "ZBS"
version = "{version}"
pack-format = "packwiz:1.1.0"

[index]
file = "index.toml"
hash-format = "sha256"
hash = "{sha256(index)}"

[versions]
fabric = "{FABRIC_LOADER}"
minecraft = "{MINECRAFT}"
''')
    return version


def download(url: str, expected: str) -> bytes:
    with urllib.request.urlopen(url) as response:
        data = response.read()
    if sha256(data) != expected:
        raise SystemExit(f"내려받은 파일이 예상과 다름: {url}")
    return data


def build_instance(target: Path, url: str) -> None:
    components = [
        {"uid": "net.minecraft", "version": MINECRAFT, "important": True},
        {"uid": "net.fabricmc.intermediary", "version": MINECRAFT, "dependencyOnly": True},
        {"uid": "net.fabricmc.fabric-loader", "version": FABRIC_LOADER},
    ]
    command = f'\\"$INST_JAVA\\" -jar packwiz-installer-bootstrap.jar -bootstrap-no-update {url}'
    config = f'[General]\nConfigVersion=1.2\nInstanceType=OneSix\nname=ZBS\nOverrideCommands=true\nPreLaunchCommand="{command}"\n'
    target.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as bundle:
        bundle.writestr("instance.cfg", config)
        bundle.writestr("mmc-pack.json", json.dumps({"components": components, "formatVersion": 1}, indent=2))
        for name, (link, digest) in UPDATER.items():
            bundle.writestr(f".minecraft/{name}", download(link, digest))


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default=PACK_URL)
    parser.add_argument("--out", type=Path, default=ROOT / "build/ZBS-Prism.zip")
    args = parser.parse_args()
    version = refresh_pack()
    build_instance(args.out, args.url)
    print(f"모드 {version} → {PACK}, 묶음 → {args.out}")


if __name__ == "__main__":
    main()

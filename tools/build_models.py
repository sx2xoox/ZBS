#!/usr/bin/env python3
"""총 35정의 모델과 텍스처를 resourcepack/ 아래에 생성한다.

모델 좌표: 총구는 -Z, 위는 +Y, 1단위는 1/16블록. 총의 생김새는 gun_sheets.py에 있다.
실행: python3 tools/build_models.py  (numpy, pillow, shapely 필요)
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

from gun_shapes import corners, evenly, faces, palette
from gun_sheets import GUNS

ROOT = Path(__file__).resolve().parent.parent / "resourcepack"
ASSETS = ROOT / "assets" / "zbs"
SKIN = {"parts": "zbs:item/parts", "particle": "zbs:item/parts"}

# 종류별 자세. 화면에서 오른손이 있을 자리 (x, y, z), 크기, 3인칭에서 오른손이 있을 자리와 크기
HOLD = {
    "p9": ((-3.4, 2.2, -2.7), 0.72, (0, -1.6, -1.0), 0.5),
    "s12": ((-3.0, 2.2, 3.4), 0.62, (0, -3.6, -1.2), 0.6),
    "m9": ((-3.0, 2.2, 0.6), 0.62, (0, -2.0, -1.0), 0.55),
    "r5": ((-3.0, 2.0, 2.6), 0.62, (0, -3.6, -1.2), 0.6),
    "d7": ((-3.0, 2.1, 2.8), 0.62, (0, -3.6, -1.2), 0.6),
    "ml": ((-3.0, 2.2, 2.6), 0.60, (0, -3.6, -1.2), 0.6),
    "fun": ((-3.0, 2.0, 0.6), 0.60, (0, -2.0, -1.0), 0.55),
}
# 덩치 큰 총은 조금 작게, 낮게 들어 오른쪽 시야를 비운다. (화면 속 오른손 자리, 크기)
SMALLER = {
    "fun_potato": ((-2.9, 1.5, 0.6), 0.47), "fun_slime": ((-3.0, 1.8, 0.6), 0.51), "fun_dart": ((-3.0, 1.8, 0.6), 0.52),
    "d7_heavy": ((-3.0, 1.9, 2.4), 0.56),
}
# 노리쇠 움직임 (방식, 거리). 적지 않으면 쏠 때마다 저절로 왕복한다.
BOLTS = {
    "p9_revolver": ("hammer", 0.7), "s12_pump": ("pump", 4.2), "s12_slug": ("pump", 4.0), "s12_wide": ("pump", 3.4),
    "s12_double": ("break", 0), "d7_bolt": ("turn", 4.6), "d7_heavy": ("turn", 5.0),
}
# 쏜 뒤 손으로 약실을 채우기 시작하는 때(초). build_sounds.py의 rack과 같다.
RACKS = {"s12_pump": 0.36, "s12_slug": 0.38, "s12_wide": 0.42, "d7_bolt": 0.5, "d7_heavy": 0.62}
# 탄창이 빠져나가는 쪽 (x, y, z). 적지 않으면 아래로 뺀다.
MAGS = {
    "p9_revolver": ("cylinder", (-2.2, -0.6, 0)), "ml_standard": ("ram", (0, 3.0, -13)), "ml_long": ("ram", (0, 2.8, -13)),
    "fun_potato": ("free", (0, -7, -13)), "fun_slime": ("free", (-3, 12, 0)), "fun_dart": ("free", (4, -12, 2)),
}
# 조준기가 슬라이드와 함께 움직이는 권총
SLIDE_SIGHTS = {"p9_standard", "p9_silent", "p9_burst"}
# 조준할 때 총 윗면이 닿는 높이. 화면 조준기의 아랫변이 총 위에 얹힌다 (화면 높이의 절반이 1).
SEAT = {"d7": 0.64, "ml": 0.29, "fun": 0.20}
# 조준할 때 눈에서 창까지의 거리(블록). 권총은 팔을 뻗는다.
EYE = {"p9": 0.56}
YAW = 2  # 손에 든 총이 화면 가운데를 향하도록 트는 각도


def turn(axis, degrees):
    c, s = np.cos(np.radians(degrees)), np.sin(np.radians(degrees))
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]] if axis == "x" else [[c, 0, s], [0, 1, 0], [-s, 0, c]])


def bring(point, to, matrix, scale):
    """모델의 한 점이 화면의 to에 오게 하는 이동."""
    return [round(float(t), 3) for t in np.array(to) - matrix @ (np.array(point) - 8) * scale]


def display(gun, hold):
    """손잡이를 기준으로 자세를 맞춘다. 총마다 길이가 달라도 손은 같은 자리에 있다."""
    at, size, worn_at, worn = hold
    grip = (8, gun.right[1], gun.right[0])
    first = {"rotation": [0, YAW, 0], "translation": bring(grip, at, turn("y", YAW), size), "scale": [size] * 3}
    other = {"rotation": [75, 0, 0], "translation": bring(grip, worn_at, turn("x", 75), worn), "scale": [worn] * 3}
    points = np.concatenate([corners(e) for e in gun.elements])
    low, high = points.min(0), points.max(0)
    icon = round(min(1, 15 / (high - low).max()), 3)
    flat = {"rotation": [0, 90, 0], "translation": bring((low + high) / 2, (0, 0, 0), turn("y", 90), icon), "scale": [icon] * 3}
    return {
        "firstperson_righthand": first, "firstperson_lefthand": first,
        "thirdperson_righthand": other, "thirdperson_lefthand": other, "gui": flat, "fixed": flat,
        "ground": {"rotation": [0, 0, 90], "translation": [0, 1, 0], "scale": [0.4] * 3},
    }


def aim_display(gun, scale):
    # 클라이언트의 손 위치 (0.56, -0.52, -0.72)를 상쇄하고 조준기를 눈앞에 둔다.
    eye = EYE.get(gun.kind, 0.42)
    away = 16 * (0.72 - eye) - (gun.lens - 8) * scale
    drop = SEAT.get(gun.kind, 0.30) * np.tan(np.radians(35)) * eye * 16
    move = {"rotation": [0, 0, 0], "scale": [scale] * 3,
            "translation": [round(-0.56 * 16, 3), round(0.52 * 16 - (gun.rail - 8) * scale - drop, 3), round(away, 3)]}
    left = {**move, "translation": [-move["translation"][0], *move["translation"][1:]]}
    return {"firstperson_righthand": move, "firstperson_lefthand": left}


def flash_model(gun, shown, size):
    """총구 화염. 모델은 한가운데에 만들고 표시 위치를 총구만큼 옮긴다."""
    whole = {"uv": [0, 0, 16, 16], "texture": "#flash"}
    r = size / 2
    elements = [{"from": [8 - r, 8 - r, 8], "to": [8 + r, 8 + r, 8], "faces": {"north": whole, "south": whole}}]
    for side, faces in (([0, r], ("east", "west")), ([r, 0], ("up", "down"))):
        elements.append({"from": [8 - side[0], 8 - side[1], 8 - size * 0.9],
                         "to": [8 + side[0], 8 + side[1], 8 + size * 0.1], "faces": {f: whole for f in faces}})
    for element in elements:
        element["light_emission"] = 15
        element["shade"] = False
    held = shown["firstperson_righthand"]
    move = np.array([0, gun.muzzle[1] - 8, gun.muzzle[0] - 8]) * held["scale"]
    first = {**held, "translation": [round(float(t), 3) for t in np.array(held["translation"]) + turn("y", YAW) @ move]}
    return {"textures": {"flash": "zbs:item/flash", "particle": "zbs:item/flash"}, "elements": elements,
            "display": {"firstperson_righthand": first, "firstperson_lefthand": first}}


def flash_texture():
    size = 32
    grid = (np.arange(size) + 0.5) / size * 2 - 1
    x, y = np.meshgrid(grid, grid)
    radius, angle = np.hypot(x, y), np.arctan2(y, x)
    reach = 0.42 + 0.34 * np.abs(np.cos(angle * 2.5 + 0.4)) ** 3 + 0.16 * np.abs(np.sin(angle * 4 + 1)) ** 2
    heat = np.clip(1 - radius / reach, 0, 1)
    image = np.zeros((size, size, 4))
    image[..., 0] = 255
    image[..., 1] = 150 + 105 * np.clip(heat * 2.2, 0, 1)
    image[..., 2] = 50 + 190 * np.clip(heat * 2.4 - 0.5, 0, 1)
    image[..., 3] = np.where(heat > 0.06, 255 * np.clip(0.35 + heat * 1.6, 0, 1), 0)
    return Image.fromarray(image.astype("uint8"), "RGBA")


def hole_texture():
    size = 16
    rng = np.random.default_rng(9)
    grid = np.arange(size) + 0.5 - size / 2
    x, y = np.meshgrid(grid, grid)
    radius = np.hypot(x, y) + rng.normal(0, 0.5, (size, size))
    image = np.zeros((size, size, 4))
    image[radius < 6.4] = [92, 88, 82, 150]
    image[radius < 4.4] = [48, 45, 42, 235]
    image[radius < 2.6] = [14, 13, 12, 255]
    return Image.fromarray(image.astype("uint8"), "RGBA")


def rig(name, gun):
    """모드가 손과 부품을 놓을 자리. 좌표는 모델과 같다."""
    def of(part):
        found = [corners(e) for e, p in zip(gun.elements, gun.parts) if p == part]
        return np.concatenate(found) if found else None

    bolt, mag = of("bolt"), of("mag")
    data = {"right": [8, gun.right[1], gun.right[0]], "left": [8, gun.left[1], gun.left[0]],
            "half": gun.half, "grip": gun.hold, "muzzle": [8, gun.muzzle[1], gun.muzzle[0]]}
    if name in SLIDE_SIGHTS:
        data["slides"] = True
    if "sight" in gun.parts:
        data["sights"] = True
    if bolt is not None:
        style, travel = BOLTS.get(name, ("slide", 2.4 if name[:2] == "p9" else 2.8))
        low, high = bolt.min(0), bolt.max(0)
        middle = (low + high) / 2
        data |= {"bolt": style, "travel": travel, "rack": RACKS.get(name, 0), "handle": [high[0], middle[1], middle[2]]}
        # 부품이 도는 축. 따로 적지 않은 총은 부품의 가운데를 돈다.
        data["hinge"] = [8, *gun.hinge[::-1]] if gun.hinge else [8, middle[1], middle[2]]
    if mag is not None:
        style, out = MAGS.get(name, ("box", (0, -15, 4)))
        low = mag[mag[:, 1] < mag[:, 1].min() + 2.5]
        data |= {"mag": style, "out": out, "hold": [8, mag[:, 1].min() + 0.8, low[:, 2].mean()],
                 "axis": [8, (mag[:, 1].min() + mag[:, 1].max()) / 2, 8]}
    return json.loads(json.dumps(data, default=float), parse_float=lambda x: round(float(x), 3))


def solid(boxes):
    """손이나 탄피처럼 가운데(8, 8, 8)를 기준으로 만든 작은 모델."""
    elements = [evenly({"from": [round(8 + t, 3) for t in (x0, y0, z0)], "to": [round(8 + t, 3) for t in (x1, y1, z1)],
                        "faces": faces(material)}) for x0, x1, y0, y1, z0, z1, material in boxes]
    return {"textures": SKIN, "elements": elements,
            "display": {"firstperson_righthand": {"scale": [1, 1, 1]}, "firstperson_lefthand": {"scale": [1, 1, 1]}}}


def hands():
    """각진 전술 장갑. 손등은 차콜, 손가락은 검정."""
    # 세운 손잡이를 쥔 주먹. 방아쇠는 -Z 쪽이다.
    fist = [(-1.15, 1.4, -1.9, 1.7, -0.9, 1.7, "charcoal"), (1.4, 1.65, -1.2, 1.2, -0.5, 1.3, "jet"),
            (-1.6, -1.05, 1.0, 1.8, -0.9, 1.4, "jet"), (-1.05, 1.2, -1.6, 1.3, 1.7, 2.6, "charcoal")]
    for i in range(4):
        y = -1.85 + i * 0.9
        fist += [(-1.55, 1.5, y, y + 0.78, -1.75, -0.85, "jet"), (-1.6, -1.1, y, y + 0.78, -1.2, 0.3, "jet")]
    # 아래에서 받친 손. 위쪽 y=0이 총 밑면이다.
    cup = [(-1.35, 1.35, -1.25, 0.0, -1.9, 1.8, "charcoal"), (-0.9, 0.9, -1.5, -1.2, -1.2, 1.1, "jet"),
           (-1.75, -1.15, -1.0, 1.5, -0.9, 0.1, "jet"), (-1.1, 1.1, -1.4, -0.1, 1.7, 2.8, "charcoal")]
    for i in range(4):
        z = -1.9 + i * 0.95
        cup.append((1.15, 1.75, -1.0, 1.4 - 0.12 * abs(i - 1.5), z, z + 0.82, "jet"))
    return fist, cup


# 손목 띠, 밝은 줄 하나, 무늬 없는 소매
ARM = [(-1.25, 1.25, -1.15, 1.15, -0.6, 1.4, "charcoal"), (-1.5, 1.5, -1.4, 1.4, 1.2, 2.4, "jet"),
       (-1.65, 1.65, -1.55, 1.55, 2.4, 6.4, "charcoal"), (-1.75, 1.75, -1.65, 1.65, 6.4, 7.1, "white"),
       (-1.85, 1.85, -1.75, 1.75, 7.1, 15.0, "charcoal")]


def smoke_texture(step):
    size = 32
    rng = np.random.default_rng(20 + step)
    grid = (np.arange(size) + 0.5) / size * 2 - 1
    x, y = np.meshgrid(grid, grid)
    puff = np.zeros((size, size))
    for _ in range(9):
        a, r = rng.uniform(0, 2 * np.pi), rng.uniform(0.0, 0.45)
        puff += np.exp(-((x - r * np.cos(a)) ** 2 + (y - r * np.sin(a)) ** 2) / 0.05)
    puff *= np.clip(1.15 - np.hypot(x, y), 0, 1)
    puff = np.floor(np.clip(puff / puff.max(), 0, 1) * 5) / 5
    image = np.zeros((size, size, 4))
    image[..., :3] = (188, 184, 176)
    image[..., 3] = puff * (120, 84, 50, 24)[step]
    return Image.fromarray(image.astype("uint8"), "RGBA")


def card(texture, glow=15):
    """가운데를 기준으로 눈을 마주 보는 판 하나."""
    face = {"uv": [0, 0, 16, 16], "texture": "#card"}
    return {"textures": {"card": f"zbs:item/{texture}", "particle": f"zbs:item/{texture}"},
            "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"south": face},
                          "light_emission": glow, "shade": False}],
            "display": {"firstperson_righthand": {"scale": [1, 1, 1]}, "firstperson_lefthand": {"scale": [1, 1, 1]}}}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n")


def item(name, model):
    write(ASSETS / "models" / "item" / f"{name}.json", model)
    # 꺼내는 동작은 모드가 직접 그린다.
    write(ASSETS / "items" / f"{name}.json",
          {"model": {"type": "minecraft:model", "model": f"zbs:item/{name}"}, "hand_animation_on_swap": False})


def main():
    for old in [*(ASSETS / "models" / "item").glob("*.json"), *(ASSETS / "items").glob("*.json")]:
        old.unlink()
    pictures = ASSETS / "textures" / "item"
    pictures.mkdir(parents=True, exist_ok=True)
    for old in pictures.glob("*.png"):
        old.unlink()
    flash_texture().save(pictures / "flash.png")
    hole_texture().save(pictures / "hole.png")
    palette().save(pictures / "parts.png")
    for step in range(4):
        smoke_texture(step).save(pictures / f"smoke_{step}.png")
        item(f"smoke_{step}", card(f"smoke_{step}", 0))
    rigs = {}
    fist, cup = hands()
    item("hand_fist", solid(fist))
    item("hand_cup", solid(cup))
    item("arm", solid(ARM))
    item("casing_brass", solid([(-0.3, 0.3, -0.3, 0.3, -0.9, 0.7, "brass"), (-0.36, 0.36, -0.36, 0.36, 0.7, 0.9, "brass")]))
    item("casing_shell", solid([(-0.5, 0.5, -0.5, 0.5, -1.4, 0.7, "red"), (-0.55, 0.55, -0.55, 0.55, 0.6, 1.2, "brass")]))
    for name, build in GUNS.items():
        gun = build()
        gun.kind = name.split("_")[0]
        hold = HOLD[gun.kind]
        hold = (*SMALLER.get(name, hold[:2]), *hold[2:])
        shown = display(gun, hold)
        rigs[name] = rig(name, gun)
        for part in ("body", "bolt", "mag", "sight"):
            elements = [evenly(e) for e, p in zip(gun.elements, gun.parts) if p == part]
            if elements:
                item(f"{name}_{part}", {"textures": SKIN, "elements": elements, "display": shown})
        item(name, {"textures": SKIN, "elements": [evenly(e) for e in gun.elements], "display": shown})
        # 모드는 조준 자세를 이 모델의 display에서 읽는다.
        write(ASSETS / "models" / "item" / f"{name}_aim.json",
              {"parent": f"zbs:item/{name}", "display": aim_display(gun, hold[1])})
        item(f"{name}_flash", flash_model(gun, shown, 14 if name[:2] in ("s1", "ml", "d7") else 10))
    write(ASSETS / "rigs.json", rigs)
    face = {"uv": [0, 0, 16, 16], "texture": "#hole"}
    item("bullet_hole", {"textures": {"hole": "zbs:item/hole", "particle": "zbs:item/hole"},
                         "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"north": face, "south": face}}]})
    write(ROOT / "pack.mcmeta",
          {"pack": {"description": "ZBS", "min_format": 104, "max_format": 104}})


if __name__ == "__main__":
    main()

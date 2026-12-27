#!/usr/bin/env python3
"""게임 없이 모델을 확인한다. 옆모습이나 1인칭 시점을 한 장으로 그린다.

1인칭은 클라이언트의 손 위치(0.56, -0.52, -0.72)와 시야각 70도를 그대로 따른다.
실행: python3 tools/preview_models.py 출력.png [이름 앞부분 ...] [--first]
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "resourcepack" / "assets" / "zbs"
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.62, "west": 0.62}
CORNERS = {  # 면의 왼쪽 위부터 시계 방향
    "north": ((1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)),
    "south": ((0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)),
    "east": ((1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)),
    "up": ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)),
    "down": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)),
}


def rotation(axis, degrees):
    c, s = np.cos(np.radians(degrees)), np.sin(np.radians(degrees))
    return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]],
                     "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]],
                     "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def picture(name):
    return np.asarray(Image.open(ASSETS / "textures" / "item" / f"{name.split('/')[-1]}.png").convert("RGBA"), float)


def quads(model):
    textures = {key: picture(name) for key, name in model["textures"].items()}
    for element in model["elements"]:
        lo, hi = np.array(element["from"]), np.array(element["to"])
        for face, spec in element["faces"].items():
            points = np.array([[hi[i] if c[i] else lo[i] for i in range(3)] for c in CORNERS[face]], float)
            if "rotation" in element:
                origin = np.array(element["rotation"]["origin"])
                points = (points - origin) @ rotation(element["rotation"]["axis"],
                                                      element["rotation"]["angle"]).T + origin
            yield points / 16 - 0.5, spec["uv"], SHADE[face], textures[spec["texture"][1:]]


def place(points, transform):
    rx, ry, rz = transform["rotation"]
    matrix = rotation("x", rx) @ rotation("y", ry) @ rotation("z", rz)
    return points * transform["scale"] @ matrix.T + np.array(transform["translation"]) / 16


def render(model, slot, size, background=(0x8f, 0x92, 0x8e)):
    w, h = size
    image = np.tile(np.array(background, float), (h, w, 1))
    depth = np.full((h, w), np.inf)
    for points, uv, shade, texture in sorted(quads(model), key=lambda q: q[3][..., 3].min() < 255):
        if slot == "side":
            p = points @ rotation("y", 90).T
            scale = w / 3.1
            screen = np.stack([w * 0.5 + (p[:, 0] + 0.28) * scale, h * 0.5 - (p[:, 1] + 0.05) * scale], 1)
            z = -p[:, 2]
            inverse = np.ones(4)
        else:
            p = place(points, model["display"]["firstperson_righthand"]) + (0.56, -0.52, -0.72)
            if (p[:, 2] > -0.05).any():
                p[:, 2] = np.minimum(p[:, 2], -0.05)
            focal = h / 2 / np.tan(np.radians(35))
            screen = np.stack([w / 2 + p[:, 0] / -p[:, 2] * focal, h / 2 - p[:, 1] / -p[:, 2] * focal], 1)
            z = -p[:, 2]
            inverse = 1 / z
        tex = np.array([[uv[0], uv[1]], [uv[2], uv[1]], [uv[2], uv[3]], [uv[0], uv[3]]])
        for tri in ((0, 1, 2), (0, 2, 3)):
            fill(image, depth, screen[list(tri)], z[list(tri)], inverse[list(tri)], tex[list(tri)], shade, texture)
    return Image.fromarray(image.clip(0, 255).astype("uint8"))


def fill(image, depth, s, z, inverse, tex, shade, texture):
    h, w = depth.shape
    x0, y0 = np.floor(s.min(0)).astype(int).clip(0)
    x1, y1 = np.ceil(s.max(0)).astype(int) + 1
    x1, y1 = min(x1, w), min(y1, h)
    area = (s[1, 0] - s[0, 0]) * (s[2, 1] - s[0, 1]) - (s[2, 0] - s[0, 0]) * (s[1, 1] - s[0, 1])
    if x0 >= x1 or y0 >= y1 or abs(area) < 1e-9:
        return
    gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
    b1 = ((gx - s[0, 0]) * (s[2, 1] - s[0, 1]) - (s[2, 0] - s[0, 0]) * (gy - s[0, 1])) / area
    b2 = ((s[1, 0] - s[0, 0]) * (gy - s[0, 1]) - (gx - s[0, 0]) * (s[1, 1] - s[0, 1])) / area
    b = np.stack([1 - b1 - b2, b1, b2], -1)
    inside = (b >= -1e-9).all(-1)
    weight = b * inverse
    weight /= weight.sum(-1, keepdims=True)
    d = weight @ z
    window = depth[y0:y1, x0:x1]
    hit = inside & (d < window)
    window[hit] = d[hit]
    t = (weight[hit] @ tex / 16 * texture.shape[0]).astype(int).clip(0, texture.shape[0] - 1)
    color = texture[t[:, 1], t[:, 0]]
    alpha = color[:, 3:] / 255
    canvas = image[y0:y1, x0:x1]
    canvas[hit] = canvas[hit] * (1 - alpha) + color[:, :3] * shade * alpha


def main():
    """5정씩 한 줄. 인자로 이름의 앞부분을 주면 그것만 그린다. --first는 1인칭 허리와 조준."""
    args = [a for a in sys.argv[2:] if not a.startswith("--")]
    first = "--first" in sys.argv
    names = sorted(p.stem for p in (ASSETS / "models" / "item").glob("*.json")
                   if p.stem.split("_")[0] in ("p9", "s12", "m9", "r5", "d7", "ml", "fun")
                   and not p.stem.endswith(("_aim", "_flash", "_body", "_bolt", "_mag", "_sight"))
                   and (not args or p.stem.startswith(tuple(args))))
    w, h = (300, 338) if first else (300, 170)
    sheet = Image.new("RGB", (w * 5, h * -(-len(names) // 5)), (0x8f, 0x92, 0x8e))
    for index, name in enumerate(names):
        x, y = index % 5 * w, index // 5 * h
        model = json.loads((ASSETS / "models" / "item" / f"{name}.json").read_text())
        if first:
            sheet.paste(render(model, "first", (w - 2, 168), (0x6f, 0x76, 0x78)), (x, y))
            model["display"] = json.loads((ASSETS / "models" / "item" / f"{name}_aim.json").read_text())["display"]
            sheet.paste(render(model, "first", (w - 2, 168), (0x6f, 0x76, 0x78)), (x, y + 169))
        else:
            sheet.paste(render(model, "side", (w - 2, h - 2)), (x, y))
    sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()

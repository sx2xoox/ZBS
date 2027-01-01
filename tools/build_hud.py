#!/usr/bin/env python3
"""전투 화면의 판과 총 실루엣을 만든다. 색은 모드가 입힌다.

실행: python3 tools/build_hud.py  (build_models.py를 먼저 돌려야 한다)
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from build_cards import save
from gun_shapes import corners

MODELS = Path(__file__).resolve().parent.parent / "resourcepack/assets/zbs/models/item"
KINDS = ("p9", "s12", "m9", "r5", "d7", "ml", "fun")
DENSITY, SMOOTH = 2, 4


def shape(width, height, points):
    k = DENSITY * SMOOTH
    mask = Image.new("L", (width * k, height * k))
    ImageDraw.Draw(mask).polygon([(x * k, y * k) for x, y in points], fill=255)
    return white(mask.resize((width * DENSITY, height * DENSITY), Image.BOX))


def white(mask):
    image = Image.new("RGBA", mask.size, (255, 255, 255, 0))
    image.putalpha(mask)
    return image


def chamfer(w, h, cut):
    """왼쪽 위와 오른쪽 아래를 깎은 판."""
    return [(cut, 0), (w, 0), (w, h - cut), (w - cut, h), (0, h), (0, cut)]


def edge(w, h, cut, width):
    """판의 테두리만."""
    k = DENSITY * SMOOTH
    mask = Image.new("L", (w * k, h * k))
    pen = ImageDraw.Draw(mask)
    pen.polygon([(x * k, y * k) for x, y in chamfer(w, h, cut)], fill=255)
    s = width
    inner = [(cut + s * 0.42, s), (w - s, s), (w - s, h - cut - s * 0.42), (w - cut - s * 0.42, h - s), (s, h - s),
             (s, cut + s * 0.42)]
    pen.polygon([(x * k, y * k) for x, y in inner], fill=0)
    return white(mask.resize((w * DENSITY, h * DENSITY), Image.BOX))


def silhouette(name):
    """옆에서 본 총. 총구가 왼쪽이고 부품 경계는 가는 틈으로 남긴다."""
    model = json.loads((MODELS / f"{name}.json").read_text())
    width, height = 168, 56
    k = DENSITY * SMOOTH
    sides = [corners(e)[:, [2, 1]] for e in model["elements"]]
    everything = np.concatenate(sides)
    low, high = everything.min(0), everything.max(0)
    scale = min((width - 4) / (high[0] - low[0]), (height - 4) / (high[1] - low[1]), 5.2)
    mask = Image.new("L", (width * k, height * k))
    pen = ImageDraw.Draw(mask)
    for points in sides:
        # 오른쪽 끝에 붙이고 위아래로는 가운데 둔다.
        x = width - 2 - (high[0] - points[:, 0]) * scale
        y = height / 2 - (points[:, 1] - (low[1] + high[1]) / 2) * scale
        hull = outline(np.stack([x, y], 1))
        pen.polygon([(a * k, b * k) for a, b in hull], fill=255)
    return white(mask.resize((width * DENSITY, height * DENSITY), Image.BOX))


def outline(points):
    """볼록 껍질."""
    points = sorted(set(map(tuple, points.round(4))))

    def turn(a, b, c):
        return (b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0])

    def half(items):
        chain = []
        for p in items:
            while len(chain) > 1 and turn(chain[-2], chain[-1], p) <= 0:
                chain.pop()
            chain.append(p)
        return chain[:-1]
    return half(points) + half(points[::-1])


def person():
    """살아 있는 사람 하나."""
    k = DENSITY * SMOOTH
    mask = Image.new("L", (16 * k, 20 * k))
    pen = ImageDraw.Draw(mask)
    for points in ([(5, 1), (9, 0), (12, 2), (11, 8), (7, 9), (4, 7)],
                   [(1, 14), (4, 10), (13, 10), (15, 13), (14, 20), (0, 20)]):
        pen.polygon([(x * k, y * k) for x, y in points], fill=255)
    return white(mask.resize((16 * DENSITY, 20 * DENSITY), Image.BOX))


def struck():
    """맞은 쪽을 가리키는 호. 가운데가 두껍고 끝으로 갈수록 가늘다. 밝은 곳에서도 보이게 어두운 테를 두른다."""
    k = DENSITY * SMOOTH
    w, h, radius = 240, 56, 176

    def arc(grow):
        mask = Image.new("L", (w * k, h * k))
        turns = np.radians(np.linspace(-33, 33, 60))
        # 그림의 한가운데가 반지름 자리다.
        half = 7 * (1 - (turns / turns[-1]) ** 2) + grow
        points = [((w / 2 + (radius + t) * np.sin(a)) * k, (h / 2 + radius - (radius + t) * np.cos(a)) * k)
                  for a, t in zip(turns, half)]
        points += [((w / 2 + (radius - t) * np.sin(a)) * k, (h / 2 + radius - (radius - t) * np.cos(a)) * k)
                   for a, t in zip(turns[::-1], half[::-1])]
        pen = ImageDraw.Draw(mask)
        pen.polygon(points, fill=255)
        pen.polygon([((w / 2 + x) * k, y * k) for x, y in
                     [(-13 - grow, h / 2 - 4), (0, h / 2 - 21 - grow * 1.6), (13 + grow, h / 2 - 4)]], fill=255)
        return np.asarray(mask.resize((w * DENSITY, h * DENSITY), Image.BOX), float) / 255
    ink, red = arc(1.6) * 0.6, arc(0)
    alpha = red + ink * (1 - red)
    color = np.stack([(c * red + d * ink * (1 - red)) / np.maximum(alpha, 1e-6)
                      for c, d in zip((228, 56, 40), (18, 20, 23))] + [alpha * 255], -1)
    return Image.fromarray(color.round().clip(0, 255).astype(np.uint8), "RGBA")


def main():
    save(struck(), "hud-struck")
    save(shape(520, 176, chamfer(520, 176, 18)), "hud-fallen")
    save(shape(320, 96, chamfer(320, 96, 18)), "hud-health")
    save(shape(352, 112, chamfer(352, 112, 18)), "hud-ammo")
    save(shape(48, 48, chamfer(48, 48, 10)), "hud-tile")
    save(edge(48, 48, 10, 2), "hud-tile-line")
    save(shape(560, 68, [(0, 0), (560, 0), (532, 60), (352, 60), (344, 68), (216, 68), (208, 60), (28, 60)]), "hud-score")
    save(shape(250, 40, [(0, 0), (250, 0), (234, 40), (16, 40)]), "hud-tag")
    save(shape(82, 40, [(0, 0), (82, 0), (66, 40), (16, 40)]), "hud-tag-head")
    save(shape(520, 56, chamfer(520, 56, 14)), "hud-note")
    save(shape(104, 88, chamfer(104, 88, 18)), "hud-count")
    save(shape(420, 76, chamfer(420, 76, 16)), "hud-watch")
    for width in range(80, 641, 20):
        save(shape(width, 30, chamfer(width, 30, 9)), f"hud-row-{width}")
    save(person(), "hud-person")
    names = sorted(p.stem for p in MODELS.glob("*.json") if p.stem.split("_")[0] in KINDS and p.stem.count("_") == 1)
    for name in names:
        save(silhouette(name), f"gun-{name}")
    print(f"총 실루엣 {len(names)}개")


if __name__ == "__main__":
    main()

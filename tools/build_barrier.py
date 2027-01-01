#!/usr/bin/env python3
"""자기장 벽의 무늬 두 장. 옅은 막과 그 위를 흐르는 전류. 사방이 이어진다.

실행: python3 tools/build_barrier.py
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

SIZE = 256
OUT = Path(__file__).resolve().parent.parent / "client/src/main/resources/assets/zbs/textures/misc"
rng = np.random.default_rng(11)


def smooth(cells_x, cells_y):
    """이어지는 0~1 얼룩."""
    grid = rng.random((cells_y, cells_x))
    y, x = np.mgrid[0:SIZE, 0:SIZE] / SIZE
    x, y = x * cells_x, y * cells_y
    ix, iy = x.astype(int), y.astype(int)
    fx, fy = x - ix, y - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    at = lambda dy, dx: grid[(iy + dy) % cells_y, (ix + dx) % cells_x]
    return (at(0, 0) * (1 - fx) + at(0, 1) * fx) * (1 - fy) + (at(1, 0) * (1 - fx) + at(1, 1) * fx) * fy


def write(name, color, alpha):
    data = np.empty((SIZE, SIZE, 4))
    data[..., :3] = color
    data[..., 3] = np.clip(alpha, 0, 1) * 255
    Image.fromarray(data.round().astype("uint8"), "RGBA").save(OUT / f"{name}.png", optimize=True)
    (OUT / f"{name}.png.mcmeta").write_text(json.dumps({"texture": {"blur": True}}) + "\n")


def field():
    """세로로 긴 결이 비치는 막."""
    streaks = 0.5 * smooth(40, 3) + 0.3 * smooth(90, 5) + 0.2 * smooth(7, 4)
    write("barrier", 255, 0.50 + 0.75 * (streaks - 0.35))


def arcs():
    """들쭉날쭉한 가는 전류. 굵은 줄기는 세로로 이어지고 잔가지는 비스듬히 끊긴다."""
    x = np.arange(SIZE)[None, :]
    glow = np.zeros((SIZE, SIZE))

    def bolt(xs, rows, strength):
        for row, center in zip(rows, xs):
            off = np.abs((x[0] - center + SIZE / 2) % SIZE - SIZE / 2)
            glow[row % SIZE] = np.maximum(glow[row % SIZE], strength[row % len(strength)] *
                                          (np.exp(-(off / 0.9) ** 2) + 0.38 * np.exp(-(off / 6) ** 2)))

    rows = np.arange(SIZE)
    for start in (34, 148):
        wander = sum(a * np.sin(2 * np.pi * (k * rows / SIZE + p)) for k, a, p in
                     zip((1, 2, 5, 11, 23), (13, 8, 4.5, 2.4, 1.3), rng.random(5)))
        fade = 0.55 + 0.45 * smooth(1, 6)[:, 0]
        bolt(start + wander, rows, fade)
        for _ in range(4):
            at, size = rng.integers(SIZE), rng.integers(24, 60)
            slope = rng.choice([-1, 1]) * rng.uniform(0.5, 1.1)
            step = np.arange(size)
            jag = np.repeat(rng.normal(0, 1.6, size // 4 + 1), 4)[:size]
            strength = np.zeros(SIZE)
            strength[(at + step) % SIZE] = np.linspace(0.75, 0, size)
            bolt(start + wander[at] + slope * step + jag, at + step, strength)
    write("barrier_arcs", 255, glow)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    field()
    arcs()

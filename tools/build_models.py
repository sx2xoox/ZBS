#!/usr/bin/env python3
"""총기·아이템 모델과 텍스처를 resourcepack/ 아래에 생성한다.

모델 좌표: 총구는 -Z, 위는 +Y, 1단위는 1/16블록. 부품은 좌우 대칭이라 두께만 적는다.
실행: python3 tools/build_models.py  (numpy, pillow 필요)
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "resourcepack"
ASSETS = ROOT / "assets" / "zbs"

# 재질별 16x16 칸을 4x4로 붙인 한 장짜리 텍스처. 이름 순서가 칸 순서다.
MATERIALS = {
    #            바탕색      얼룩  긁힘(밝은 줄)  녹
    "steel":    ("4a4b4a", 5, 5, 0.008),
    "worn":     ("626260", 6, 7, 0.025),
    "dark":     ("2b2c2b", 4, 3, 0.00),
    "polymer":  ("353632", 3, 2, 0.00),
    "olive":    ("4b5343", 5, 3, 0.00),
    "wood":     ("6b4a30", 7, 2, 0.00),
    "walnut":   ("4c3422", 6, 2, 0.00),
    "brass":    ("a07c3c", 9, 5, 0.00),
    "copper":   ("8a5434", 8, 4, 0.00),
    "shell":    ("7e2f26", 6, 2, 0.00),
    "card":     ("8c7a5a", 7, 0, 0.00),
    "tin":      ("8d8f8c", 6, 6, 0.02),
    "label":    ("5f6e74", 6, 2, 0.00),
    "rust":     ("6e4a36", 12, 3, 0.25),
    "lens":     ("3c4a4a", 3, 0, 0.00),
    "blade":    ("9a9c98", 5, 9, 0.015),
}
CELL = 16
GRID = 4


def texture():
    rng = np.random.default_rng(4)
    atlas = np.zeros((CELL * GRID, CELL * GRID, 3))
    for index, (name, (base, blotch, scratches, rust)) in enumerate(MATERIALS.items()):
        color = np.array([int(base[i:i + 2], 16) for i in (0, 2, 4)], float)
        cell = np.tile(color, (CELL, CELL, 1))
        cell += rng.normal(0, blotch * 0.45, (CELL, CELL, 1))
        coarse = rng.normal(0, blotch * 0.6, (4, 4))
        cell += np.kron(coarse, np.ones((4, 4)))[..., None]
        if name in ("wood", "walnut"):
            for row in range(CELL):
                cell[row] *= 1 + 0.13 * np.sin(row * 1.9 + rng.normal(0, 0.4))
        for _ in range(scratches):
            y, x, length = rng.integers(CELL), rng.integers(CELL - 4), rng.integers(2, 5)
            cell[y, x:x + length] += rng.uniform(10, 24)
        spots = rng.random((CELL, CELL)) < rust
        cell[spots] = np.array([0x6e, 0x4a, 0x36]) + rng.normal(0, 8, (spots.sum(), 1))
        r, c = divmod(index, GRID)
        atlas[r * CELL:(r + 1) * CELL, c * CELL:(c + 1) * CELL] = cell
    return Image.fromarray(atlas.clip(0, 255).astype("uint8"), "RGB")


class Model:
    def __init__(self, shift=0.0):
        """shift는 모든 부품을 Z축으로 옮기는 거리."""
        self.elements = []
        self.shift = shift

    def box(self, z0, z1, y0, y1, half, material, tilt=0.0, pivot=None, x=0.0):
        """tilt는 X축 회전(도). 0이 아니면 pivot=(y, z)를 중심으로 돌린다."""
        z0 += self.shift
        z1 += self.shift
        # 클라이언트는 이 범위를 벗어난 부품이 하나라도 있으면 모델 전체를 버린다.
        if min(z0, y0) < -16 or max(z1, y1) > 32:
            raise ValueError(f"부품이 -16~32를 벗어남: z {z0}~{z1}, y {y0}~{y1}")
        frm = [8 + x - half, y0, z0]
        to = [8 + x + half, y1, z1]
        index = list(MATERIALS).index(material)
        cell_v, cell_u = divmod(index, GRID)
        size = 16 / GRID
        dx, dy, dz = 2 * half, y1 - y0, z1 - z0
        faces = {}
        for face, (w, h) in {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
                             "up": (dx, dz), "down": (dx, dz)}.items():
            # 텍셀 밀도를 면 크기에 맞춘다. 칸을 넘으면 잘라 늘인다.
            u = min(w * 0.45, size)
            v = min(h * 0.45, size)
            offset = (len(self.elements) * 0.37) % 1
            u0 = cell_u * size + (size - u) * offset
            v0 = cell_v * size + (size - v) * offset
            faces[face] = {"uv": [round(t, 3) for t in (u0, v0, u0 + u, v0 + v)], "texture": "#parts"}
        element = {"from": [round(t, 3) for t in frm], "to": [round(t, 3) for t in to], "faces": faces}
        if tilt:
            y, z = pivot
            element["rotation"] = {"origin": [8, y, z + self.shift], "axis": "x", "angle": tilt}
        self.elements.append(element)
        return self


def pistol():
    m = Model()
    m.box(-3.0, 8.6, 9.4, 11.6, 1.05, "steel")            # 슬라이드
    m.box(-3.0, 1.0, 11.6, 11.8, 0.6, "steel")
    for i in range(4):                                     # 슬라이드 홈
        m.box(6.0 + i * 0.6, 6.25 + i * 0.6, 9.8, 11.3, 1.12, "dark")
    m.box(0.8, 3.6, 10.5, 11.65, 0.75, "worn", x=0.36)     # 배출구
    m.box(-3.5, -3.0, 10.1, 11.1, 0.5, "dark")             # 총구
    m.box(-2.4, 8.2, 8.1, 9.4, 0.95, "polymer")            # 프레임
    m.box(-2.2, 1.2, 7.8, 8.1, 0.7, "polymer")
    m.box(4.9, 8.2, 2.0, 8.6, 1.0, "polymer", -14, (8.4, 6.5))
    m.box(5.2, 7.9, 3.0, 7.2, 1.08, "dark", -14, (8.4, 6.5))
    m.box(4.8, 8.4, 1.4, 2.0, 1.06, "dark", -14, (8.4, 6.5))
    m.box(1.0, 1.5, 6.0, 8.1, 0.4, "polymer")              # 방아쇠울
    m.box(1.0, 5.4, 5.6, 6.1, 0.4, "polymer")
    m.box(3.3, 3.8, 6.5, 8.1, 0.25, "dark", 12, (8.1, 3.5))
    m.box(-2.5, -2.0, 11.6, 12.2, 0.2, "dark")             # 가늠쇠
    m.box(7.7, 8.3, 11.6, 12.2, 0.3, "dark", x=-0.5)
    m.box(7.7, 8.3, 11.6, 12.2, 0.3, "dark", x=0.5)
    m.box(8.5, 9.1, 10.0, 11.0, 0.3, "worn")               # 공이치기
    return m


def shotgun():
    m = Model(0.5)
    m.box(-16.0, 6.0, 10.2, 11.7, 0.75, "worn")            # 총열
    m.box(-16.2, -15.8, 10.4, 11.5, 0.55, "dark")
    m.box(-15.4, -15.0, 11.7, 12.2, 0.18, "brass")         # 구슬 가늠쇠
    m.box(-12.6, 6.0, 8.4, 9.9, 0.72, "steel")             # 탄창관
    m.box(-13.2, -12.6, 8.3, 10.0, 0.8, "dark")
    m.box(-12.4, -11.8, 8.3, 11.8, 0.85, "steel")          # 고정 고리
    m.box(-8.6, 0.6, 7.7, 10.3, 1.25, "wood")              # 펌프 손잡이
    for i in range(6):
        m.box(-7.8 + i * 1.35, -7.35 + i * 1.35, 7.6, 10.0, 1.32, "walnut")
    m.box(5.6, 14.0, 8.2, 11.9, 1.1, "steel")              # 기관부
    m.box(7.6, 11.0, 9.6, 11.2, 1.16, "dark")
    m.box(7.0, 11.4, 8.0, 8.3, 0.6, "dark")
    m.box(10.9, 11.4, 6.3, 8.2, 0.35, "steel")
    m.box(10.9, 14.6, 5.9, 6.4, 0.35, "steel")
    m.box(12.6, 13.0, 6.7, 8.2, 0.22, "worn", 12, (8.2, 12.8))
    m.box(13.6, 18.6, 7.4, 10.6, 0.95, "wood", 20, (10.0, 14.0))  # 손목
    m.box(17.4, 28.2, 5.0, 9.0, 1.05, "wood", 5, (8.4, 17.4))      # 개머리판
    m.box(19.0, 28.2, 3.8, 5.2, 1.05, "wood", 5, (8.4, 17.4))
    m.box(28.2, 28.9, 3.6, 9.0, 1.1, "dark", 5, (8.4, 17.4))
    return m


def smg():
    m = Model()
    m.box(-2.0, 12.0, 8.6, 11.8, 1.15, "steel")            # 각진 기관부
    m.box(-2.4, -2.0, 8.8, 11.6, 1.0, "dark")
    m.box(-6.2, -2.4, 9.7, 10.9, 0.55, "dark")             # 짧은 총열
    m.box(-7.0, -6.0, 9.5, 11.1, 0.7, "steel")
    m.box(-1.4, 11.2, 11.8, 12.2, 0.5, "dark")             # 상부 레일
    for i in range(7):
        m.box(-1.0 + i * 1.7, -0.3 + i * 1.7, 12.2, 12.5, 0.6, "dark")
    m.box(-0.8, 0.0, 12.4, 13.9, 0.22, "dark")
    m.box(9.8, 10.6, 12.4, 13.6, 0.6, "dark")
    m.box(3.2, 6.4, 9.6, 11.0, 1.2, "dark")                # 배출구
    m.box(-1.6, 0.8, 4.4, 8.6, 0.75, "polymer", 6, (8.6, -0.4))  # 앞 손잡이
    m.box(3.0, 5.6, 7.2, 8.8, 0.95, "steel")               # 탄창 삽입구
    m.box(3.3, 5.3, -2.6, 7.4, 0.7, "worn")                # 길고 곧은 탄창
    m.box(3.1, 5.5, -3.1, -2.5, 0.8, "dark")
    m.box(8.6, 11.4, 2.8, 8.8, 0.9, "polymer", -16, (8.6, 10.0))
    m.box(5.6, 6.0, 6.4, 8.6, 0.35, "steel")
    m.box(5.6, 9.2, 6.0, 6.4, 0.35, "steel")
    m.box(7.2, 7.6, 6.9, 8.6, 0.22, "worn", 12, (8.6, 7.4))
    m.box(12.0, 21.0, 10.6, 11.2, 0.28, "worn", x=-0.75)   # 철사 개머리판
    m.box(12.0, 21.0, 10.6, 11.2, 0.28, "worn", x=0.75)
    m.box(12.0, 21.2, 7.4, 7.9, 0.28, "worn", -9, (8.6, 12.0))
    m.box(20.6, 21.4, 5.2, 11.4, 1.0, "dark")
    return m


def rifle():
    m = Model(2.0)
    m.box(-15.0, -4.0, 10.0, 10.9, 0.45, "dark")           # 총열
    m.box(-17.4, -15.0, 9.7, 11.2, 0.72, "steel")          # 소염기
    m.box(-16.8, -16.4, 9.6, 11.3, 0.78, "dark")
    m.box(-15.9, -15.5, 9.6, 11.3, 0.78, "dark")
    m.box(-11.0, -10.0, 9.4, 14.0, 0.35, "steel")          # 삼각 가늠쇠
    m.box(-10.0, -8.6, 9.4, 12.4, 0.35, "steel")
    m.box(-9.0, 3.0, 8.7, 12.0, 1.2, "olive")              # 총열덮개
    for i in range(5):
        m.box(-7.8 + i * 2.1, -6.8 + i * 2.1, 9.4, 11.3, 1.26, "dark")
    m.box(3.0, 13.6, 8.6, 11.9, 1.05, "steel")             # 기관부
    m.box(6.8, 10.0, 9.9, 11.2, 1.12, "worn")
    m.box(3.4, 13.0, 11.9, 12.3, 0.5, "dark")
    m.box(4.6, 5.4, 12.3, 13.8, 0.4, "steel")              # 운반 손잡이
    m.box(11.2, 12.0, 12.3, 13.8, 0.4, "steel")
    m.box(4.0, 12.6, 13.6, 14.4, 0.45, "steel")
    m.box(4.8, 7.8, 7.4, 8.8, 0.9, "steel")                # 탄창 삽입구
    m.box(5.0, 7.6, 5.0, 7.6, 0.7, "worn")                 # 휜 탄창 세 토막
    m.box(4.95, 7.55, 2.2, 5.4, 0.69, "worn", 11, (5.2, 6.3))
    m.box(4.4, 7.0, -0.6, 2.7, 0.68, "worn", 22, (2.6, 5.7))
    m.box(11.0, 13.6, 2.6, 8.8, 0.85, "polymer", -20, (8.6, 12.0))
    m.box(8.4, 8.8, 6.3, 8.6, 0.32, "steel")
    m.box(8.4, 11.8, 5.9, 6.3, 0.32, "steel")
    m.box(9.8, 10.2, 6.8, 8.6, 0.22, "dark", 12, (8.6, 10.0))
    m.box(13.6, 18.0, 9.7, 11.1, 0.65, "dark")             # 완충관
    m.box(17.0, 25.4, 9.0, 11.6, 0.95, "olive")            # 개머리판
    m.box(20.4, 25.4, 5.6, 9.2, 0.85, "olive", 0)
    m.box(17.6, 21.4, 7.6, 9.2, 0.7, "olive", -18, (9.0, 21.0))
    m.box(25.4, 26.1, 5.2, 11.7, 0.95, "dark")
    return m


def marksman():
    m = Model()
    m.box(-16.0, 3.0, 9.8, 10.8, 0.5, "dark")              # 긴 총열
    m.box(-16.0, -13.2, 9.4, 11.2, 0.8, "steel")           # 제퇴기
    m.box(-15.4, -14.9, 9.9, 10.7, 0.86, "dark")
    m.box(-14.4, -13.9, 9.9, 10.7, 0.86, "dark")
    m.box(-5.4, 9.0, 8.0, 10.2, 1.05, "walnut")            # 목제 총몸
    m.box(-6.2, -5.4, 8.2, 10.0, 0.9, "dark")
    m.box(-4.6, 6.0, 6.9, 7.4, 0.28, "worn", x=-0.7)       # 접힌 양각대
    m.box(-4.6, 6.0, 6.9, 7.4, 0.28, "worn", x=0.7)
    m.box(-5.0, -4.2, 6.8, 8.2, 0.95, "dark")
    m.box(3.0, 13.4, 9.4, 11.6, 0.95, "steel")             # 기관부
    m.box(8.2, 11.6, 10.0, 11.2, 1.02, "worn")
    m.box(11.0, 11.7, 10.0, 10.6, 0.9, "worn", x=1.6)      # 노리쇠 손잡이
    m.box(10.8, 11.9, 9.7, 10.8, 0.45, "dark", x=2.6)
    m.box(4.6, 5.8, 11.6, 13.0, 0.7, "dark")               # 조준경 받침
    m.box(10.4, 11.6, 11.6, 13.0, 0.7, "dark")
    m.box(2.6, 13.4, 13.0, 14.6, 0.8, "dark")              # 조준경
    m.box(-1.6, 2.8, 12.5, 15.1, 1.3, "steel")
    m.box(-1.75, -1.6, 12.9, 14.7, 0.9, "lens")
    m.box(13.2, 16.4, 12.6, 15.0, 1.2, "steel")
    m.box(16.4, 16.55, 13.0, 14.6, 0.8, "lens")
    m.box(7.2, 8.8, 14.6, 15.6, 0.7, "worn")
    m.box(5.0, 8.6, 5.4, 8.2, 0.75, "steel")               # 짧은 상자 탄창
    m.box(9.4, 9.8, 6.2, 8.4, 0.32, "steel")
    m.box(9.4, 12.6, 5.8, 6.2, 0.32, "steel")
    m.box(9.0, 14.0, 7.8, 9.6, 1.0, "walnut")
    m.box(12.6, 15.4, 3.4, 9.0, 0.9, "walnut", -24, (8.8, 13.8))
    m.box(14.0, 27.0, 8.6, 10.4, 0.95, "walnut")           # 구멍 뚫린 개머리판
    m.box(16.4, 23.4, 10.4, 11.6, 0.8, "olive")
    m.box(23.6, 27.0, 4.4, 8.8, 0.9, "walnut")
    m.box(16.6, 24.4, 5.0, 6.4, 0.7, "walnut", -8, (5.6, 24.0))
    m.box(27.0, 27.8, 4.0, 10.8, 1.0, "dark")
    return m


def cartridges(case, tip, radius, height, tip_height, count):
    """종이 상자 위로 탄이 몇 발 드러난 모양."""
    m = Model()
    m.box(4.0, 12.0, 1.0, 6.0, 5.0, "card")
    m.box(3.9, 12.1, 2.2, 4.4, 5.05, "label" if tip != "shell" else "shell")
    step = 9.0 / count
    for row in range(2):
        for i in range(count):
            if (row, i) in ((0, count - 1), (1, 0)):
                continue                                    # 빠진 자리
            x = -4.5 + step * (i + 0.5)
            z = 5.9 + row * 3.8
            m.box(z - radius, z + radius, 6.0, 6.0 + height, radius, case, x=x)
            m.box(z - radius * 0.7, z + radius * 0.7, 6.0 + height, 6.0 + height + tip_height, radius * 0.7, tip,
                  x=x)
    return m


def canned_tuna():
    m = Model()
    m.box(3.4, 12.6, 1.0, 5.0, 3.0, "tin")
    m.box(5.0, 11.0, 1.0, 5.0, 4.6, "tin")
    m.box(3.3, 12.7, 1.8, 4.2, 3.05, "label")
    m.box(4.9, 11.1, 1.8, 4.2, 4.65, "label")
    m.box(5.0, 11.0, 5.0, 5.3, 3.0, "worn")
    m.box(8.0, 11.4, 5.3, 5.6, 0.7, "tin")
    return m


def crackers():
    m = Model()
    m.box(5.6, 10.4, 1.0, 11.0, 3.8, "olive")
    m.box(5.5, 10.5, 4.0, 7.6, 3.85, "card")
    m.box(7.2, 8.8, 11.0, 12.4, 3.6, "olive")
    m.box(7.0, 9.0, 12.2, 12.6, 3.7, "dark")
    return m


def pipe():
    m = Model()
    m.box(-9.0, 13.0, 7.3, 8.7, 0.7, "rust")
    m.box(-10.6, -8.0, 6.9, 9.1, 1.1, "worn")
    m.box(-10.6, -8.4, 4.6, 7.0, 1.0, "worn")
    m.box(7.0, 13.2, 7.1, 8.9, 0.9, "card")
    return m


def kitchen_knife():
    m = Model()
    m.box(-7.0, 5.0, 7.0, 9.6, 0.18, "blade")
    m.box(-9.0, -7.0, 8.0, 9.6, 0.18, "blade")
    m.box(-10.2, -9.0, 8.9, 9.6, 0.18, "blade")
    m.box(5.0, 5.8, 7.0, 9.6, 0.5, "steel")
    m.box(5.8, 13.0, 7.4, 9.5, 0.6, "walnut")
    for z in (7.2, 9.4, 11.6):
        m.box(z, z + 0.5, 8.2, 8.7, 0.65, "brass")
    return m


def display(first, third, gui_scale, gui_shift=(0, 0), scale_third=0.55, gui_rotation=(25, 125, 0),
            ground=0.4):
    """first·third는 (이동 x, y, z, 크기). 회전은 총구가 앞을 향하도록 고정한다."""
    fx, fy, fz, fs = first
    tx, ty, tz = third
    return {
        "firstperson_righthand": {"rotation": [0, 2, 0], "translation": [fx, fy, fz], "scale": [fs] * 3},
        "firstperson_lefthand": {"rotation": [0, 2, 0], "translation": [fx, fy, fz], "scale": [fs] * 3},
        "thirdperson_righthand": {"rotation": [75, 0, 0], "translation": [tx, ty, tz], "scale": [scale_third] * 3},
        "thirdperson_lefthand": {"rotation": [75, 0, 0], "translation": [tx, ty, tz], "scale": [scale_third] * 3},
        "gui": {"rotation": list(gui_rotation), "translation": [*gui_shift, 0], "scale": [gui_scale] * 3},
        "ground": {"rotation": [0, 0, 90], "translation": [0, 1, 0], "scale": [ground] * 3},
        "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [gui_scale] * 3},
    }


SMALL = display((0, 3, 0, 0.45), (0, 3, 1), 0.95, (0, 2), 0.35, (30, 225, 0))
ITEMS = {
    "pistol": (pistol, display((-3.4, 4.0, -1.0, 0.72), (0, 1.5, 1.0), 1.0, (2.0, 0.5), 0.5)),
    "shotgun": (shotgun, display((-3.0, 3.4, -1.0, 0.62), (0, 0.5, 1.5), 0.40, (-0.1, 0), 0.6)),
    "smg": (smg, display((-3.0, 3.6, -1.5, 0.62), (0, 1.0, 1.0), 0.56, (0.2, 1.0), 0.55)),
    "rifle": (rifle, display((-3.0, 3.2, -1.0, 0.62), (0, 0.5, 1.5), 0.42, (0.4, 0), 0.6)),
    "marksman": (marksman, display((-3.0, 3.0, -1.0, 0.62), (0, 0.5, 1.5), 0.40, (0.2, -0.5), 0.6)),
    "ammo_9mm": (lambda: cartridges("brass", "copper", 0.6, 1.6, 1.0, 5), SMALL),
    "ammo_12g": (lambda: cartridges("brass", "shell", 1.15, 1.0, 3.2, 3), SMALL),
    "ammo_556": (lambda: cartridges("brass", "copper", 0.5, 3.2, 1.6, 6), SMALL),
    "ammo_762": (lambda: cartridges("brass", "copper", 0.75, 3.8, 2.2, 4), SMALL),
    "canned_tuna": (canned_tuna, SMALL),
    "crackers": (crackers, SMALL),
    "pipe": (pipe, display((0, 3, 0, 0.7), (0, 2, 1), 0.6, (0, 0), 0.75, (25, 125, 0))),
    "kitchen_knife": (kitchen_knife, display((0, 3.5, 0, 0.55), (0, 2, 1), 0.68, (0, 0), 0.6, (25, 125, 0))),
}


# 조준선 높이. 이 높이가 화면 중앙 바로 아래에 오도록 총을 옮긴다.
SIGHTS = {"pistol": 12.3, "shotgun": 12.3, "smg": 14.0, "rifle": 14.5, "marksman": 15.7}


def aim_display(sight, scale):
    # 클라이언트의 손 위치 (0.56, -0.52, -0.72)를 상쇄한다.
    move = {"rotation": [0, 0, 0], "scale": [scale] * 3,
            "translation": [round(-0.56 * 16, 3), round(0.48 * 16 - (sight - 8) * scale, 3), -3]}
    left = {**move, "translation": [-move["translation"][0], *move["translation"][1:]]}
    return {"firstperson_righthand": move, "firstperson_lefthand": left}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n")


def main():
    path = ASSETS / "textures" / "item" / "parts.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    texture().save(path)
    for name, (build, transforms) in ITEMS.items():
        write(ASSETS / "models" / "item" / f"{name}.json",
              {"textures": {"parts": "zbs:item/parts", "particle": "zbs:item/parts"},
               "elements": build().elements, "display": transforms})
        # 장전 수가 바뀔 때마다 총을 다시 꺼내는 동작이 나오지 않게 한다.
        write(ASSETS / "items" / f"{name}.json",
              {"model": {"type": "minecraft:model", "model": f"zbs:item/{name}"},
               "hand_animation_on_swap": False})
    for name, sight in SIGHTS.items():
        scale = ITEMS[name][1]["firstperson_righthand"]["scale"][0]
        write(ASSETS / "models" / "item" / f"{name}_aim.json",
              {"parent": f"zbs:item/{name}", "display": aim_display(sight, scale)})
        write(ASSETS / "items" / f"{name}_aim.json",
              {"model": {"type": "minecraft:model", "model": f"zbs:item/{name}_aim"},
               "hand_animation_on_swap": False})
    write(ROOT / "pack.mcmeta",
          {"pack": {"description": "ZBS", "min_format": 104, "max_format": 104}})


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""총 35정의 모델과 텍스처를 resourcepack/ 아래에 생성한다.

모델 좌표: 총구는 -Z, 위는 +Y, 1단위는 1/16블록. 부품은 좌우 대칭이라 두께만 적는다.
실행: python3 tools/build_models.py  (numpy, pillow 필요)
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

from gun_parts import corners, furnish, mount, refine
from pixel_skin import skin

ROOT = Path(__file__).resolve().parent.parent / "resourcepack"
ASSETS = ROOT / "assets" / "zbs"


class Model:
    def __init__(self, shift=0.0):
        """shift는 모든 부품을 Z축으로 옮기는 거리."""
        self.elements = []
        self.parts = []
        self.materials = []
        self.trigger = (0.0, 8.0)
        self.shift = shift
        self.muzzle = (0.0, 10.0)
        self.sight = 12.0
        self.lens = 8.0
        self.rail = 12.0

    def aim(self, muzzle_z, muzzle_y, sight):
        """총구 자리와 조준선 높이."""
        self.muzzle = (muzzle_z + self.shift, muzzle_y)
        self.sight = sight
        return self

    def box(self, z0, z1, y0, y1, half, material, tilt=0.0, pivot=None, x=0.0, part="body"):
        """tilt는 X축 회전(도). 0이 아니면 pivot=(y, z)를 중심으로 돌린다.

        part는 1인칭에서 따로 움직이는 부품. bolt는 노리쇠·펌프, mag는 탄창이나 회전 탄창.
        """
        z0 += self.shift
        z1 += self.shift
        # 클라이언트는 이 범위를 벗어난 부품이 하나라도 있으면 모델 전체를 버린다.
        if min(z0, y0) < -16 or max(z1, y1) > 32:
            raise ValueError(f"부품이 -16~32를 벗어남: z {z0}~{z1}, y {y0}~{y1}")
        frm = [8 + x - half, y0, z0]
        to = [8 + x + half, y1, z1]
        element = {"from": [round(t, 3) for t in frm], "to": [round(t, 3) for t in to], "faces": {}}
        if tilt:
            y, z = pivot
            element["rotation"] = {"origin": [8, y, z + self.shift], "axis": "x", "angle": tilt}
        self.elements.append(element)
        self.parts.append(part)
        self.materials.append(material)
        return self


def grip(m, z, top, material, length=6.6, tilt=-16, half=0.9):
    """권총 손잡이."""
    m.box(z, z + 3.0, top - length, top, half, material, tilt, (top - 0.4, z + 1.6))
    m.box(z + 0.4, z + 2.6, top - length + 1.0, top - 1.4, half + 0.08, "dark", tilt, (top - 0.4, z + 1.6))


def trigger(m, z, top, metal="steel"):
    m.trigger = (z, top)
    m.box(z, z + 0.4, top - 2.5, top, 0.32, metal)
    m.box(z, z + 3.6, top - 2.9, top - 2.5, 0.32, metal)
    m.box(z + 1.7, z + 2.1, top - 2.0, top, 0.2, "worn", 12, (top, z + 1.9))


def pistol(slide="steel", frame="polymer", nose=0.0, magazine=0.0):
    """nose는 총구를 앞으로, magazine은 탄창을 아래로 늘이는 길이."""
    m = Model()
    m.box(-3.0 - nose, 8.6, 9.4, 11.6, 1.05, slide, part="bolt")
    m.box(-3.0 - nose, 1.0, 11.6, 11.8, 0.6, slide, part="bolt")
    for i in range(4):
        m.box(6.0 + i * 0.6, 6.25 + i * 0.6, 9.8, 11.3, 1.12, "dark", part="bolt")
    m.box(0.8, 3.6, 10.5, 11.65, 0.75, "worn", x=0.36, part="bolt")
    m.box(-3.5 - nose, -3.0 - nose, 10.1, 11.1, 0.5, "dark")
    m.box(-2.4, 8.2, 8.1, 9.4, 0.95, frame)
    m.box(-2.2, 1.2, 7.8, 8.1, 0.7, frame)
    m.box(4.9, 8.2, 2.0, 8.6, 1.0, frame, -14, (8.4, 6.5))
    m.box(5.2, 7.9, 3.0, 7.2, 1.08, "dark", -14, (8.4, 6.5))
    m.box(4.8, 8.4, 1.4, 2.0, 1.06, "dark", -14, (8.4, 6.5), part="mag")
    if magazine:
        m.box(5.3, 7.8, 1.4 - magazine, 1.4, 0.7, "worn", -14, (8.4, 6.5), part="mag")
        m.box(5.0, 8.1, 0.9 - magazine, 1.4 - magazine, 0.85, "dark", -14, (8.4, 6.5), part="mag")
    trigger(m, 1.0, 8.3, frame)
    m.box(-2.5 - nose, -2.0 - nose, 11.6, 12.2, 0.2, "dark", part="bolt")
    m.box(7.7, 8.3, 11.6, 12.2, 0.3, "dark", x=-0.5, part="bolt")
    m.box(7.7, 8.3, 11.6, 12.2, 0.3, "dark", x=0.5, part="bolt")
    m.box(8.5, 9.1, 10.0, 11.0, 0.3, "worn")
    return m.aim(-3.5 - nose, 10.6, 12.3)


def pistol_silent():
    m = pistol("dark", "olive")
    m.box(-12.4, -3.4, 9.5, 11.7, 1.15, "dark")
    m.box(-11.8, -11.2, 9.4, 11.8, 1.25, "steel")
    m.box(-4.6, -4.0, 9.4, 11.8, 1.25, "steel")
    return m.aim(-12.4, 10.6, 12.6)


def pistol_revolver():
    m = Model()
    m.box(-7.0, 2.0, 10.1, 11.7, 0.8, "worn")
    m.box(-6.4, 2.0, 8.9, 10.1, 0.55, "worn")
    m.box(-7.0, 6.6, 11.7, 12.2, 0.4, "steel")
    m.box(2.0, 6.0, 8.5, 11.5, 1.75, "steel", part="mag")              # 회전 탄창
    m.box(2.0, 6.0, 7.9, 12.1, 1.15, "steel", part="mag")
    for y in (8.9, 10.5):
        m.box(1.95, 3.6, y, y + 0.7, 1.82, "dark", part="mag")
    m.box(6.0, 6.3, 8.6, 11.4, 1.6, "brass", part="mag")
    m.box(1.4, 8.4, 7.4, 8.2, 0.8, "worn")
    m.box(6.3, 8.6, 8.0, 12.0, 0.85, "worn")
    m.box(7.0, 9.8, 2.2, 8.6, 0.95, "walnut", -22, (8.4, 7.6))
    m.box(7.3, 9.5, 4.6, 5.3, 1.02, "brass", -22, (8.4, 7.6))
    trigger(m, 2.8, 7.9, "brass")
    m.box(8.4, 9.0, 11.0, 12.9, 0.3, "worn", -20, (11.2, 8.6), part="bolt")
    m.box(-6.8, -5.8, 12.2, 12.9, 0.18, "brass")
    return m.aim(-7.0, 10.9, 12.9)


def pistol_burst():
    m = pistol("platinum", "dark", 1.4, 2.2)
    m.box(-7.4, -4.4, 9.4, 11.7, 1.15, "steel")             # 보정기
    for z in (-6.8, -5.6):
        m.box(z, z + 0.6, 10.4, 11.8, 1.2, "dark")
    m.box(-2.0, 1.4, 6.9, 7.8, 0.6, "brass")
    return m.aim(-7.4, 10.6, 12.3)


def pistol_rapid():
    m = pistol("worn", "tan", -1.2, 4.6)
    m.box(-1.6, 0.4, 3.8, 7.8, 0.6, "tan", 8, (7.8, -0.6))   # 앞 손잡이
    m.box(9.0, 15.0, 9.8, 10.4, 0.25, "worn", x=-0.6)         # 접이식 개머리판
    m.box(9.0, 15.0, 9.8, 10.4, 0.25, "worn", x=0.6)
    m.box(14.6, 15.3, 6.6, 10.8, 0.9, "dark")
    return m


def stock(m, z, top, material, pad="dark", length=14.0):
    """나무 개머리판."""
    m.box(z, z + 5.0, top - 3.4, top - 0.2, 0.95, material, 20, (top - 0.8, z + 0.4))
    m.box(z + 3.8, z + length, top - 5.8, top - 1.8, 1.05, material, 5, (top - 2.4, z + 3.8))
    m.box(z + 5.4, z + length, top - 7.0, top - 5.6, 1.05, material, 5, (top - 2.4, z + 3.8))
    m.box(z + length, z + length + 0.7, top - 7.2, top - 1.8, 1.1, pad, 5, (top - 2.4, z + 3.8))


def shotgun():
    m = Model(0.5)
    m.box(-16.0, 6.0, 10.2, 11.7, 0.75, "worn")
    m.box(-16.2, -15.8, 10.4, 11.5, 0.55, "dark")
    m.box(-15.4, -15.0, 11.7, 12.2, 0.18, "brass")
    m.box(-12.6, 6.0, 8.4, 9.9, 0.72, "steel")
    m.box(-13.2, -12.6, 8.3, 10.0, 0.8, "dark")
    m.box(-12.4, -11.8, 8.3, 11.8, 0.85, "steel")
    m.box(-8.6, 0.6, 7.7, 10.3, 1.25, "wood", part="bolt")
    for i in range(6):
        m.box(-7.8 + i * 1.35, -7.35 + i * 1.35, 7.6, 10.0, 1.32, "walnut", part="bolt")
    m.box(5.6, 14.0, 8.2, 11.9, 1.1, "steel")
    m.box(7.6, 11.0, 9.6, 11.2, 1.16, "dark")
    trigger(m, 10.9, 8.3)
    stock(m, 13.6, 10.8, "wood")
    return m.aim(-16.2, 10.9, 12.3)


def shotgun_double():
    m = Model(3.0)
    for x in (-0.85, 0.85):
        m.box(-16.0, 5.0, 9.6, 11.2, 0.8, "iron", x=x, part="bolt")
        m.box(-16.2, -16.0, 9.9, 10.9, 0.5, "dark", x=x, part="bolt")
    m.box(-16.0, 5.0, 11.1, 11.5, 0.3, "steel", part="bolt")
    m.box(-15.6, -15.2, 11.5, 12.0, 0.18, "brass", part="bolt")
    m.box(-7.6, 4.0, 8.2, 9.7, 1.35, "walnut", part="bolt")
    m.box(5.0, 10.2, 8.0, 11.4, 1.7, "worn")                 # 꺾이는 기관부
    m.box(5.6, 9.4, 8.8, 10.6, 1.76, "brass")
    m.box(8.8, 10.8, 11.4, 11.9, 0.35, "worn")
    trigger(m, 7.0, 8.1, "brass")
    stock(m, 10.0, 10.8, "walnut", "brass", 13.0)
    return m.aim(-16.2, 10.4, 12.0)


def shotgun_slug():
    m = Model(0.5)
    m.box(-15.0, 6.0, 9.8, 11.6, 0.95, "steel")
    m.box(-16.4, -14.0, 9.5, 11.9, 1.2, "worn")              # 강선 초크
    m.box(-15.9, -15.4, 9.4, 12.0, 1.25, "dark")
    m.box(-11.0, 5.0, 8.0, 9.6, 0.8, "dark")
    m.box(-7.6, 2.6, 7.5, 10.2, 1.3, "olive", part="bolt")
    for i in range(4):
        m.box(-6.4 + i * 2.2, -5.4 + i * 2.2, 8.0, 9.6, 1.36, "dark", part="bolt")
    m.box(5.6, 14.6, 8.0, 12.0, 1.15, "steel")
    m.box(8.0, 11.4, 9.4, 11.0, 1.2, "worn")
    m.box(5.0, 14.0, 12.0, 12.4, 0.55, "dark")
    m.box(12.6, 13.2, 12.4, 14.2, 0.2, "dark", x=-0.8)       # 고리 가늠자
    m.box(12.6, 13.2, 12.4, 14.2, 0.2, "dark", x=0.8)
    m.box(12.6, 13.2, 14.0, 14.4, 1.0, "dark")
    m.box(-13.4, -12.8, 11.6, 13.4, 0.2, "brass")
    trigger(m, 10.9, 8.1)
    m.box(14.0, 17.0, 3.0, 8.4, 0.95, "olive", -18, (8.0, 15.2))
    m.box(14.4, 27.6, 7.4, 11.0, 1.05, "olive")
    m.box(20.0, 27.6, 4.6, 7.6, 0.95, "olive")
    m.box(27.6, 28.4, 4.4, 11.2, 1.1, "dark")
    return m.aim(-16.4, 10.7, 13.5)


def shotgun_auto():
    m = Model(1.0)
    m.box(-15.0, 2.0, 10.0, 11.3, 0.65, "dark")
    m.box(-16.6, -14.6, 9.6, 11.7, 0.95, "steel")
    m.box(-15.9, -15.4, 9.5, 11.8, 1.0, "dark")
    m.box(-12.0, 2.0, 11.4, 12.3, 0.5, "steel")              # 가스관
    m.box(-8.4, 2.4, 8.6, 11.0, 1.2, "polymer")
    for i in range(3):
        m.box(-7.0 + i * 3.0, -5.2 + i * 3.0, 9.4, 10.4, 1.26, "dark")
    m.box(2.0, 14.0, 8.4, 12.2, 1.2, "dark")
    m.box(6.0, 10.4, 10.0, 11.4, 1.26, "worn", part="bolt")
    m.box(9.2, 9.9, 10.4, 11.0, 0.8, "worn", x=1.5, part="bolt")
    m.box(4.0, 8.4, 1.2, 8.6, 1.15, "polymer", 8, (8.4, 6.0), part="mag")  # 큰 상자 탄창
    m.box(3.8, 8.6, 0.6, 1.4, 1.22, "steel", 8, (8.4, 6.0), part="mag")
    trigger(m, 9.4, 8.5)
    grip(m, 11.4, 8.8, "polymer")
    m.box(14.0, 24.6, 9.6, 11.4, 0.7, "steel")
    m.box(18.0, 24.6, 5.4, 9.8, 0.75, "polymer", -8, (9.6, 24.0))
    m.box(24.6, 25.4, 5.0, 11.8, 1.0, "dark")
    m.box(-13.6, -13.0, 11.3, 13.6, 0.2, "dark")
    m.box(11.6, 12.4, 12.2, 13.6, 0.5, "dark")
    return m.aim(-16.6, 10.7, 13.7)


def shotgun_wide():
    m = Model(4.0)
    m.box(-8.0, 4.0, 9.8, 11.8, 0.95, "iron")
    m.box(-10.0, -7.4, 9.3, 12.2, 1.7, "worn")               # 납작하게 벌어진 총구
    m.box(-11.6, -9.6, 9.0, 12.4, 2.4, "worn")
    m.box(-11.75, -11.6, 9.7, 11.7, 1.9, "dark")
    m.box(-6.8, 3.0, 11.8, 12.3, 1.1, "brass")               # 방열판
    for i in range(4):
        m.box(-6.0 + i * 2.4, -4.8 + i * 2.4, 12.25, 12.4, 0.8, "dark")
    m.box(-7.0, 4.0, 8.0, 9.6, 0.75, "steel")
    m.box(-5.0, 1.6, 7.3, 9.8, 1.35, "rust", part="bolt")
    m.box(4.0, 12.4, 8.0, 12.0, 1.15, "steel")
    m.box(6.0, 9.4, 9.6, 11.2, 1.2, "dark")
    trigger(m, 9.0, 8.1)
    grip(m, 11.0, 9.2, "walnut", 7.4, -26, 1.0)
    m.box(-10.6, -10.2, 12.4, 12.9, 0.2, "brass")
    return m.aim(-11.7, 10.7, 13.0)


def smg_grips(m, frame):
    grip(m, 8.6, 8.8, frame, 6.0)
    trigger(m, 5.6, 8.8)


def wire_stock(m, metal="worn"):
    m.box(12.0, 21.0, 10.6, 11.2, 0.28, metal, x=-0.75)
    m.box(12.0, 21.0, 10.6, 11.2, 0.28, metal, x=0.75)
    m.box(12.0, 21.2, 7.4, 7.9, 0.28, metal, -9, (8.6, 12.0))
    m.box(20.6, 21.4, 5.2, 11.4, 1.0, "dark")


def smg():
    m = Model()
    m.box(-2.0, 12.0, 8.6, 11.8, 1.15, "steel")
    m.box(-6.2, -2.0, 9.7, 10.9, 0.55, "dark")
    m.box(-7.0, -6.0, 9.5, 11.1, 0.7, "steel")
    m.box(-1.4, 11.2, 11.8, 12.2, 0.5, "dark")
    for i in range(7):
        m.box(-1.0 + i * 1.7, -0.3 + i * 1.7, 12.2, 12.5, 0.6, "dark")
    m.box(-0.8, 0.0, 12.4, 13.9, 0.22, "dark")
    m.box(9.8, 10.6, 12.4, 13.6, 0.6, "dark")
    m.box(3.2, 6.4, 9.6, 11.0, 1.2, "dark", part="bolt")
    m.box(-1.6, 0.8, 4.4, 8.6, 0.75, "polymer", 6, (8.6, -0.4))
    m.box(3.0, 5.6, 7.2, 8.8, 0.95, "steel")
    m.box(3.3, 5.3, -2.6, 7.4, 0.7, "worn", part="mag")
    m.box(3.1, 5.5, -3.1, -2.5, 0.8, "dark", part="mag")
    smg_grips(m, "polymer")
    wire_stock(m)
    return m.aim(-7.0, 10.3, 14.0)


def smg_rapid():
    m = Model()
    m.box(-1.0, 10.6, 9.0, 12.4, 1.3, "worn")                # 짧고 높은 몸통
    m.box(-4.6, -1.0, 9.8, 11.6, 0.95, "dark")
    for z in (-4.0, -2.8):
        m.box(z, z + 0.6, 10.6, 11.8, 1.0, "worn")
    m.box(0.4, 9.4, 12.4, 12.8, 0.6, "steel")
    m.box(1.0, 4.0, 10.0, 11.6, 1.36, "dark", part="bolt")
    m.box(7.4, 10.6, -4.6, 9.0, 0.95, "dark", part="mag")                # 손잡이 속 긴 탄창
    m.box(7.2, 10.8, 3.4, 9.0, 1.1, "tan")
    m.box(7.2, 10.8, -5.2, -4.4, 1.05, "steel", part="mag")
    trigger(m, 4.0, 9.1)
    m.box(-0.8, 1.4, 5.2, 9.0, 0.7, "tan", 10, (9.0, 0.2))
    m.box(10.6, 11.4, 9.4, 12.0, 1.0, "dark")
    m.box(0.8, 1.4, 12.8, 13.9, 0.2, "dark")
    m.box(8.4, 9.0, 12.8, 13.8, 0.55, "dark")
    return m.aim(-4.6, 10.7, 14.0)


def smg_silent():
    m = Model()
    m.box(-13.0, -1.6, 8.9, 11.7, 1.35, "dark")              # 몸통까지 이어진 소음기
    for z in (-12.4, -8.4, -2.6):
        m.box(z, z + 0.7, 8.8, 11.8, 1.42, "steel")
    m.box(-1.6, 11.6, 8.7, 11.8, 1.1, "olive")
    m.box(3.0, 6.2, 9.6, 10.9, 1.16, "dark", part="bolt")
    m.box(-7.4, -3.6, 7.6, 9.2, 1.2, "olive")
    m.box(2.6, 5.4, 6.8, 8.8, 0.9, "olive")
    m.box(2.9, 5.1, 2.6, 7.2, 0.68, "worn", 6, (7.0, 4.0), part="mag")
    m.box(2.6, 4.8, -1.2, 2.9, 0.66, "worn", 13, (2.8, 3.8), part="mag")
    smg_grips(m, "polymer")
    m.box(11.6, 20.4, 9.2, 10.6, 0.6, "dark")
    m.box(20.0, 21.0, 6.0, 11.4, 0.95, "dark")
    m.box(-1.0, -0.4, 11.8, 13.4, 0.2, "dark")
    m.box(9.8, 10.6, 11.8, 13.3, 0.55, "dark")
    return m.aim(-13.0, 10.3, 13.5)


def smg_drum():
    m = Model()
    m.box(-9.6, -2.0, 9.6, 11.0, 0.65, "iron")
    for i in range(6):                                        # 방열 고리
        m.box(-8.6 + i * 1.1, -8.2 + i * 1.1, 9.2, 11.4, 0.95, "iron")
    m.box(-11.0, -9.4, 9.4, 11.4, 0.85, "steel")
    m.box(-2.0, 13.0, 9.0, 11.8, 1.05, "iron")
    m.box(3.0, 6.6, 9.8, 11.0, 1.1, "dark", part="bolt")
    m.box(4.4, 5.4, 11.8, 12.6, 0.3, "worn", part="bolt")
    m.box(-1.6, 1.4, 4.4, 9.0, 0.8, "wood", 10, (9.0, 0.0))
    m.box(2.0, 7.0, 0.6, 7.6, 1.5, "steel", part="mag")                  # 원통 탄창
    m.box(1.0, 8.0, 1.8, 6.4, 1.5, "steel", part="mag")
    m.box(2.6, 6.4, 2.0, 6.2, 1.62, "worn", part="mag")
    m.box(3.4, 5.6, 7.4, 9.0, 0.9, "dark")
    grip(m, 10.0, 9.2, "wood", 6.0)
    trigger(m, 7.4, 9.1)
    stock(m, 13.0, 10.8, "wood", length=12.0)
    m.box(-10.6, -10.1, 11.4, 12.9, 0.18, "dark")
    m.box(9.6, 10.4, 11.8, 12.9, 0.5, "dark")
    return m.aim(-11.0, 10.4, 13.0)


def smg_assault():
    m = Model()
    m.box(-3.0, 12.6, 8.4, 12.2, 1.2, "dark")
    m.box(-8.6, -3.0, 8.8, 12.0, 1.35, "tan")                # 두툼한 총열덮개
    for z in (-7.8, -5.6):
        m.box(z, z + 1.4, 9.6, 11.0, 1.4, "dark")
    m.box(-11.6, -8.6, 9.5, 11.3, 0.8, "steel")
    m.box(-11.0, -10.4, 9.4, 11.4, 0.86, "dark")
    m.box(-8.0, 11.6, 12.2, 12.6, 0.5, "steel")
    m.box(3.0, 6.6, 9.6, 11.2, 1.26, "worn", part="bolt")
    m.box(-7.2, -4.8, 4.8, 8.8, 0.8, "tan")
    m.box(2.6, 5.8, 1.0, 8.6, 0.85, "polymer", 5, (8.4, 4.2), part="mag")
    m.box(2.4, 6.0, 0.4, 1.2, 0.92, "steel", 5, (8.4, 4.2), part="mag")
    smg_grips(m, "tan")
    m.box(12.6, 21.4, 8.6, 11.6, 0.9, "tan")
    m.box(16.4, 21.4, 5.6, 8.8, 0.85, "tan", -10, (8.6, 21.0))
    m.box(21.4, 22.2, 5.0, 11.8, 1.0, "dark")
    m.box(4.0, 8.0, 12.6, 13.0, 0.8, "dark")                 # 네모난 도트 조준기
    m.box(4.0, 8.0, 13.0, 15.2, 0.15, "dark", x=-0.85)
    m.box(4.0, 8.0, 13.0, 15.2, 0.15, "dark", x=0.85)
    m.box(4.0, 8.0, 15.1, 15.5, 1.0, "dark")
    m.box(4.6, 4.7, 14.0, 14.16, 0.08, "ember")
    return m.aim(-11.6, 10.4, 14.1)


def rifle_lower(m, frame="polymer"):
    m.box(3.0, 13.6, 8.6, 11.9, 1.05, "steel")
    m.box(6.8, 10.0, 9.9, 11.2, 1.12, "worn", part="bolt")
    m.box(7.2, 7.9, 10.4, 11.0, 0.5, "worn", x=1.5, part="bolt")   # 장전 손잡이
    m.box(3.4, 13.0, 11.9, 12.3, 0.5, "dark")
    grip(m, 11.0, 8.8, frame, 6.2, -20, 0.85)
    trigger(m, 8.2, 8.6)


def curved_magazine(m):
    m.box(4.8, 7.8, 7.4, 8.8, 0.9, "steel")
    m.box(5.0, 7.6, 5.0, 7.6, 0.7, "worn", part="mag")
    m.box(4.95, 7.55, 2.2, 5.4, 0.69, "worn", 11, (5.2, 6.3), part="mag")
    m.box(4.4, 7.0, -0.6, 2.7, 0.68, "worn", 22, (2.6, 5.7), part="mag")


def rifle():
    m = Model(2.0)
    m.box(-15.0, -4.0, 10.0, 10.9, 0.45, "dark")
    m.box(-17.4, -15.0, 9.7, 11.2, 0.72, "steel")
    m.box(-16.8, -16.4, 9.6, 11.3, 0.78, "dark")
    m.box(-15.9, -15.5, 9.6, 11.3, 0.78, "dark")
    m.box(-11.0, -10.0, 9.4, 14.0, 0.35, "steel")
    m.box(-10.0, -8.6, 9.4, 12.4, 0.35, "steel")
    m.box(-9.0, 3.0, 8.7, 12.0, 1.2, "olive")
    for i in range(5):
        m.box(-7.8 + i * 2.1, -6.8 + i * 2.1, 9.4, 11.3, 1.26, "dark")
    rifle_lower(m)
    curved_magazine(m)
    m.box(4.6, 5.4, 12.3, 13.8, 0.4, "steel")
    m.box(11.2, 12.0, 12.3, 13.8, 0.4, "steel")
    m.box(4.0, 12.6, 13.6, 14.4, 0.45, "steel")
    m.box(13.6, 18.0, 9.7, 11.1, 0.65, "dark")
    m.box(17.0, 25.4, 9.0, 11.6, 0.95, "olive")
    m.box(20.4, 25.4, 5.6, 9.2, 0.85, "olive")
    m.box(17.6, 21.4, 7.6, 9.2, 0.7, "olive", -18, (9.0, 21.0))
    m.box(25.4, 26.1, 5.2, 11.7, 0.95, "dark")
    return m.aim(-17.4, 10.45, 14.5)


def rifle_precise():
    m = Model(2.5)
    m.box(-18.0, -3.0, 9.9, 11.0, 0.55, "platinum")          # 굵고 긴 은빛 총열
    m.box(-18.5, -16.8, 9.6, 11.3, 0.8, "dark")
    m.box(-11.6, 3.0, 9.0, 11.9, 1.05, "dark")
    for i in range(5):
        m.box(-10.6 + i * 2.7, -9.0 + i * 2.7, 9.8, 11.0, 1.1, "platinum")
    m.box(-11.0, -10.0, 4.4, 9.2, 0.25, "worn", -14, (9.0, -10.4), x=-0.9)  # 양각대
    m.box(-11.0, -10.0, 4.4, 9.2, 0.25, "worn", -14, (9.0, -10.4), x=0.9)
    rifle_lower(m, "dark")
    m.box(4.9, 7.7, 4.4, 8.8, 0.75, "worn", part="mag")
    m.box(-11.0, 12.6, 12.3, 12.6, 0.5, "dark")
    m.box(4.4, 11.0, 13.2, 15.0, 0.12, "dark", x=-0.95)       # 속이 빈 조준경 통
    m.box(4.4, 11.0, 13.2, 15.0, 0.12, "dark", x=0.95)
    m.box(4.4, 11.0, 14.9, 15.3, 1.05, "dark")
    m.box(4.4, 11.0, 12.6, 13.2, 1.05, "dark")
    m.box(4.5, 4.6, 14.02, 14.18, 0.08, "ember")
    m.box(13.6, 25.0, 9.2, 11.2, 0.7, "platinum")
    m.box(17.6, 25.0, 11.2, 12.0, 0.75, "dark")
    m.box(20.4, 25.0, 5.2, 9.4, 0.8, "dark")
    m.box(25.0, 25.9, 4.8, 12.0, 1.0, "dark")
    return m.aim(-18.5, 10.45, 14.1)


def rifle_short():
    m = Model(0.0)
    m.box(-6.0, -3.0, 10.0, 11.0, 0.5, "dark")
    m.box(-8.0, -5.6, 9.5, 11.5, 0.95, "worn")               # 짧은 총열과 큰 소염기
    m.box(-7.4, -6.8, 9.4, 11.6, 1.0, "dark")
    m.box(-4.0, 3.0, 8.7, 12.0, 1.2, "polymer")
    m.box(-3.2, 2.2, 9.6, 11.0, 1.26, "steel")
    m.box(-3.0, -0.8, 4.2, 8.8, 0.8, "polymer", 8, (8.8, -1.8))
    rifle_lower(m, "polymer")
    curved_magazine(m)
    m.box(-3.4, -2.8, 12.0, 14.2, 0.2, "dark")
    m.box(11.6, 12.4, 12.3, 14.1, 0.55, "dark")
    m.box(13.6, 21.6, 10.2, 11.0, 0.4, "worn")               # 뼈대 개머리판
    m.box(13.6, 21.6, 7.4, 8.1, 0.4, "worn", -7, (8.8, 13.6))
    m.box(21.2, 22.0, 5.6, 11.4, 0.85, "dark")
    return m.aim(-8.0, 10.5, 14.3)


def rifle_burst():
    m = Model(0.0)
    m.box(-9.0, 0.0, 10.0, 11.0, 0.5, "dark")                # 탄창이 뒤에 있는 불펍
    m.box(-11.0, -8.8, 9.6, 11.4, 0.75, "steel")
    m.box(-4.0, 22.0, 9.0, 12.2, 1.2, "olive")
    m.box(-4.4, 5.0, 8.2, 11.6, 1.28, "dark")
    m.box(6.0, 21.0, 7.6, 9.4, 1.05, "olive")
    m.box(12.6, 16.2, 10.2, 11.4, 1.26, "worn", part="bolt")
    grip(m, 4.4, 8.8, "dark", 6.4, -14)
    m.box(1.0, 1.5, 5.6, 8.4, 0.35, "dark")
    m.box(1.0, 4.8, 5.2, 5.7, 0.35, "dark")
    m.box(2.8, 3.2, 6.6, 8.4, 0.2, "brass", 12, (8.4, 3.0))
    m.box(12.6, 15.6, 1.2, 8.0, 0.8, "worn", 10, (7.8, 14.0), part="mag")
    m.box(12.3, 15.8, 0.6, 1.4, 0.88, "brass", 10, (7.8, 14.0), part="mag")
    m.box(22.0, 22.9, 6.6, 12.4, 1.1, "dark")
    m.box(-2.4, -1.4, 12.2, 14.2, 0.35, "dark")
    m.box(11.0, 12.0, 12.2, 14.2, 0.35, "dark")
    m.box(-3.0, 12.6, 14.0, 14.7, 0.5, "dark")
    return m.aim(-11.0, 10.5, 14.8)


def rifle_heavy():
    m = Model(2.5)
    m.box(-14.6, -4.0, 9.8, 11.2, 0.7, "iron")
    m.box(-18.2, -14.6, 9.2, 11.8, 1.15, "worn")             # 큰 제퇴기
    for z in (-17.4, -16.0):
        m.box(z, z + 0.7, 9.6, 11.4, 1.2, "dark")
    m.box(-9.0, 3.0, 8.4, 10.6, 1.3, "walnut")
    m.box(-9.0, 3.0, 11.0, 12.4, 0.85, "walnut")
    m.box(-9.6, -9.0, 8.2, 12.6, 1.1, "brass")
    m.box(3.0, 14.4, 8.4, 12.2, 1.2, "iron")
    m.box(6.8, 10.8, 9.8, 11.4, 1.26, "dark", part="bolt")
    m.box(9.4, 10.2, 10.4, 11.0, 0.9, "worn", x=1.6, part="bolt")
    m.box(4.0, 8.0, 1.8, 8.6, 1.05, "worn", 8, (8.4, 6.0), part="mag")
    m.box(3.8, 8.2, 1.2, 2.0, 1.12, "dark", 8, (8.4, 6.0), part="mag")
    grip(m, 12.0, 8.8, "walnut", 6.2, -20)
    trigger(m, 9.2, 8.5)
    stock(m, 14.2, 11.4, "walnut", "brass", 13.0)
    m.box(-13.0, -12.4, 11.2, 13.8, 0.2, "dark")
    m.box(4.0, 5.0, 12.2, 13.7, 0.55, "dark")
    return m.aim(-18.2, 10.5, 13.9)


def scope(m, z, length, body="dark", bell="steel", base=11.6, size=1.0):
    y = base + 1.4
    m.box(z + 1.6, z + 2.8, base, y, 0.7, "dark", part="sight")
    m.box(z + length - 3.4, z + length - 2.2, base, y, 0.7, "dark", part="sight")
    m.box(z, z + length, y, y + 1.6 * size, 0.8 * size, body, part="sight")
    m.box(z - 4.0, z, y - 0.5, y + 1.6 * size + 0.5, 1.3 * size, bell, part="sight")
    m.box(z - 4.15, z - 4.0, y, y + 1.6 * size, 0.9 * size, "lens", part="sight")
    m.box(z + length, z + length + 3.0, y - 0.4, y + 1.6 * size + 0.4, 1.2 * size, bell, part="sight")
    m.box(z + length + 3.0, z + length + 3.15, y, y + 1.6 * size, 0.8 * size, "lens", part="sight")
    m.box(z + 4.4, z + 6.0, y + 1.6 * size, y + 1.6 * size + 0.9, 0.7, "worn", part="sight")
    m.lens = z + length + 3.0 + m.shift
    m.rail = base


def dmr():
    m = Model()
    m.box(-16.0, 3.0, 9.8, 10.8, 0.5, "dark")
    m.box(-16.0, -13.2, 9.4, 11.2, 0.8, "steel")
    m.box(-15.4, -14.9, 9.9, 10.7, 0.86, "dark")
    m.box(-14.4, -13.9, 9.9, 10.7, 0.86, "dark")
    m.box(-5.4, 9.0, 8.0, 10.2, 1.05, "olive")
    m.box(-4.6, 6.0, 6.9, 7.4, 0.28, "worn", x=-0.7)
    m.box(-4.6, 6.0, 6.9, 7.4, 0.28, "worn", x=0.7)
    m.box(3.0, 13.4, 9.4, 11.6, 0.95, "steel")
    m.box(8.2, 11.6, 10.0, 11.2, 1.02, "worn", part="bolt")
    m.box(5.0, 8.6, 4.4, 8.2, 0.75, "steel", part="mag")
    trigger(m, 9.2, 8.6)
    m.box(9.0, 14.0, 7.8, 9.6, 1.0, "olive")
    m.box(12.6, 15.4, 3.4, 9.0, 0.9, "olive", -24, (8.8, 13.8))
    m.box(14.0, 27.0, 8.6, 10.4, 0.95, "olive")
    m.box(16.4, 23.4, 10.4, 11.6, 0.8, "dark")
    m.box(23.6, 27.0, 4.4, 8.8, 0.9, "olive")
    m.box(27.0, 27.8, 4.0, 10.8, 1.0, "dark")
    m.aim(-16.0, 10.3, 0)
    scope(m, 2.6, 10.8)
    return m


def dmr_bolt():
    m = Model()
    m.box(-16.0, 4.0, 10.0, 11.0, 0.5, "iron")
    m.box(-11.0, 12.0, 8.2, 10.2, 1.05, "walnut")            # 총열 밑을 길게 받친 나무
    m.box(-11.6, -11.0, 8.4, 11.2, 0.95, "brass")
    m.box(-3.6, -3.0, 8.1, 11.2, 1.1, "brass")
    m.box(4.0, 13.6, 9.8, 11.6, 0.9, "iron")
    m.box(12.0, 15.4, 10.2, 11.2, 0.45, "worn", part="bolt")              # 노리쇠
    m.box(11.6, 12.2, 9.8, 10.4, 1.1, "worn", x=1.5, part="bolt")
    m.box(11.3, 12.5, 9.0, 10.2, 0.55, "worn", x=2.8, part="bolt")
    m.box(5.2, 8.0, 5.6, 8.4, 0.7, "iron", part="mag")
    trigger(m, 8.8, 8.3, "brass")
    stock(m, 11.8, 10.4, "walnut", "brass", 15.0)
    m.aim(-16.0, 10.5, 0)
    scope(m, 1.6, 9.6, "iron", "brass", 11.4, 0.9)
    return m


def dmr_light():
    m = Model()
    m.box(-13.0, 3.0, 10.0, 10.9, 0.45, "dark")
    m.box(-14.6, -12.6, 9.7, 11.2, 0.7, "worn")
    m.box(-7.0, 4.0, 8.9, 11.8, 0.95, "tan")
    for i in range(4):
        m.box(-6.0 + i * 2.6, -4.4 + i * 2.6, 9.6, 11.0, 1.0, "dark")
    m.box(4.0, 13.4, 8.8, 11.8, 1.0, "dark")
    m.box(7.0, 10.2, 9.8, 11.0, 1.06, "worn", part="bolt")
    m.box(5.0, 7.8, 2.2, 8.8, 0.7, "tan", 6, (8.6, 6.4), part="mag")
    trigger(m, 8.4, 8.7)
    grip(m, 11.0, 8.8, "tan", 6.0)
    m.box(13.4, 23.4, 10.0, 11.0, 0.45, "worn")              # 구멍 뚫린 가벼운 개머리판
    m.box(15.0, 23.4, 6.2, 6.9, 0.45, "worn", -10, (6.4, 23.0))
    m.box(23.2, 24.0, 5.6, 11.6, 0.9, "dark")
    m.aim(-14.6, 10.45, 0)
    scope(m, 4.4, 7.0, "dark", "dark", 11.8, 0.85)
    return m


def dmr_heavy():
    m = Model(1.0)
    m.box(-14.0, 2.0, 9.6, 11.4, 0.9, "steel")
    m.box(-17.0, -13.4, 8.8, 12.2, 1.9, "worn")              # 화살촉 제퇴기
    m.box(-16.4, -15.8, 9.4, 11.6, 2.0, "dark")
    m.box(-15.0, -14.4, 9.4, 11.6, 2.0, "dark")
    m.box(-4.0, 15.0, 8.0, 12.0, 1.5, "rust")
    m.box(-3.0, 4.0, 8.8, 10.8, 1.56, "dark")
    m.box(6.6, 11.6, 9.6, 11.4, 1.58, "worn", part="bolt")
    m.box(9.6, 10.6, 10.0, 11.0, 1.0, "worn", x=2.2, part="bolt")
    m.box(4.4, 9.4, 2.8, 8.2, 1.2, "steel", part="mag")
    m.box(4.2, 9.6, 2.2, 3.0, 1.28, "dark", part="mag")
    m.box(-3.4, -2.2, 1.8, 8.2, 0.35, "worn", -16, (8.0, -2.8), x=-1.4)
    m.box(-3.4, -2.2, 1.8, 8.2, 0.35, "worn", -16, (8.0, -2.8), x=1.4)
    trigger(m, 10.2, 8.1)
    grip(m, 12.6, 8.4, "dark", 6.0)
    m.box(15.0, 26.0, 8.6, 11.6, 1.2, "rust")
    m.box(20.6, 25.0, 4.8, 8.6, 0.8, "steel")
    m.box(26.0, 27.6, 4.6, 12.2, 1.4, "dark")
    m.aim(-17.0, 10.5, 0)
    scope(m, 2.0, 12.0, "steel", "dark", 12.0, 1.25)
    return m


def dmr_silent():
    m = Model()
    m.box(-16.0, -4.4, 9.0, 11.8, 1.4, "dark")
    for z in (-15.4, -10.4, -5.2):
        m.box(z, z + 0.7, 8.9, 11.9, 1.48, "polymer")
    m.box(-4.4, 5.0, 8.4, 11.8, 1.15, "olive")
    for i in range(3):                                        # 위장천
        m.box(-3.6 + i * 3.0, -2.2 + i * 3.0, 8.2, 12.0, 1.24, "tan" if i % 2 else "polymer")
    m.box(5.0, 13.6, 8.8, 11.6, 1.0, "polymer")
    m.box(8.2, 11.2, 9.8, 11.0, 1.06, "dark", part="bolt")
    m.box(5.4, 8.6, 4.0, 8.8, 0.72, "polymer", 5, (8.6, 7.0), part="mag")
    trigger(m, 9.0, 8.7, "dark")
    m.box(12.0, 15.0, 3.6, 9.2, 0.9, "olive", -22, (8.8, 13.6))
    m.box(13.6, 25.4, 8.6, 11.0, 0.95, "olive")
    m.box(19.6, 25.4, 5.0, 8.8, 0.85, "polymer")
    m.box(25.4, 26.2, 4.6, 11.2, 1.0, "dark")
    m.aim(-16.0, 10.4, 0)
    scope(m, 3.4, 9.4, "polymer", "dark", 11.6, 0.95)
    return m


def lock(m, z, y, side=1.3):
    """화문과 용두, 불붙은 심지."""
    m.box(z - 1.0, z + 5.0, y - 1.4, y + 0.6, 0.2, "brass", x=side)
    m.box(z - 0.8, z + 0.8, y + 0.6, y + 1.1, 0.5, "brass", x=side + 0.2)
    m.box(z + 2.8, z + 3.5, y, y + 3.4, 0.2, "worn", -24, (y, z + 3.2), x=side + 0.25)
    m.box(z + 1.0, z + 2.2, y + 2.6, y + 3.2, 0.22, "cord", x=side + 0.25)
    m.box(z + 0.6, z + 1.0, y + 2.6, y + 3.2, 0.24, "ember", x=side + 0.25)


def matchlock_body(m, wood, front, metal="brass"):
    m.box(front, 9.0, 8.2, 10.0, 1.0, wood)
    m.box(8.4, 13.6, 7.6, 10.4, 1.05, wood, 14, (9.6, 9.0))
    m.box(12.6, 22.0, 5.2, 9.0, 1.0, wood, 6, (8.2, 12.6))
    m.box(22.0, 22.7, 4.4, 8.4, 1.05, metal, 6, (8.2, 12.6))
    trigger(m, 6.6, 8.3, metal)


def matchlock():
    m = Model(2.0)
    m.box(-17.0, 8.0, 10.0, 11.6, 0.8, "iron")
    m.box(-17.6, -16.6, 9.8, 11.8, 0.95, "iron")
    matchlock_body(m, "walnut", -13.0)
    for z in (-12.0, -5.0, 2.0):
        m.box(z, z + 0.8, 8.1, 11.7, 1.06, "brass")
    m.box(-14.6, 4.0, 7.6, 8.1, 0.25, "wood", part="mag")                # 꽂을대
    lock(m, 4.4, 10.0)
    m.box(-16.6, -16.1, 11.7, 12.3, 0.2, "brass")
    m.box(6.8, 7.4, 11.6, 12.3, 0.4, "iron")
    return m.aim(-17.6, 10.8, 12.4)


def matchlock_twin():
    m = Model(4.0)
    for x in (-0.95, 0.95):
        m.box(-13.0, 8.0, 10.0, 11.5, 0.8, "worn", x=x)
        m.box(-13.4, -12.6, 9.8, 11.7, 0.9, "steel", x=x)
    matchlock_body(m, "wood", -9.0, "iron")
    m.box(-9.0, 6.0, 8.6, 10.2, 1.5, "wood")
    for z in (-8.4, -1.4):
        m.box(z, z + 0.8, 8.4, 11.7, 1.8, "iron")
    lock(m, 4.4, 10.0, 1.9)
    lock(m, 4.4, 10.0, -1.9)
    m.box(-12.4, -11.9, 11.5, 12.2, 0.2, "brass")
    return m.aim(-13.4, 10.7, 12.3)


def matchlock_long():
    m = Model(6.0)
    m.box(-21.6, 8.0, 10.0, 11.2, 0.6, "steel")
    m.box(-22.0, -20.8, 9.8, 11.4, 0.75, "platinum")
    matchlock_body(m, "tan", -19.0, "platinum")
    for z in (-18.4, -13.4, -8.4, -3.4, 1.6):
        m.box(z, z + 0.6, 8.1, 11.3, 1.05, "platinum")
    m.box(-20.0, 2.0, 7.6, 8.0, 0.22, "worn", part="mag")
    lock(m, 4.4, 10.0)
    m.box(-21.4, -21.0, 11.4, 12.2, 0.15, "brass")
    m.box(5.8, 6.4, 11.2, 12.3, 0.45, "steel")
    return m.aim(-22.0, 10.6, 12.3)


def matchlock_blunderbuss():
    m = Model(6.0)
    m.box(-5.0, 8.0, 9.8, 11.8, 1.0, "brass")
    for step, (half, z) in enumerate(((1.4, -7.4), (1.9, -9.2), (2.5, -11.0))):   # 나팔 총구
        m.box(z, z + 2.6, 10.8 - half, 10.8 + half, half, "brass")
    m.box(-11.2, -11.0, 8.9, 12.7, 1.9, "dark")
    matchlock_body(m, "walnut", -5.4, "copper")
    for z in (-4.6, 1.0):
        m.box(z, z + 0.8, 8.1, 11.9, 1.1, "copper")
    lock(m, 4.4, 10.0)
    m.box(-10.6, -10.2, 13.3, 13.8, 0.2, "worn")
    return m.aim(-11.2, 10.8, 13.9)


def matchlock_siege():
    m = Model(3.0)
    m.box(-15.0, 8.6, 9.2, 13.0, 1.9, "brass")               # 황동 포신
    m.box(-16.6, -14.0, 8.8, 13.4, 2.3, "brass")
    m.box(-16.75, -16.6, 10.0, 12.2, 1.1, "dark")
    for z in (-10.6, -4.6, 1.4):
        m.box(z, z + 1.2, 8.9, 13.3, 2.2, "copper")
    m.box(8.6, 10.2, 9.8, 12.4, 1.3, "copper")
    m.box(-9.0, 9.0, 7.0, 9.4, 1.4, "walnut")
    m.box(-9.6, 9.0, 6.6, 7.2, 1.1, "iron")
    m.box(-7.0, -5.6, 1.8, 7.0, 0.8, "walnut")
    m.box(8.4, 13.6, 7.2, 10.2, 1.3, "walnut", 14, (9.4, 9.0))
    m.box(12.6, 21.0, 4.6, 9.0, 1.4, "walnut", 6, (8.2, 12.6))
    m.box(21.0, 22.6, 3.8, 9.2, 1.6, "iron", 6, (8.2, 12.6))
    trigger(m, 6.6, 7.1, "iron")
    lock(m, 4.4, 11.0, 2.2)
    m.box(-16.0, -15.4, 13.4, 14.2, 0.25, "worn")
    return m.aim(-16.7, 11.1, 14.3)


def fun_potato():
    m = Model(2.0)
    m.box(-14.0, 4.0, 8.4, 13.2, 2.4, "cream")               # 배수관 포신
    m.box(-14.9, -13.4, 8.0, 13.6, 2.8, "cream")
    m.box(-15.0, -14.2, 9.2, 12.4, 1.6, "potato", part="mag")
    m.box(-14.6, -13.8, 8.8, 12.8, 1.2, "potato", part="mag")
    m.box(-8.0, -7.0, 8.2, 13.4, 2.6, "worn")
    m.box(1.0, 2.0, 8.2, 13.4, 2.6, "worn")
    m.box(3.4, 13.0, 7.8, 13.8, 3.0, "olive")                 # 연소통
    m.box(13.0, 14.0, 8.6, 13.0, 2.4, "cream")
    m.box(6.0, 8.4, 13.8, 15.0, 0.9, "orange")
    m.box(-6.0, -3.4, 3.6, 8.6, 0.9, "wood")
    grip(m, 8.4, 8.2, "wood", 6.0)
    trigger(m, 5.6, 7.9)
    return m.aim(-15.0, 10.8, 15.0)


def fun_slime():
    m = Model()
    m.box(-2.0, 11.0, 8.8, 12.2, 1.4, "navy")
    m.box(-9.0, -2.0, 9.6, 11.6, 1.0, "cream")
    m.box(-10.6, -8.6, 9.0, 12.2, 1.6, "slime")
    for i in range(3):
        m.box(-7.6 + i * 1.8, -6.8 + i * 1.8, 9.2, 12.0, 1.35, "orange")
    m.box(1.0, 8.4, 12.2, 17.4, 2.2, "slime", part="mag")                 # 위에 얹은 점액통
    m.box(0.6, 8.8, 12.0, 12.8, 2.4, "navy", part="mag")
    m.box(0.6, 8.8, 17.2, 18.0, 2.4, "navy", part="mag")
    m.box(-3.0, -0.6, 4.8, 9.0, 0.8, "navy", 6, (8.8, -1.8))
    grip(m, 7.6, 9.0, "orange", 6.2)
    trigger(m, 4.6, 8.9)
    m.box(11.0, 16.0, 9.4, 11.4, 1.0, "navy")
    m.box(-9.8, -9.2, 12.2, 13.4, 0.2, "orange", x=-2.6)
    return m.aim(-10.6, 10.6, 18.4)


def fun_air():
    m = Model(1.0)
    m.box(-6.0, 3.0, 9.4, 11.8, 1.2, "worn")
    for half, z in ((1.7, -8.0), (2.3, -9.8), (2.9, -11.6)):  # 넓은 바람 나팔
        m.box(z, z + 2.4, 10.6 - half, 10.6 + half, half, "tank")
    m.box(-11.75, -11.6, 8.4, 12.8, 2.2, "dark")
    m.box(3.0, 13.0, 8.6, 12.4, 1.5, "tank")
    m.box(1.0, 14.0, 4.6, 8.4, 1.8, "tank", part="mag")                   # 압축 공기통
    m.box(0.2, 1.4, 5.0, 8.0, 1.4, "worn", part="mag")
    m.box(13.6, 14.8, 5.4, 7.6, 1.0, "brass", part="mag")
    m.box(6.0, 9.0, 12.4, 14.0, 0.5, "cream", x=0.0)          # 압력계
    m.box(9.0, 9.1, 12.7, 13.7, 0.3, "ember")
    grip(m, 13.4, 9.0, "dark", 7.0)
    trigger(m, 10.6, 4.9)
    m.box(14.0, 21.0, 9.6, 11.0, 0.6, "worn")
    m.box(21.0, 22.0, 6.4, 11.8, 1.1, "dark")
    m.box(-10.8, -10.4, 13.4, 14.2, 0.2, "orange")
    return m.aim(-11.7, 10.6, 14.3)


def fun_popper():
    m = Model(4.0)
    stripes = ("orange", "cream", "navy", "cream", "orange", "cream")
    for i, color in enumerate(stripes):                        # 종이 고깔
        half = 3.4 - i * 0.42
        z = -12.0 + i * 2.6
        m.box(z, z + 2.7, 10.6 - half, 10.6 + half, half, color)
    m.box(-12.15, -12.0, 8.0, 13.2, 2.6, "dark")
    m.box(-12.4, -11.6, 9.2, 12.0, 1.2, "slime")
    m.box(-12.5, -11.8, 10.4, 12.8, 0.5, "ember", x=1.2)
    m.box(3.4, 10.0, 9.4, 11.8, 1.1, "wood")
    m.box(10.0, 14.0, 10.4, 10.8, 0.2, "cord")
    m.box(13.6, 14.8, 9.8, 11.4, 0.8, "orange")
    grip(m, 6.0, 9.8, "wood", 6.6)
    trigger(m, 3.4, 9.5, "brass")
    m.box(8.4, 9.0, 11.8, 14.2, 0.3, "brass")
    return m.aim(-12.4, 10.6, 14.4)


def fun_dart():
    m = Model()
    m.box(-4.0, 10.0, 8.8, 12.4, 1.3, "navy")
    m.box(-4.4, 3.0, 9.4, 11.8, 1.38, "cream")
    m.box(-7.0, -4.0, 9.6, 11.8, 1.1, "orange")
    m.box(-7.6, -6.8, 10.2, 11.2, 0.5, "orange")
    m.box(-3.0, 9.0, 12.4, 13.0, 0.6, "cream")
    for i in range(3):                                         # 옆에 꽂은 다트
        m.box(3.4 + i * 1.9, 4.4 + i * 1.9, 9.4, 12.2, 0.35, "slime", x=1.6, part="mag")
        m.box(3.4 + i * 1.9, 4.4 + i * 1.9, 12.0, 12.8, 0.38, "orange", x=1.6, part="mag")
    m.box(7.6, 9.8, 12.6, 14.0, 0.5, "orange")
    grip(m, 6.0, 9.0, "navy", 6.4)
    trigger(m, 3.0, 8.9, "orange")
    m.box(0.0, 2.2, 3.4, 8.8, 0.7, "cream")
    m.box(-6.4, -5.8, 11.8, 14.2, 0.2, "orange")
    return m.aim(-7.6, 10.7, 14.4)


# 종류별 자세. 손에 든 위치 (x, y, z, 크기), 3인칭 (x, y, z), 아이콘 크기, 3인칭 크기
HOLD = {
    "p9": ((-3.4, 4.0, -1.0, 0.72), (0, 1.5, 1.0), 1.0, 0.5),
    "s12": ((-3.0, 3.4, -1.0, 0.62), (0, 0.5, 1.5), 0.62, 0.6),
    "m9": ((-3.0, 3.6, -1.5, 0.62), (0, 1.0, 1.0), 0.72, 0.55),
    "r5": ((-3.0, 3.2, -1.0, 0.62), (0, 0.5, 1.5), 0.62, 0.6),
    "d7": ((-3.0, 3.0, -1.0, 0.62), (0, 0.5, 1.5), 0.58, 0.6),
    "ml": ((-3.0, 3.4, -1.0, 0.60), (0, 0.5, 1.5), 0.60, 0.6),
    "fun": ((-3.0, 3.0, -1.5, 0.60), (0, 1.0, 1.0), 0.72, 0.55),
}
GUNS = {
    "p9_standard": pistol, "p9_silent": pistol_silent, "p9_revolver": pistol_revolver,
    "p9_burst": pistol_burst, "p9_rapid": pistol_rapid,
    "s12_pump": shotgun, "s12_double": shotgun_double, "s12_slug": shotgun_slug, "s12_auto": shotgun_auto,
    "s12_wide": shotgun_wide,
    "m9_standard": smg, "m9_rapid": smg_rapid, "m9_silent": smg_silent, "m9_drum": smg_drum,
    "m9_assault": smg_assault,
    "r5_standard": rifle, "r5_precise": rifle_precise, "r5_short": rifle_short, "r5_burst": rifle_burst,
    "r5_heavy": rifle_heavy,
    "d7_standard": dmr, "d7_bolt": dmr_bolt, "d7_light": dmr_light, "d7_heavy": dmr_heavy,
    "d7_silent": dmr_silent,
    "ml_standard": matchlock, "ml_twin": matchlock_twin, "ml_long": matchlock_long,
    "ml_blunderbuss": matchlock_blunderbuss, "ml_siege": matchlock_siege,
    "fun_potato": fun_potato, "fun_slime": fun_slime, "fun_air": fun_air, "fun_popper": fun_popper,
    "fun_dart": fun_dart,
}
# 왼손이 받치는 자리 (z, y, 반폭, 쥐는 법). cup은 아래에서 받치고 fist는 세운 손잡이를 쥔다.
LEFT = {
    "p9_standard": (4.6, 4.2, 1.5, "cup"), "p9_silent": (4.6, 4.2, 1.5, "cup"), "p9_revolver": (6.6, 4.2, 1.5, "cup"),
    "p9_burst": (4.6, 4.2, 1.5, "cup"), "p9_rapid": (-0.6, 5.6, 0.6, "fist"),
    "s12_pump": (-4.0, 7.7, 1.25, "cup"), "s12_double": (-2.0, 8.2, 1.35, "cup"), "s12_slug": (-2.5, 7.5, 1.3, "cup"),
    "s12_auto": (-3.0, 8.6, 1.2, "cup"), "s12_wide": (-1.7, 7.3, 1.35, "cup"),
    "m9_standard": (-0.4, 6.4, 0.75, "fist"), "m9_rapid": (0.2, 7.0, 0.7, "fist"),
    "m9_silent": (-5.5, 7.6, 1.2, "cup"), "m9_drum": (-0.1, 6.6, 0.8, "fist"), "m9_assault": (-6.0, 6.6, 0.8, "fist"),
    "r5_standard": (-3.5, 8.7, 1.2, "cup"), "r5_precise": (-4.5, 9.0, 1.05, "cup"), "r5_short": (-1.9, 6.4, 0.8, "fist"),
    "r5_burst": (-1.5, 8.2, 1.28, "cup"), "r5_heavy": (-3.0, 8.4, 1.3, "cup"),
    "d7_standard": (-1.0, 7.6, 1.05, "cup"), "d7_bolt": (-3.5, 8.2, 1.05, "cup"), "d7_light": (-2.0, 8.9, 0.95, "cup"),
    "d7_heavy": (0.0, 8.0, 1.5, "cup"), "d7_silent": (0.0, 8.4, 1.15, "cup"),
    "ml_standard": (-4.0, 8.0, 1.0, "cup"), "ml_twin": (-3.0, 8.4, 1.5, "cup"), "ml_long": (-5.0, 8.0, 1.0, "cup"),
    "ml_blunderbuss": (-1.0, 8.2, 1.0, "cup"), "ml_siege": (-6.3, 4.4, 0.8, "fist"),
    "fun_potato": (-4.7, 6.0, 0.9, "fist"), "fun_slime": (-1.8, 6.8, 0.8, "fist"), "fun_air": (4.0, 4.6, 1.8, "cup"),
    "fun_popper": (-1.0, 8.9, 1.75, "cup"), "fun_dart": (1.1, 6.0, 0.7, "fist"),
}
# 방아쇠에서 어림한 자리가 맞지 않는 오른손 (z, y)
RIGHT = {
    "s12_pump": (15.8, 7.0), "s12_double": (12.2, 7.0), "d7_bolt": (13.9, 7.0), "r5_burst": (6.4, 5.6),
    "ml_standard": (11.4, 6.9), "ml_twin": (11.4, 6.9), "ml_long": (11.4, 6.9), "ml_blunderbuss": (11.4, 6.9),
    "ml_siege": (11.4, 6.6), "fun_air": (15.0, 5.8),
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
    "p9_revolver": ("cylinder", (-2.9, -0.7, 0)), "ml_standard": ("ram", (0, 3.0, -13)), "ml_long": ("ram", (0, 2.8, -13)),
    "fun_potato": ("free", (0, -7, -13)), "fun_slime": ("free", (-3, 12, 0)), "fun_dart": ("free", (9, -7, 2)),
}
# 조준기가 슬라이드와 함께 움직이는 권총
SLIDE_SIGHTS = {"p9_standard", "p9_silent", "p9_burst"}
# 조준할 때 총 윗면이 닿는 높이. 화면 조준기의 아랫변이 총 위에 얹힌다 (화면 높이의 절반이 1).
SEAT = {"d7": 0.64, "ml": 0.29, "fun": 0.20}
# 조준할 때 눈에서 창까지의 거리(블록). 권총은 팔을 뻗는다.
EYE = {"p9": 0.56}
YAW = 2  # 손에 든 총이 화면 가운데를 향하도록 트는 각도


def display(hold):
    """회전은 총구가 앞을 향하도록 고정한다."""
    (fx, fy, fz, fs), third, icon, scale = hold
    first = {"rotation": [0, YAW, 0], "translation": [fx, fy, fz], "scale": [fs] * 3}
    other = {"rotation": [75, 0, 0], "translation": list(third), "scale": [scale] * 3}
    return {
        "firstperson_righthand": first, "firstperson_lefthand": first,
        "thirdperson_righthand": other, "thirdperson_lefthand": other,
        "gui": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [icon] * 3},
        "ground": {"rotation": [0, 0, 90], "translation": [0, 1, 0], "scale": [0.4] * 3},
        "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [icon] * 3},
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


def flash_model(gun, hold, size):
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
    (fx, fy, fz, scale), *_ = hold
    z, y = (gun.muzzle[0] - 8) * scale, (gun.muzzle[1] - 8) * scale
    turn = np.radians(YAW)
    first = {"rotation": [0, YAW, 0], "scale": [scale] * 3,
             "translation": [round(fx + z * np.sin(turn), 3), round(fy + y, 3), round(fz + z * np.cos(turn), 3)]}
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

    z, top = gun.trigger
    right = RIGHT.get(name, (z + 4.7, top - 2.8))
    left = LEFT[name]
    bolt, mag = of("bolt"), of("mag")
    data = {"right": [8, right[1], right[0] + gun.shift],
            "left": [8, left[1], left[0] + gun.shift], "half": left[2], "grip": left[3],
            "muzzle": [8, gun.muzzle[1], gun.muzzle[0]]}
    if name in SLIDE_SIGHTS:
        data["slides"] = True
    if bolt is not None:
        style, travel = BOLTS.get(name, ("slide", 2.4 if name[:2] == "p9" else 2.8))
        low, high = bolt.min(0), bolt.max(0)
        data |= {"bolt": style, "travel": travel, "rack": RACKS.get(name, 0), "handle": [high[0], (low[1] + high[1]) / 2, (low[2] + high[2]) / 2]}
    if mag is not None:
        style, out = MAGS.get(name, ("box", (0, -15, 4)))
        low = mag[mag[:, 1] < mag[:, 1].min() + 2.5]
        data |= {"mag": style, "out": out, "hold": [8, mag[:, 1].min() + 0.8, low[:, 2].mean()]}
    return json.loads(json.dumps(data), parse_float=lambda x: round(float(x), 3))


def dress(name, m):
    """전용 텍스처를 칠해 저장하고 모델에 적을 이름을 돌려준다."""
    skin(name, m.elements, m.materials).save(ASSETS / "textures" / "item" / f"{name}.png")
    return {"parts": f"zbs:item/{name}", "glass": "zbs:item/glass", "particle": f"zbs:item/{name}"}


def solid(name, boxes):
    """손이나 탄피처럼 가운데(8, 8, 8)를 기준으로 만든 작은 모델."""
    m = Model()
    for x0, x1, y0, y1, z0, z1, material in boxes:
        m.box(z0 + 8, z1 + 8, y0 + 8, y1 + 8, (x1 - x0) / 2, material, x=(x0 + x1) / 2)
    return {"textures": dress(name, m), "elements": m.elements,
            "display": {"firstperson_righthand": {"scale": [1, 1, 1]}, "firstperson_lefthand": {"scale": [1, 1, 1]}}}


def hands():
    # 세운 손잡이를 쥔 주먹. 방아쇠는 -Z 쪽이다.
    fist = [(-1.15, 1.35, -1.9, 1.7, -0.9, 1.5, "glove")]
    for i in range(4):
        fist.append((-1.55, 1.5, -1.85 + i * 0.9, -1.07 + i * 0.9, -1.75, -0.85, "knuckle" if i == 3 else "glove"))
        fist.append((-1.6, -1.1, -1.85 + i * 0.9, -1.07 + i * 0.9, -1.2, 0.3, "glove"))
    fist += [(1.3, 1.62, -1.5, 1.3, -0.8, 1.3, "knuckle"), (-1.6, -1.05, 1.0, 1.8, -0.9, 1.4, "glove"),
             (-1.0, 1.15, -1.6, 1.3, 1.4, 2.6, "glove")]
    # 아래에서 받친 손. 위쪽 y=0이 총 밑면이다.
    cup = [(-1.35, 1.35, -1.25, 0.0, -1.9, 1.8, "glove"), (-1.2, 1.2, -1.5, -1.2, -1.4, 1.3, "knuckle")]
    for i in range(4):
        cup.append((1.15, 1.75, -1.0, 1.5 - 0.12 * abs(i - 1.5), -1.9 + i * 0.95, -1.08 + i * 0.95, "glove"))
        cup.append((1.0, 1.5, 1.1, 1.5, -1.85 + i * 0.95, -1.12 + i * 0.95, "knuckle"))
    cup += [(-1.75, -1.15, -1.0, 1.7, -0.9, 0.1, "glove"), (-1.1, 1.1, -1.4, -0.1, 1.7, 2.8, "glove")]
    return fist, cup


def arm(cloth):
    return [(-1.25, 1.25, -1.15, 1.15, -0.6, 1.4, "glove"), (-1.5, 1.5, -1.4, 1.4, 1.2, 2.2, "dark"),
            (-1.65, 1.65, -1.5, 1.5, 2.2, 7.0, cloth), (-1.85, 1.85, -1.7, 1.7, 6.6, 15.0, cloth)]


def glass_texture():
    """가장자리는 코팅 색이 돌고 가운데는 거의 맑은 유리."""
    size = 32
    grid = (np.arange(size) + 0.5) / size * 2 - 1
    x, y = np.meshgrid(grid, grid)
    edge = np.clip((np.maximum(np.abs(x), np.abs(y)) - 0.62) / 0.38, 0, 1)
    glint = (np.abs(x + y + 0.75) < 0.10) | (np.abs(x + y + 0.45) < 0.035)
    image = np.zeros((size, size, 4))
    image[..., 0] = 96 + 40 * edge
    image[..., 1] = 150 - 10 * edge
    image[..., 2] = 158 - 40 * edge
    image[..., 3] = 16 + 54 * edge ** 1.5
    image[glint] = [226, 240, 240, 46]
    return Image.fromarray(image.astype("uint8"), "RGBA")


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
    glass_texture().save(pictures / "glass.png")
    for step in range(4):
        smoke_texture(step).save(pictures / f"smoke_{step}.png")
        item(f"smoke_{step}", card(f"smoke_{step}", 0))
    rigs = {}
    fist, cup = hands()
    item("hand_fist", solid("hand_fist", fist))
    item("hand_cup", solid("hand_cup", cup))
    item("arm_olive", solid("arm_olive", arm("cloth_olive")))
    item("arm_rust", solid("arm_rust", arm("cloth_rust")))
    item("casing_brass", solid("casing_brass", [(-0.3, 0.3, -0.3, 0.3, -0.9, 0.7, "brass"), (-0.36, 0.36, -0.36, 0.36, 0.7, 0.9, "copper")]))
    item("casing_shell", solid("casing_shell", [(-0.5, 0.5, -0.5, 0.5, -1.4, 0.7, "shell"), (-0.55, 0.55, -0.55, 0.55, 0.6, 1.2, "brass")]))
    for name, build in GUNS.items():
        gun, hold = build(), HOLD[name.split("_")[0]]
        gun.kind = name.split("_")[0]
        furnish(name, gun)
        mount(name, gun)
        refine(gun)
        rigs[name] = rig(name, gun)
        textures = dress(name, gun)
        for part in ("body", "bolt", "mag", "sight"):
            elements = [e for e, p in zip(gun.elements, gun.parts) if p == part]
            if elements:
                item(f"{name}_{part}", {"textures": textures, "elements": elements, "display": display(hold)})
        item(name, {"textures": textures,
                    "elements": gun.elements, "display": display(hold)})
        # 모드는 조준 자세를 이 모델의 display에서 읽는다.
        write(ASSETS / "models" / "item" / f"{name}_aim.json",
              {"parent": f"zbs:item/{name}", "display": aim_display(gun, hold[0][3])})
        item(f"{name}_flash", flash_model(gun, hold, 14 if name[:2] in ("s1", "ml", "d7") else 10))
    write(ASSETS / "rigs.json", rigs)
    face = {"uv": [0, 0, 16, 16], "texture": "#hole"}
    item("bullet_hole", {"textures": {"hole": "zbs:item/hole", "particle": "zbs:item/hole"},
                         "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "faces": {"north": face, "south": face}}]})
    write(ROOT / "pack.mcmeta",
          {"pack": {"description": "ZBS", "min_format": 104, "max_format": 104}})


if __name__ == "__main__":
    main()

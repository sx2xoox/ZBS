#!/usr/bin/env python3
"""조준기 시안 네 장과 재미용 총 다섯 정의 조준기를 그린다.

좌표는 시안(reticle_4_sheet_final.png)에서 한 칸의 한가운데를 원점으로 잰 것이다.
점과 가운데 눈금은 멀리 있는 사람을 가리지 않게 시안보다 가늘다. 흰 층은 게임이 상태에 맞춰 물들인다.
실행: python3 tools/build_reticles.py [미리보기.png]
"""
import sys

import numpy as np
from PIL import Image, ImageDraw

from build_cards import save

DENSITY = 3   # 시안 1칸에 넣는 점의 수
SMOOTH = 4    # 계단을 없애려고 더 크게 그리는 배율
WHITE = (255, 255, 255, 255)
INK = (13, 14, 16, 225)


class Layer:
    """가운데가 원점인 투명한 종이."""

    def __init__(self, width, height):
        self.size = width, height
        self.k = DENSITY * SMOOTH
        self.image = Image.new("RGBA", (width * self.k, height * self.k), (0, 0, 0, 0))
        self.pen = ImageDraw.Draw(self.image)

    def at(self, point):
        return (point[0] + self.size[0] / 2) * self.k, (point[1] + self.size[1] / 2) * self.k

    def area(self, points, color=WHITE):
        self.pen.polygon([self.at(p) for p in points], fill=color)
        return self

    def line(self, points, width, color=WHITE, closed=False, soft=False):
        """꺾이는 곳이 뾰족하게 이어지는 선. soft면 둥글게 잇는다."""
        points = [np.array(p, float) for p in points]
        pairs = list(zip(points, points[1:] + points[:1])) if closed else list(zip(points, points[1:]))
        for a, b in pairs:
            along = (b - a) / np.linalg.norm(b - a) * width / 2
            across = np.array([-along[1], along[0]])
            self.area([a + across, b + across, b - across, a - across], color)
        joints = points if closed else points[1:-1]
        for p in joints:
            if soft:
                self.dot(p, width / 2, color)
            else:
                r = width / 2 * 0.82
                self.dot(p, r, color)
        return self

    def dot(self, center, radius, color=WHITE):
        x, y = self.at(center)
        r = radius * self.k
        self.pen.ellipse([x - r, y - r, x + r, y + r], fill=color)
        return self

    def band(self, center, inner, outer, start, end, color=WHITE):
        """부채꼴 띠. 각도는 오른쪽이 0도, 아래가 90도."""
        angles = np.radians(np.linspace(start, end, 90))
        rim = [(center[0] + outer * np.cos(a), center[1] + outer * np.sin(a)) for a in angles]
        core = [(center[0] + inner * np.cos(a), center[1] + inner * np.sin(a)) for a in angles[::-1]]
        return self.area(rim + core, color)

    def done(self):
        w, h = self.size
        data = np.asarray(self.image, float)
        alpha = data[..., 3:] / 255
        bulk = (data[..., :3] * alpha).reshape(h * DENSITY, SMOOTH, w * DENSITY, SMOOTH, 3).mean((1, 3))
        cover = alpha.reshape(h * DENSITY, SMOOTH, w * DENSITY, SMOOTH, 1).mean((1, 3))
        color = np.where(cover > 0, bulk / np.maximum(cover, 1e-6), 255)
        return Image.fromarray(np.concatenate([color, cover * 255], 2).round().astype("uint8"), "RGBA")


def around(points):
    """왼쪽 위 조각을 네 귀퉁이에 놓는다."""
    return [[(x * sx, y * sy) for x, y in points] for sx in (1, -1) for sy in (1, -1)]


def octagon(w, h, cut_x, cut_y):
    return [(-w + cut_x, -h), (w - cut_x, -h), (w, -h + cut_y), (w, h - cut_y), (w - cut_x, h), (-w + cut_x, h),
            (-w, h - cut_y), (-w, -h + cut_y)]


# ── 01 권총·SMG·AR

def holo_ink():
    a = Layer(272, 240)
    outer, inner = octagon(122, 106, 32, 32), octagon(113, 97, 32, 32)
    a.area(outer, INK).area(inner, (0, 0, 0, 0))
    for side in (-1, 1):
        a.area([(side * 123, -38), (side * 109, -30), (side * 109, 30), (side * 123, 38)], INK)
        a.area([(-52, side * 107), (-46, side * 94), (46, side * 94), (52, side * 107)], INK)
    return a


def holo_line():
    a = Layer(320, 288)
    a.line(octagon(127, 111, 35, 35), 4.4, closed=True, soft=True)
    for side in (-1, 1):
        a.area([(side * 128, -39), (side * 119, -32), (side * 119, 32), (side * 128, 39)])
        a.line([(side * 140, 0), (side * 154, 0)], 2)
    for corner in around([(-109, -47), (-109, -70), (-85, -94), (-59, -94)]):
        a.line(corner, 1.7)
    for corner in around([(-142, -108), (-142, -125), (-126, -125)]):
        a.line(corner, 1.7)
    for tick in around([(-147, -129), (-157, -139)]):
        a.line(tick, 1.7)
    return a


def holo_arm():
    """가운데 점에서 위로 뻗은 눈금선. 나머지 셋은 돌려 쓴다. 밑변이 원점이다."""
    a = Layer(16, 64)
    return a.line([(0, 30), (0, -30)], 1.1).line([(0, 11), (0, -30)], 1.7).line([(-6, 11), (6, 11)], 1.2)


def arc_gauge(fill):
    """왼쪽 잔탄 아치. 오른쪽은 뒤집어 쓴다. 원점은 화면 한가운데에서 왼쪽으로 166칸."""
    a = Layer(44, 184)
    center, inner, outer = (165, 0), 170, 183
    if fill:
        for low, high in ((152.6, 164.6), (165.8, 179.4), (180.6, 194.2), (195.4, 207.4)):
            a.band(center, inner + 3, outer - 3, low, high)
        return a
    a.band(center, inner, outer, 151, 209)
    a.band(center, inner + 1.7, outer - 1.7, 151.6, 208.4, (0, 0, 0, 0))
    return a


# ── 02 샷건

BRACKET = [(-118, -104), (-143, -104), (-166, -81), (-166, 81), (-143, 104), (-118, 104)]


def bracket_ink():
    a = Layer(380, 240)
    for side in (-1, 1):
        a.line([(side * -x, y) for x, y in BRACKET], 22, INK)
        a.area([(side * 165, -46), (side * 148, -36), (side * 148, 36), (side * 165, 46)], INK)
    return a


def bracket_line():
    a = Layer(390, 276)
    for side in (-1, 1):
        a.line([(side * -x, y) for x, y in BRACKET], 5.4)
        a.area([(side * 166, -46), (side * 155, -39), (side * 155, 39), (side * 166, 46)])
    for tick in around([(-179, -120), (-190, -131)]):
        a.line(tick, 1.8)
    return a


def stroke():
    """붉은 X의 한 획. 돌려 쓴다. 가로로 놓인 막대."""
    return Layer(28, 8).line([(-9, 0), (9, 0)], 2)


def shell_bar():
    a = Layer(176, 12)
    for x0, x1 in ((-84, -43.4), (-41, 41), (43.4, 84)):
        a.area([(x0, -3), (x1, -3), (x1, 3), (x0, 3)])
    return a


def shell_ends():
    a = Layer(176, 28)
    return a.line([(-84.5, -10), (-84.5, 10)], 2).line([(84.5, -10), (84.5, 10)], 2)


# ── 03 DMR·저격

def scope_ink():
    a = Layer(400, 352)
    a.area(octagon(193, 168, 76, 76), INK).area(octagon(179, 155, 71, 71), (0, 0, 0, 0))
    for side in (-1, 1):
        a.area([(side * 180, -4.5), (side * 137, -4.5), (side * 124, 0), (side * 137, 4.5), (side * 180, 4.5)], INK)
        a.area([(-4.5, side * 156), (-4.5, side * 117), (0, side * 104), (4.5, side * 117), (4.5, side * 156)], INK)
    return a


def scope_line():
    a = Layer(372, 324)
    for corner in around([(-178.5, -72), (-178.5, -86), (-109, -154), (-97, -154)]):
        a.line(corner, 2.6)
    return a


def scope_mil():
    a = Layer(256, 212)
    for side in (-1, 1):
        a.line([(side * 20, 0), (side * 120, 0)], 1.1)
        for i, x in enumerate(range(20, 121, 20)):
            tall = 10 if i in (1, 3, 5) else 5
            a.line([(side * x, -tall), (side * x, tall)], 1.1)
    a.line([(0, -20), (0, -100)], 1.1).line([(0, 20), (0, 100)], 1.1)
    for y, half in ((-20, 5), (-40, 5), (-60, 10), (-80, 5), (-100, 10), (20, 5)):
        a.line([(-half, y), (half, y)], 1.1)
    for y, left in ((40, 63), (60, 48), (80, 38), (100, 31)):
        a.line([(-left, y), (10, y)], 1.1)
    return a


def scope_drop():
    a = Layer(180, 212)
    for y, right in ((40, 84), (60, 50), (80, 39), (100, 34)):
        a.line([(18 if y < 70 else 14, y), (right, y)], 1.3)
    t = np.linspace(0, 1, 30)
    curve = [((1 - s) ** 2 * 66 + 2 * s * (1 - s) * 41 + s * s * 34, (1 - s) ** 2 * 40 + 2 * s * (1 - s) * 66 + s * s * 100)
             for s in t]
    return a.line(curve, 1.3, soft=True)


# ── 04 화승총. 가늠쇠 끝이 원점이다

VEE = [(-90, 2), (-66, 2), (-66, 22), (-30, 22), (-12, 49), (12, 49), (30, 22), (66, 22), (66, 2), (90, 2), (90, 55),
       (107, 73), (107, 99), (-107, 99), (-107, 73), (-90, 55)]


def vee_ink():
    a = Layer(236, 212)
    return a.area(VEE, INK)


def vee_line():
    a = Layer(360, 212)
    a.line(VEE, 2.6, closed=True)
    a.line([(-66, 22), (-66, 73), (66, 73), (66, 22)], 2.6)
    for side in (-1, 1):
        a.line([(side * 118, 27), (side * 170, 27)], 2).line([(side * 118, 40), (side * 141, 40)], 2)
    return a


def vee_post():
    return Layer(32, 104).area([(-0.9, 0), (0.9, 0), (1.3, 30), (8, 49), (-8, 49), (-1.3, 30)])


def vee_arc(first):
    """화약 띠와 장전 띠. 둘이 이어져 아래로 휜 아치가 된다."""
    a = Layer(280, 364)
    center, inner, outer = (0, -8), 170, 189
    return a.band(center, inner, outer, 78 if first else 46, 134 if first else 76.6)


# ── 재미용 총

def fun_symbol(kind):
    a = Layer(148, 148)
    turn = np.radians(np.arange(0, 360, 4))
    if kind == "potato":                 # 울퉁불퉁한 감자 한 알
        r = 54 + 5 * np.sin(turn * 2 + 0.6) + 3 * np.sin(turn * 3)
        a.line(list(zip(r * np.cos(turn) * 1.1, r * np.sin(turn) * 0.9)), 1.8, closed=True, soft=True)
        for x, y in ((-34, -16), (28, -26), (32, 18)):
            a.line([(x - 5, y + 2), (x + 5, y - 2)], 1.6)
    elif kind == "slime":                # 튀어 오른 방울 셋
        a.band((0, 0), 50, 51.8, 20, 160).band((0, 0), 50, 51.8, 200, 340)
        a.dot((-51, 0), 6).dot((51, 0), 6).dot((0, -64), 4)
    elif kind == "air":                  # 퍼지는 바람
        for r, wide in ((26, 34), (42, 38), (58, 42)):
            for side in (0, 180):
                a.band((0, 0), r - 0.9, r + 0.9, side - wide, side + wide)
    elif kind == "popper":               # 터지는 고깔
        a.line([(0, -58), (54, 38), (-54, 38)], 1.8, closed=True)
        for angle in (30, 150, 270):
            c, s = np.cos(np.radians(angle)), np.sin(np.radians(angle))
            a.line([(c * 20, s * 20), (c * 28, s * 28)], 1.7)
    else:                                # 다트의 마름모
        a.line([(0, -56), (56, 0), (0, 56), (-56, 0)], 1.8, closed=True)
        for side in (-1, 1):
            a.line([(side * 40, 0), (side * 66, 0)], 1.6).line([(0, side * 40), (0, side * 66)], 1.6)
    return a


# ── 허리에서 쏠 때

def hip_bracket():
    """왼쪽 대괄호. 오른쪽이 원점 쪽이다."""
    a = Layer(16, 48)
    return a.line([(6, -20), (0, -20), (-5, -14), (-5, 14), (0, 20), (6, 20)], 1.7)


def hip_arm():
    return Layer(8, 16).line([(0, 7), (0, -7)], 1.3)


def hip_mil():
    a = Layer(12, 24)
    return a.line([(0, 11), (0, -11)], 1.1).line([(-3.5, 3), (3.5, 3)], 1.1).line([(-5, -10), (5, -10)], 1.1)


def hip_vee():
    a = Layer(48, 32)
    a.line([(-20, 1), (-11, 1), (-4, 12), (4, 12), (11, 1), (20, 1)], 1.5)
    return a.area([(-0.8, 1), (0.8, 1), (2.2, 10), (-2.2, 10)])


def dot():
    return Layer(16, 16).dot((0, 0), 5)


def dot_ink():
    """밝은 하늘에서도 작은 점이 보이게 받치는 옅은 테."""
    return Layer(16, 16).dot((0, 0), 7.4, (13, 14, 16, 120))


LAYERS = {
    "holo-ink": holo_ink, "holo-line": holo_line, "holo-arm": holo_arm, "holo-gauge": lambda: arc_gauge(False),
    "holo-fill": lambda: arc_gauge(True), "bracket-ink": bracket_ink, "bracket-line": bracket_line, "stroke": stroke,
    "shell-bar": shell_bar, "shell-ends": shell_ends, "scope-ink": scope_ink, "scope-line": scope_line,
    "scope-mil": scope_mil, "scope-drop": scope_drop, "vee-ink": vee_ink, "vee-line": vee_line, "vee-post": vee_post,
    "vee-powder": lambda: vee_arc(True), "vee-load": lambda: vee_arc(False), "hip-bracket": hip_bracket,
    "hip-arm": hip_arm, "hip-mil": hip_mil, "hip-vee": hip_vee, "dot": dot,
    "dot-ink": dot_ink,
    **{f"fun-{kind}": (lambda kind=kind: fun_symbol(kind)) for kind in ("potato", "slime", "air", "popper", "dart")},
}


def preview(images, path):
    """시안과 나란히 놓고 볼 네 칸."""
    board = Image.new("RGBA", (1024 * 3, 1024 * 3), (27, 30, 35, 255))
    off, yellow, red = (244, 244, 240), (246, 196, 38), (228, 56, 40)

    def put(name, x, y, tint=None, turn=0, mirror=False):
        image = images[name]
        if tint:
            data = np.asarray(image).copy()
            data[..., :3] = tint
            image = Image.fromarray(data, "RGBA")
        image = image.rotate(turn, expand=True, resample=Image.BICUBIC)
        if mirror:
            image = image.transpose(Image.FLIP_LEFT_RIGHT)
        board.alpha_composite(image, (round(x * 3 - image.width / 2), round(y * 3 - image.height / 2)))

    put("holo-ink", 256, 256)
    put("holo-line", 256, 256, off)
    for turn, (dx, dy) in ((0, (0, -50)), (90, (-50, 0)), (180, (0, 50)), (270, (50, 0))):
        put("holo-arm", 256 + dx, 256 + dy, off, turn)
    for side in (-1, 1):
        put("holo-gauge", 256 + side * 166, 256, yellow, mirror=side > 0)
        put("holo-fill", 256 + side * 166, 256, yellow, mirror=side > 0)
    put("dot", 256, 256, yellow)
    put("bracket-ink", 768, 256)
    put("bracket-line", 768, 256, off)
    for turn, (dx, dy) in ((45, (15, -15)), (135, (-15, -15)), (225, (-15, 15)), (315, (15, 15))):
        put("stroke", 768 + dx, 256 + dy, red, turn)
    put("shell-bar", 768, 359, yellow)
    put("shell-ends", 768, 359, yellow)
    put("scope-ink", 256, 768)
    put("scope-line", 256, 768, off)
    put("scope-mil", 256, 768, off)
    put("scope-drop", 256, 768, yellow)
    put("dot", 256, 768, red)
    put("vee-ink", 768, 742)
    put("vee-line", 768, 742, off)
    put("vee-post", 768, 742, off)
    put("vee-powder", 768, 742, yellow)
    put("vee-load", 768, 742, red)
    board.convert("RGB").resize((1024, 1024), Image.LANCZOS).save(path)


def main():
    images = {name: make().done() for name, make in LAYERS.items()}
    for name, image in images.items():
        save(image, f"sight-{name}")
        print(f'{name} {image.width // DENSITY}x{image.height // DENSITY}')
    if len(sys.argv) > 1:
        preview(images, sys.argv[1])


if __name__ == "__main__":
    main()

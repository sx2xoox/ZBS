#!/usr/bin/env python3
"""증강 선택 화면의 그림을 만든다. 등급별 카드 틀 3장, 화면 모서리 장식, 증강 31종의 선화.

선화는 흰색 한 가지로 그리고, 카드 등급에 맞는 색은 모드가 입힌다.
실행: python3 tools/build_cards.py [미리보기.png]
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "client/src/main/resources/assets/zbs/textures/gui/card"

YELLOW, INK, RED = "#E7B62B", "#1E1C21", "#E34635"
WHITE, SILVER, STEEL, SLATE = "#EDEDEF", "#CFD4D7", "#969EA9", "#33383C"
GRAPHITE = "#3B3A3F"

SMOOTH = 4


def save(image: Image.Image, name: str) -> None:
    path = OUT / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)
    # 줄여 그려도 계단이 지지 않게 부드럽게 읽는다.
    path.with_suffix(".png.mcmeta").write_text(json.dumps({"texture": {"blur": True, "clamp": True}}) + "\n")


# ── 카드 틀. 시안에서 잰 306×433 좌표를 쓴다.

CARD_W, CARD_H, PAD = 306, 433, 16
SPLIT = 252  # 그림 칸과 글 칸의 경계
OUTER = [(0, 30), (30, 0), (306, 0), (306, 403), (276, 433), (0, 433)]
INNER = [(18, 40), (40, 17), (289, 17), (289, 395), (268, 416), (18, 416)]
BAND = [(18, 40), (40, 17), (217, 17), (179, 55), (18, 55)]
BAND_END = [(230, 17), (289, 17), (289, 45), (202, 45)]


class Sheet:
    def __init__(self, width, height, scale, pad=0):
        self.k = scale * SMOOTH
        self.pad = pad
        self.scale = scale
        self.image = Image.new("RGBA", (round((width + 2 * pad) * self.k), round((height + 2 * pad) * self.k)))
        self.draw = ImageDraw.Draw(self.image)

    def at(self, points):
        return [((x + self.pad) * self.k, (y + self.pad) * self.k) for x, y in points]

    def fill(self, points, color):
        self.draw.polygon(self.at(points), fill=color)

    def box(self, x0, y0, x1, y1, color):
        self.fill([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], color)

    def line(self, points, width, color, closed=False):
        points = list(points) + ([points[0], points[1]] if closed else [])
        self.draw.line(self.at(points), fill=color, width=round(width * self.k), joint="curve")

    def mask(self, points):
        mask = Image.new("L", self.image.size)
        ImageDraw.Draw(mask).polygon(self.at(points), fill=255)
        return mask

    def paste(self, other, mask):
        self.image.paste(other, (0, 0), ImageChops.multiply(mask, other.getchannel("A")))
        self.draw = ImageDraw.Draw(self.image)

    def done(self):
        return self.image.resize([n // SMOOTH for n in self.image.size], Image.LANCZOS)


def stripes(like: Sheet, one, other, step, slope=1):
    """빗금."""
    sheet = Sheet(CARD_W, CARD_H, like.scale, PAD)
    for i, x in enumerate(range(-600, 900, step)):
        sheet.fill([(x, -20), (x + step, -20), (x + step - 460 * slope, 440), (x - 460 * slope, 440)],
                   one if i % 2 else other)
    return sheet.image


def frame(tier: str) -> Image.Image:
    s = Sheet(CARD_W, CARD_H, 2, PAD)
    top, low, edge, tab, cell = {
        "silver": (SILVER, SLATE, STEEL, STEEL, None),
        "gold": (INK, INK, INK, GRAPHITE, GRAPHITE),
        "prism": (WHITE, WHITE, WHITE, INK, None),
    }[tier]
    s.fill(OUTER, low)
    s.fill([(0, 30), (30, 0), (306, 0), (306, SPLIT), (0, SPLIT)], top)
    if tier == "prism":
        rim = s.mask([(3, 31), (31, 3), (303, 3), (303, SPLIT), (3, SPLIT)])
        rim = ImageChops.subtract(rim, s.mask([(16, 39), (39, 15), (291, 15), (291, SPLIT + 1), (16, SPLIT + 1)]))
        s.paste(stripes(s, RED, INK, 33), rim)
    s.line(OUTER, 3, edge, closed=True)

    line = {"silver": STEEL, "gold": GRAPHITE, "prism": INK}[tier]
    s.line(INNER, 2, line, closed=True)
    if tier == "gold":
        s.line([(18, SPLIT), (18, 40)], 2.4, YELLOW)
        s.line([(289, SPLIT), (289, 17)], 2.4, YELLOW)

    if tier == "prism":
        # 붉은 띠는 안쪽 틀에서 조금 떨어뜨린다.
        s.fill([(25, 41), (45, 21), (208, 21), (178, 55), (25, 55)], RED)
        ends = s.mask([(228, 19), (287, 19), (287, 45), (202, 45)])
        s.paste(stripes(s, INK, WHITE, 16), ends)
    else:
        color = STEEL if tier == "silver" else YELLOW
        s.fill(BAND, color)
        s.fill(BAND_END, color)

    # 그림 칸 아래의 걸쇠
    s.line([(18, SPLIT), (289, SPLIT)], 2, line)
    s.fill([(18, SPLIT), (98, SPLIT), (88, SPLIT + 9), (18, SPLIT + 9)], tab)
    s.fill([(210, SPLIT), (289, SPLIT), (289, SPLIT + 9), (220, SPLIT + 9)], tab)
    # 제목 밑줄
    s.box(30, 296, 277, 297.5, line if tier != "gold" else "#55545A")
    # 아래 칸
    if cell:
        s.box(18, 378, 83, 416, cell)
    s.fill([(214, 378), (225, 368), (289, 368), (289, 378)], tab)
    s.line([(18, 378), (289, 378)], 2, line)
    s.fill([(18, 378), (81, 378), (72, 387), (18, 387)], tab)
    s.line([(83, 378), (83, 416)], 2, line)

    card = s.done()
    shadow = Image.new("RGBA", card.size, (8, 8, 10, 0))
    shadow.putalpha(card.getchannel("A").filter(ImageFilter.GaussianBlur(11)).point(lambda a: a * 0.55))
    shadow = ImageChops.offset(shadow, 0, 8)
    return Image.alpha_composite(shadow, card)


def award(tier: str) -> Image.Image:
    """결과 화면의 카드. 위쪽 띠만 있고 안은 비어 있다."""
    s = Sheet(CARD_W, CARD_H, 2)
    color, line = {"gold": (YELLOW, YELLOW), "silver": (STEEL, STEEL)}[tier]
    s.fill(OUTER, INK)
    s.line(OUTER, 3, GRAPHITE, closed=True)
    s.line(INNER, 2, line, closed=True)
    s.fill(BAND, color)
    s.fill(BAND_END, color)
    s.box(36, 142, 271, 143.5, GRAPHITE)
    return s.done()


def shade() -> Image.Image:
    """고르지 않은 카드에 덮는 카드 모양."""
    s = Sheet(CARD_W, CARD_H, 2)
    s.fill(OUTER, "#FFFFFF")
    return s.done()


def plate(width, height, cut, line=0.0) -> Image.Image:
    """왼쪽 위와 오른쪽 아래를 깎은 판. line이 있으면 테두리만. 색은 모드가 입힌다."""
    s = Sheet(width, height, 2)
    e = line / 2
    shape = [(e, cut), (cut, e), (width - e, e), (width - e, height - cut), (width - cut, height - e), (e, height - e)]
    if line:
        s.line(shape, line, "#FFFFFF", closed=True)
    else:
        s.fill(shape, "#FFFFFF")
    return s.done()


def band() -> Image.Image:
    """대기실 팀 칸의 머리띠."""
    s = Sheet(400, 44, 2)
    s.fill([(0, 26), (26, 0), (262, 0), (218, 44), (0, 44)], "#FFFFFF")
    s.fill([(276, 0), (400, 0), (400, 26), (250, 26)], "#FFFFFF")
    return s.done()


def slash() -> Image.Image:
    """막대를 이루는 비스듬한 칸."""
    s = Sheet(24, 10, 4)
    s.fill([(6, 0), (24, 0), (18, 10), (0, 10)], "#FFFFFF")
    return s.done()


# 화면이 쓰는 판의 크기와 깎은 폭
PLATES = [(424, 372, 30), (196, 50, 13), (162, 50, 13), (268, 50, 13), (188, 48, 12), (30, 24, 6)]


def corner() -> Image.Image:
    """왼쪽 위 모서리 장식. 나머지 셋은 뒤집어 쓴다. 가로 332, 세로 24."""
    s = Sheet(332, 24, 2)
    s.line([(1, 21), (1, 1), (20, 1)], 1.6, "#FFFFFFB0")
    s.fill([(32, 0), (132, 0), (122, 11), (32, 11)], "#FFFFFF90")
    s.fill([(140, 0), (149, 0), (139, 11), (130, 11)], "#FFFFFF90")
    s.box(149, 0, 325, 1.4, "#FFFFFF90")
    return s.done()


# ── 선화. 200×170 좌표.

class Icon:
    def __init__(self):
        self.k = 2 * SMOOTH
        self.mask = Image.new("L", (200 * self.k, 170 * self.k))
        self.draw = ImageDraw.Draw(self.mask)
        self.move = (0, 0, 0, 1, False)

    def place(self, x=0, y=0, angle=0, scale=1.0, flip=False):
        """이후의 좌표를 (x, y)로 옮기고 돌린다."""
        self.move = (x, y, math.radians(angle), scale, flip)
        return self

    def at(self, points):
        x0, y0, a, scale, flip = self.move
        out = []
        for x, y in points:
            x = -x if flip else x
            out.append(((x0 + (x * math.cos(a) - y * math.sin(a)) * scale) * self.k,
                        (y0 + (x * math.sin(a) + y * math.cos(a)) * scale) * self.k))
        return out

    def poly(self, *points, cut=False):
        self.draw.polygon(self.at(points), fill=0 if cut else 255)
        return self

    def line(self, width, *points, cut=False):
        """꺾인 자리를 뾰족하게 잇는 굵은 선."""
        points = [p for i, p in enumerate(points) if i == 0 or p != points[i - 1]]
        half = width / 2
        left, right = [], []
        for i, (x, y) in enumerate(points):
            before = unit(points[i - 1], points[i]) if i else None
            after = unit(points[i], points[i + 1]) if i + 1 < len(points) else None
            before, after = before or after, after or before
            nx, ny = -(before[1] + after[1]), before[0] + after[0]
            size = math.hypot(nx, ny) or 1
            nx, ny = nx / size, ny / size
            reach = min(half / max(0.2, nx * -before[1] + ny * before[0]), width * 1.6)
            left.append((x + nx * reach, y + ny * reach))
            right.append((x - nx * reach, y - ny * reach))
        for i in range(len(points) - 1):
            self.poly(left[i], left[i + 1], right[i + 1], right[i], cut=cut)
        return self

    def arc(self, width, x, y, r, start, end, cut=False, steps=40):
        pts = [(x + r * math.cos(math.radians(start + (end - start) * i / steps)),
                y + r * math.sin(math.radians(start + (end - start) * i / steps))) for i in range(steps + 1)]
        return self.line(width, *pts, cut=cut)

    def disc(self, x, y, r, cut=False, sides=48, turn=0):
        return self.poly(*[(x + r * math.cos(math.radians(turn + 360 * i / sides)),
                            y + r * math.sin(math.radians(turn + 360 * i / sides))) for i in range(sides)], cut=cut)

    def arrow(self, width, *points, head=2.6):
        """끝에 화살촉이 달린 선."""
        d = unit(points[-2], points[-1])
        tip, size = points[-1], width * head
        neck = (tip[0] - d[0] * size, tip[1] - d[1] * size)
        self.line(width, *points[:-1], (neck[0] + d[0], neck[1] + d[1]))
        wing = size * 0.72
        return self.poly(tip, (neck[0] - d[1] * wing - d[0] * 3, neck[1] + d[0] * wing - d[1] * 3),
                         neck, (neck[0] + d[1] * wing - d[0] * 3, neck[1] - d[0] * wing - d[1] * 3))

    def burst(self, x, y, r, inner=0.42, spikes=8, turn=-12, cut=False):
        jag = [1, 0.72, 0.95, 0.66, 1, 0.78, 0.9, 0.7, 1, 0.75]
        pts = []
        for i in range(spikes * 2):
            size = r * (jag[i // 2 % len(jag)] if i % 2 == 0 else inner)
            a = math.radians(turn + 180 * i / spikes)
            pts.append((x + size * math.cos(a), y + size * math.sin(a)))
        return self.poly(*pts, cut=cut)

    def bullet(self, x, y, angle=0, scale=1.0):
        """오른쪽을 보는 탄. 길이 60, 굵기 22."""
        keep = self.move
        self.place(x, y, angle, scale)
        self.poly((8, -11), (18, -10), (26, -6), (31, 0), (26, 6), (18, 10), (8, 11))
        self.poly((-22, -11), (4, -11), (4, 11), (-22, 11))
        self.poly((-31, -10), (-26, -10), (-26, 10), (-31, 10))
        self.poly((-17, -7), (-1, -7), (-1, -2), (-17, -2), cut=True)
        self.poly((13, -6), (19, -5), (23, -2), (13, -2), cut=True)
        self.move = keep
        return self

    def person(self, x, y, scale=1.0, pose="stand", cut=False, flip=False, grow=0):
        """각진 사람. (x, y)는 발밑 가운데이고 키는 100."""
        keep = self.move
        self.place(x, y, 0, scale, flip)
        w = 13 + grow
        head, body, limbs = {
            "stand": ((0, -88), ((0, -72), (0, -42)),
                      [((-13, -70), (-19, -52), (-17, -36)), ((13, -70), (19, -52), (17, -36)),
                       ((-6, -42), (-8, -20), (-9, 0)), ((6, -42), (8, -20), (9, 0))]),
            "jump": ((6, -92), ((4, -76), (-2, -48)),
                     [((-8, -74), (-26, -84), (-32, -102)), ((14, -74), (32, -78), (40, -96)),
                      ((-6, -48), (-26, -36), (-22, -14)), ((4, -48), (20, -34), (10, -14))]),
            "run": ((24, -84), ((16, -70), (0, -44)),
                    [((8, -70), (-14, -66), (-24, -48)), ((22, -66), (30, -48), (46, -54)),
                     ((-2, -44), (-20, -28), (-44, -30)), ((4, -44), (24, -30), (14, -4))]),
            "float": ((-2, -90), ((0, -74), (4, -46)),
                      [((-12, -72), (-32, -66), (-44, -76)), ((12, -72), (32, -72), (42, -88)),
                       ((0, -46), (-14, -26), (-30, -20)), ((8, -46), (16, -22), (6, -2))]),
        }[pose]
        r = 11 + grow / 2
        self.poly(*[(head[0] + dx * r, head[1] + dy * r) for dx, dy in
                    ((-0.55, -1), (0.55, -1), (1, -0.4), (0.9, 0.6), (0.4, 1), (-0.4, 1), (-0.9, 0.6), (-1, -0.4))],
                  cut=cut)
        (ax, ay), (bx, by) = body
        g = grow / 2
        self.poly((ax - 17 - g, ay - g), (ax + 17 + g, ay - g), (bx + 12 + g, by + 4 + g), (bx - 12 - g, by + 4 + g),
                  cut=cut)
        for limb in limbs:
            self.line(w - 3, *limb, cut=cut)
        self.move = keep
        return self

    def done(self):
        alpha = self.mask.resize((400, 340), Image.LANCZOS)
        image = Image.new("RGBA", alpha.size, (255, 255, 255, 0))
        image.putalpha(alpha)
        return image


def unit(a, b):
    d = math.hypot(b[0] - a[0], b[1] - a[1]) or 1
    return (b[0] - a[0]) / d, (b[1] - a[1]) / d


def ricochet(i):
    i.line(7, (22, 157), (156, 157))
    i.line(8, (142, 100), (90, 148), (28, 100), (92, 66), (58, 48))
    i.arrow(7, (60, 49), (26, 31))
    i.bullet(166, 76, -43, 1.05)
    i.burst(122, 46, 30, inner=0.4, spikes=7, turn=-60).burst(122, 46, 13, spikes=7, turn=-60, cut=True)
    i.poly((22, 132), (66, 146), (48, 150)).poly((126, 132), (146, 112), (142, 136))


def magazine(i, x, y, angle=0, scale=1.0, rounds=0):
    """곡선 탄창. 위쪽이 열려 있다."""
    i.place(x, y, angle, scale)
    i.poly((-24, -44), (24, -44), (26, -4), (34, 44), (-14, 52), (-22, 4))
    i.poly((-16, -36), (16, -36), (18, -2), (24, 36), (-8, 42), (-14, 4), cut=True)
    for n in range(rounds):
        yy = 30 - n * 17
        dx = 6 - n * 2
        i.poly((-12 + dx, yy - 5), (6 + dx, yy - 5), (13 + dx, yy), (6 + dx, yy + 5), (-12 + dx, yy + 5))
    i.place()


def last_round(i):
    magazine(i, 62, 108, -4, 1.1, 1)
    i.bullet(112, 66, -45, 1.05)
    i.burst(156, 36, 40, inner=0.42, spikes=7, turn=-45).burst(156, 36, 18, inner=0.45, spikes=7, turn=-45, cut=True)
    i.poly((102, 112), (122, 96), (118, 122)).poly((70, 28), (92, 44), (76, 48))


def slow_round(i):
    i.arc(9, 134, 84, 50, 0, 360)
    i.line(8, (134, 52), (134, 84), (158, 100)).disc(134, 84, 8)
    i.poly((0, 58), (118, 58), (118, 110), (0, 110), cut=True)
    i.bullet(76, 84, 0, 1.35)
    for n in range(3):
        i.poly((2 + n * 10, 66 + n * 3), (6 + n * 10, 66 + n * 3), (6 + n * 10, 102 - n * 3), (2 + n * 10, 102 - n * 3))


def twin_shot(i):
    for y in (54, 112):
        i.bullet(122, y, 0, 1.75)
        i.line(6, (14, y - 9), (58, y - 9)).line(6, (30, y + 9), (58, y + 9))


def pierce(i):
    i.poly((86, 14), (128, 14), (128, 60), (116, 72), (122, 84), (112, 96), (128, 110), (128, 156), (86, 156),
           (86, 112), (98, 98), (90, 84), (100, 70), (86, 58))
    for y in (34, 134):
        i.line(4, (84, y), (130, y), cut=True)
    i.line(4, (106, 12), (106, 34), cut=True).line(4, (106, 134), (106, 158), cut=True)
    i.poly((134, 60), (152, 42), (146, 66)).poly((134, 108), (154, 126), (146, 102))
    i.bullet(162, 84, 0, 1.15)
    i.line(7, (12, 84), (78, 84)).line(4, (30, 70), (72, 74)).line(4, (30, 98), (72, 94))


def explosive(i):
    i.burst(116, 78, 74, inner=0.5, spikes=9, turn=-8)
    i.burst(116, 78, 48, inner=0.55, spikes=9, turn=6, cut=True)
    i.bullet(100, 94, -40, 1.35)
    i.poly((24, 150), (52, 118), (58, 126)).poly((44, 160), (66, 134), (70, 142))


def bolt(i, a, b, width=10, bend=16):
    dx, dy = unit(a, b)
    at = lambda t, s: (a[0] + (b[0] - a[0]) * t - dy * s, a[1] + (b[1] - a[1]) * t + dx * s)
    i.poly(a, at(0.55, bend), at(0.5, bend * 0.2), b, at(0.45, -bend), at(0.5, -bend * 0.2))


def chain(i):
    bolt(i, (48, 98), (82, 54))
    bolt(i, (110, 54), (142, 90))
    for x, y in ((36, 114), (96, 38), (154, 106)):
        i.disc(x, y, 21, sides=6, turn=30).disc(x, y, 13, sides=6, turn=30, cut=True).disc(x, y, 7, sides=6, turn=30)
    for a in range(-30, 150, 30):
        i.place(154, 106, a).poly((25, -4), (25, 4), (40, 0))
    i.place()


def gravity_round(i):
    i.person(104, 118, 1.0, "float")
    for x, top in ((34, 60), (172, 44)):
        i.arrow(8, (x, 130), (x, top))
    i.line(7, (24, 156), (84, 156)).line(7, (124, 156), (184, 156))
    i.poly((92, 134), (104, 122), (116, 134), (116, 142), (104, 130), (92, 142))


def homing(i):
    i.arc(7, 136, 70, 42, 0, 360)
    for a in range(4):
        i.place(136, 70, a * 90).line(7, (30, 0), (57, 0))
    i.place()
    i.disc(136, 70, 9)
    i.arc(18, 92, 162, 80, 180, 262, cut=True)
    i.arc(7, 92, 162, 80, 180, 256)
    i.poly((64, 62), (128, 50), (134, 92), (70, 104), cut=True)
    i.bullet(98, 80, -7, 1.0)


def rifle(i, x, y, angle=0, scale=1.0):
    i.place(x, y, angle, scale)
    i.poly((-88, -10), (-52, -12), (-46, -16), (18, -16), (24, -12), (24, 6), (-40, 6), (-60, 4), (-88, 16))
    i.poly((24, -10), (56, -10), (56, 0), (24, 0)).poly((56, -8), (90, -8), (90, -3), (56, -3))
    i.poly((-12, 6), (6, 6), (16, 36), (0, 40)).poly((-40, 6), (-26, 6), (-34, 30), (-48, 30))
    i.poly((-30, -24), (0, -24), (4, -16), (-34, -16))
    i.line(3, (-40, -7), (16, -7), cut=True).line(3, (30, -5), (52, -5), cut=True)
    i.place()


def recoil_master(i):
    rifle(i, 92, 78, 0, 0.9)
    i.line(4, (178, 74), (196, 74))
    i.arrow(8, (142, 18), (142, 58)).arrow(8, (112, 18), (112, 50))
    i.line(7, (24, 144), (176, 144))
    i.poly((48, 144), (66, 118), (84, 144)).poly((60, 138), (66, 129), (72, 138), cut=True)


def double_jump(i):
    i.person(92, 114, 0.95, "jump")
    for n, y in enumerate((126, 144)):
        w = 34 + n * 14
        i.poly((92 - w, y + 14), (92, y), (92 + w, y + 14), (92 + w, y + 22), (92, y + 9), (92 - w, y + 22))
    i.arrow(8, (168, 96), (168, 26)).arrow(8, (148, 80), (148, 44))


def dash(i):
    i.person(126, 148, 1.25, "run")
    for y, a, b in ((46, 34, 100), (70, 10, 88), (94, 26, 92), (130, 8, 62)):
        i.poly((a, y), (b, y - 4), (b, y + 4))


def barricade(i):
    i.poly((34, 24), (66, 42), (134, 56), (168, 50), (172, 60), (172, 122), (164, 152), (118, 158), (56, 142),
           (36, 118), (32, 78))
    i.poly((40, 38), (60, 48), (60, 82), (42, 98), (38, 76), cut=True)
    i.poly((40, 36), (60, 80), (60, 48))
    i.poly((126, 62), (164, 58), (165, 118), (128, 96), cut=True)
    i.poly((126, 62), (160, 60), (126, 96))
    i.line(5, (30, 34), (62, 50), (130, 64), (170, 58), cut=True)
    i.poly((44, 104), (58, 90), (58, 134), cut=True).poly((63, 90), (82, 124), (63, 134), cut=True)
    i.poly((122, 108), (122, 152), (96, 126), cut=True).poly((127, 108), (158, 130), (156, 148), (127, 152), cut=True)
    i.line(4, (63, 84), (84, 122), (100, 124), (124, 98), cut=True)


def low_gravity(i):
    i.arc(6, 58, 112, 42, 0, 360)
    i.disc(58, 112, 40).disc(44, 98, 33, cut=True)
    for x, y, r in ((70, 128, 6), (84, 106, 4), (56, 138, 4)):
        i.disc(x, y, r, cut=True)
    i.person(144, 98, 0.82, "float")
    for x, y in ((112, 134), (120, 118), (132, 106)):
        i.disc(x, y, 3.4)
    i.line(6, (118, 156), (190, 156)).arrow(6, (178, 132), (178, 92))


def jump_pad(i):
    i.poly((40, 118), (160, 118), (174, 134), (26, 134)).poly((52, 123), (148, 123), (153, 129), (47, 129), cut=True)
    i.line(7, (62, 134), (80, 142), (62, 150)).line(7, (138, 134), (120, 142), (138, 150))
    i.line(7, (34, 156), (166, 156))
    i.arrow(15, (100, 108), (100, 14), head=2.4)
    i.line(6, (60, 106), (60, 62)).line(6, (140, 106), (140, 62))


def wall_kick(i):
    i.poly((12, 8), (46, 8), (46, 162), (12, 162))
    for n, y in enumerate((38, 70, 102, 134)):
        i.line(4, (10, y), (48, y), cut=True)
        x = 24 if n % 2 else 34
        i.line(4, (x, y), (x, y + 32), cut=True)
    i.person(112, 116, 1.0, "jump")
    i.poly((52, 88), (72, 80), (62, 96)).poly((52, 116), (70, 114), (56, 126))
    i.arrow(8, (64, 158), (150, 146), (172, 96))


def revive_flag(i):
    i.poly((50, 10), (60, 10), (60, 150), (50, 150)).poly((55, 2), (62, 10), (48, 10))
    i.poly((60, 18), (108, 24), (164, 14), (150, 52), (164, 90), (108, 96), (60, 90))
    i.poly((98, 34), (114, 34), (114, 49), (129, 49), (129, 65), (114, 65), (114, 80), (98, 80), (98, 65), (83, 65),
           (83, 49), (98, 49), cut=True)
    i.poly((24, 150), (92, 150), (104, 162), (12, 162))
    i.arrow(7, (134, 158), (134, 108)).arrow(7, (160, 158), (160, 118))


def small(i):
    i.person(62, 152, 1.4, "stand").person(62, 150, 1.36, "stand", cut=True, grow=-6)
    i.person(148, 152, 0.62, "stand")
    i.arrow(7, (100, 46), (134, 74)).line(6, (20, 160), (180, 160))
    i.line(5, (170, 88), (182, 88)).line(5, (170, 152), (182, 152)).line(5, (176, 88), (176, 152))


def glass_cannon(i):
    i.place(92, 84, -20)
    i.poly((-62, -26), (-40, -34), (70, -24), (76, -30), (90, -30), (90, 30), (76, 30), (70, 24), (-40, 34),
           (-62, 26), (-74, 0))
    i.poly((-52, -18), (-36, -25), (62, -16), (62, 16), (-36, 25), (-52, 18), (-60, 0), cut=True)
    i.line(5, (6, -26), (-6, -8), (12, 2), (-4, 14), (8, 28)).line(4, (-6, -8), (-30, -14)).line(4, (12, 2), (36, 8))
    i.line(4, (36, 8), (44, -14)).line(4, (-4, 14), (-26, 12))
    i.place()
    i.disc(76, 126, 30).disc(76, 126, 19, cut=True).disc(76, 126, 7)
    i.line(5, (76, 100), (76, 152)).line(5, (50, 126), (102, 126))
    i.poly((158, 104), (174, 112), (160, 120)).poly((142, 122), (150, 142), (134, 136)).poly((170, 134), (180, 146), (164, 150))


def vampire(i):
    i.poly((24, 20), (176, 20), (164, 52), (150, 46), (138, 84), (122, 48), (78, 48), (62, 84), (50, 46), (36, 52))
    i.line(4, (44, 33), (156, 33), cut=True)
    i.poly((100, 66), (124, 108), (128, 128), (118, 148), (100, 156), (82, 148), (72, 128), (76, 108))
    i.poly((95, 108), (105, 108), (105, 120), (117, 120), (117, 130), (105, 130), (105, 142), (95, 142), (95, 130),
           (83, 130), (83, 120), (95, 120), cut=True)


def avenger(i):
    i.poly((20, 152), (20, 82), (34, 62), (66, 62), (80, 82), (80, 152)).poly((10, 152), (90, 152), (90, 162), (10, 162))
    i.poly((45, 78), (55, 78), (55, 92), (68, 92), (68, 102), (55, 102), (55, 130), (45, 130), (45, 102), (32, 102),
           (32, 92), (45, 92), cut=True)
    i.person(138, 162, 1.15, "stand")
    i.line(11, (152, 82), (174, 68), (172, 48))
    i.poly((156, 32), (190, 32), (190, 42), (180, 42), (180, 56), (168, 56), (168, 42), (156, 42))
    i.poly((150, 36), (134, 28), (136, 40))
    i.poly((102, 42), (118, 24), (116, 40), (130, 34), (110, 60), (112, 46))


def canister(i, x, y, angle):
    i.place(x, y, angle)
    i.poly((-20, -30), (20, -30), (20, 40), (-20, 40)).line(5, (-22, -14), (22, -14), cut=True)
    i.line(5, (-22, 24), (22, 24), cut=True).poly((-10, -42), (10, -42), (10, -34), (-10, -34))
    i.line(6, (8, -42), (26, -36), (30, -8)).arc(4, -20, -44, 8, 0, 360)
    i.place()


def smoke(i):
    puffs = ((96, 62, 30), (132, 44, 32), (164, 72, 26), (126, 82, 30), (74, 38, 20), (158, 112, 20), (120, 118, 16))
    for x, y, r in puffs:
        i.disc(x, y, r, sides=12, turn=15)
    for x, y, r in puffs[:4]:
        i.arc(5, x, y, r - 9, 150, 300, cut=True)
    i.place(52, 122, -24).poly((-28, -50), (28, -50), (28, 48), (-28, 48), cut=True).place()
    canister(i, 52, 122, -24)


def flashbang(i):
    i.burst(122, 64, 70, inner=0.36, spikes=10, turn=-90)
    i.disc(122, 64, 13, sides=8, cut=True)
    i.place(56, 118, -24).poly((-26, -48), (34, -48), (34, 46), (-26, 46), cut=True).place()
    canister(i, 56, 118, -24)


def decoy(i):
    i.person(140, 150, 1.25, "stand").person(140, 149, 1.22, "stand", cut=True, grow=-5)
    for y in range(20, 160, 14):
        i.poly((96, y), (190, y), (190, y + 4), (96, y + 4), cut=True)
    i.person(66, 150, 1.25, "stand", cut=True, grow=9).person(66, 150, 1.25, "stand")
    i.line(6, (22, 160), (110, 160)).line(4, (120, 160), (134, 160)).line(4, (144, 160), (158, 160))


def radar(i):
    for r in (72, 48, 24):
        i.arc(6, 100, 86, r, 0, 360)
    i.poly((100, 86), (100, 10), (128, 14), (152, 28)).line(5, (100, 86), (152, 28))
    i.line(4, (24, 86), (176, 86)).line(4, (100, 100), (100, 160))
    for x, y, r in ((62, 58, 8), (136, 112, 8), (74, 122, 6)):
        i.disc(x, y, r + 5, cut=True).disc(x, y, r)


def camouflage(i):
    i.person(100, 154, 1.42, "stand")
    for n, y in enumerate(range(10, 160, 17)):
        i.poly((102, y), (160, y - 10), (160, y + 1), (102, y + 11), cut=True)
    for a, b, y in ((146, 178, 44), (152, 188, 78), (142, 174, 112)):
        i.line(5, (a, y), (b, y - 6))
    i.line(6, (44, 162), (100, 162)).line(4, (112, 162), (124, 162)).line(4, (136, 162), (148, 162))


def dice(i):
    top, left, right = (100, 12), (32, 48), (168, 48)
    i.poly(top, right, (168, 122), (100, 160), (32, 122), left)
    i.line(6, left, (100, 86), right, cut=True).line(6, (100, 86), (100, 164), cut=True)
    for x, y in ((100, 49), (70, 49), (130, 49)):
        i.place(x, y).poly((-11, 0), (0, -6), (11, 0), (0, 6), cut=True)
    for x, y in ((50, 78), (82, 128)):
        i.place(x, y).poly((-7, -11), (7, -4), (7, 11), (-7, 4), cut=True)
    for x, y in ((150, 76), (134, 104), (118, 134)):
        i.place(x, y).poly((-7, -4), (7, -11), (7, 4), (-7, 11), cut=True)
    i.place()


def mirror(i):
    i.poly((92, 14), (164, 30), (164, 90), (148, 128), (92, 158), (84, 150), (84, 22))
    i.poly((96, 27), (152, 40), (152, 88), (138, 120), (96, 143), cut=True)
    i.poly((104, 60), (140, 46), (140, 58), (104, 74)).poly((104, 86), (140, 72), (140, 78), (104, 94))
    i.line(7, (12, 120), (70, 84)).arrow(7, (70, 84), (18, 40))
    i.burst(76, 82, 18, spikes=7).disc(76, 82, 5, cut=True)


def fast_reload(i):
    magazine(i, 98, 88, 0, 0.92, 4)
    i.arc(8, 100, 86, 72, 160, 252).arc(8, 100, 86, 72, -20, 72)
    i.poly((92, 6), (70, 4), (74, 30)).poly((108, 166), (130, 168), (126, 142))
    i.line(4, (150, 14), (164, 28)).line(4, (36, 144), (50, 158))


def reaper(i):
    i.line(9, (52, 160), (84, 96), (128, 16))
    i.poly((136, 8), (96, 6), (52, 22), (22, 54), (12, 88), (40, 60), (74, 44), (120, 42))
    i.line(4, (36, 58), (70, 34), (116, 28), cut=True)
    i.line(7, (76, 98), (98, 108))
    i.place(142, 118).poly((-26, -22), (-14, -34), (14, -34), (26, -22), (26, 2), (15, 14), (15, 28), (-15, 28),
                           (-15, 14), (-26, 2))
    i.poly((-18, -14), (-5, -10), (-7, 2), (-18, 1), cut=True).poly((18, -14), (5, -10), (7, 2), (18, 1), cut=True)
    i.poly((0, 5), (4, 12), (-4, 12), cut=True).line(3, (-5, 18), (-5, 30), cut=True).line(3, (5, 18), (5, 30), cut=True)
    i.place()


def fun_god(i):
    i.place(80, 92, -20, 0.92)
    i.poly((-66, -20), (-52, -28), (-38, -28), (-36, -22), (34, -22), (38, -30), (48, -30), (50, -22), (62, -22),
           (62, 16), (18, 16), (12, 30), (-16, 30), (-20, 18), (-60, 18), (-66, 8), (-74, 4), (-74, -10), (-66, -12))
    i.poly((-52, 18), (-22, 18), (-30, 66), (-38, 74), (-66, 74), (-64, 60))
    i.poly((-44, 26), (-32, 26), (-39, 60), (-54, 60), cut=True)
    i.poly((-12, 18), (8, 18), (5, 24), (-8, 24), cut=True)
    i.poly((-20, -14), (28, -14), (28, -8), (4, -4), (-20, -4), cut=True)
    for x in (-54, -45, -36):
        i.poly((x, -12), (x + 5, -12), (x + 2, 2), (x - 3, 2), cut=True)
    i.poly((22, 22), (56, 22), (52, 34), (22, 34)).poly((67, -16), (74, -16), (74, 10), (67, 10))
    i.place()
    i.burst(162, 50, 38, inner=0.4, spikes=7, turn=-58)
    i.burst(158, 52, 17, inner=0.45, spikes=7, turn=-58, cut=True)


ICONS = [ricochet, last_round, slow_round, twin_shot, pierce, explosive, chain, gravity_round, homing, recoil_master,
         double_jump, dash, barricade, low_gravity, jump_pad, wall_kick, revive_flag, small, glass_cannon, vampire,
         avenger, smoke, flashbang, decoy, radar, camouflage, dice, mirror, fast_reload, reaper, fun_god]


def main() -> None:
    images = {}
    for make in ICONS:
        icon = Icon()
        make(icon)
        name = make.__name__.replace("_", "-")
        images[name] = icon.done()
        save(images[name], name)
    for tier in ("silver", "gold", "prism"):
        save(frame(tier), f"frame-{tier}")
    save(corner(), "corner")
    save(shade(), "shade")
    save(award("gold"), "award-gold")
    save(award("silver"), "award-silver")
    save(band(), "band")
    save(slash(), "slash")
    for width, height, cut in PLATES:
        save(plate(width, height, cut), f"plate-{width}x{height}")
        save(plate(width, height, cut, 2), f"line-{width}x{height}")
    print(f"선화 {len(images)}장, 틀 3장 → {OUT}")
    if len(sys.argv) > 1:
        sheet = Image.new("RGB", (8 * 250, 4 * 230), SILVER)
        for n, (name, image) in enumerate(images.items()):
            image = image.resize((240, 204), Image.LANCZOS)
            sheet.paste(Image.new("RGB", image.size, SLATE), (n % 8 * 250 + 5, n // 8 * 230 + 5), image)
            ImageDraw.Draw(sheet).text((n % 8 * 250 + 8, n // 8 * 230 + 212), name, fill=SLATE)
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()

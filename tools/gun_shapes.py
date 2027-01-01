"""시안 그림의 좌표를 그대로 받아 총 모델의 상자로 바꾼다.

옆모습 윤곽을 그림의 점(px)으로 적으면 상자 몇 개로 나누어 채운다. 색은 재질마다 밝은·보통·어두운 세 단계뿐이고
윗면과 깎은 모서리는 밝은 색, 아랫면은 어두운 색을 쓴다. 노이즈나 무늬는 없다.
"""
from contextlib import contextmanager
from functools import lru_cache

import numpy as np
import shapely
from PIL import Image
from shapely import affinity
from shapely.geometry import Polygon, box

#            어두운 색, 보통, 밝은 색
MATERIALS = {
    "jet":      ("0F1115", "181B20", "343940"),
    "charcoal": ("1A1D22", "262A30", "4A5058"),
    "grey":     ("363B42", "4A5058", "6A7179"),
    "hole":     ("090A0C", "0B0C0F", "101216"),
    "white":    ("CFCFC8", "F4F4F0", "FFFFFF"),
    "yellow":   ("C4982A", "F6C426", "FFD95C"),
    "red":      ("A82A1E", "E43828", "F4604F"),
    "walnut":   ("261A13", "3A2A20", "5A4333"),
    "brass":    ("8F731B", "C9A227", "E3C358"),
    "tan":      ("99713B", "C99A5B", "DFB87F"),
    "brown":    ("4A3318", "6B4B26", "85612F"),
    "lime":     ("5FA84A", "8FE36B", "B4F09A"),
    "cyan":     ("2590A1", "35C4D8", "75DCE9"),
    "coral":    ("C24A3E", "FF6B5A", "FF978A"),
}
# 서로 다른 색의 면이 같은 자리에 겹치면 번쩍인다. 뒤에 적힌 색일수록 아주 조금 크게 만들어 늘 이기게 한다.
RANK = {name: 0.011 * i for i, name in enumerate((
    "charcoal", "walnut", "jet", "brown", "tan", "white", "brass", "grey", "hole", "cyan", "coral", "lime", "yellow", "red"))}
CELL = 4  # 색 한 칸의 크기. 칸 가운데만 써서 이웃 색이 번지지 않는다.
SHADES = {"down": 0, "up": 2, "north": 0, "south": 0}


def palette():
    """색표 한 장. 모든 총과 손이 같이 쓴다."""
    image = np.zeros((64, 64, 3), "uint8")
    for row, shades in enumerate(MATERIALS.values()):
        for column, color in enumerate(shades):
            image[row * CELL:(row + 1) * CELL, column * CELL:(column + 1) * CELL] = \
                [int(color[i:i + 2], 16) for i in (0, 2, 4)]
    return Image.fromarray(image)


def paint(material, shade):
    u, v = shade * CELL + 1, list(MATERIALS).index(material) * CELL + 1
    return {"uv": [t * 16 / 64 for t in (u, v, u + 2, v + 2)], "texture": "#parts"}


def faces(material, side=1):
    """옆면은 side 단계, 윗면은 밝게, 아랫면과 앞뒤는 어둡게."""
    return {face: paint(material, SHADES.get(face, side))
            for face in ("up", "down", "north", "south", "east", "west")}


def evenly(element):
    """게임의 명암을 끄고 색표의 색을 그대로 보인다. 입체감은 세 단계 색이 맡는다."""
    return {**element, "shade_direction_override": "up"}


def corners(element):
    """돌린 뒤의 꼭짓점."""
    lo, hi = element["from"], element["to"]
    points = np.array([[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])], float)
    if "rotation" in element:
        a = np.radians(element["rotation"]["angle"])
        c, s = np.cos(a), np.sin(a)
        origin = np.array(element["rotation"]["origin"])
        turn = (np.array([[1, 0, 0], [0, c, -s], [0, s, c]]) if element["rotation"]["axis"] == "x"
                else np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]]))
        points = (points - origin) @ turn.T + origin
    return points


def slanted(shape, a, b, reach):
    """비스듬한 변 ab를 한 변으로 하고 윤곽 안에 드는 직사각형. reach까지는 두꺼울수록 좋게 친다."""
    along = b - a
    length = np.hypot(*along)
    along = along / length
    inward = np.array([-along[1], along[0]])
    if not shape.buffer(0.01).contains(shapely.Point(*((a + b) / 2 + inward * 0.3))):
        inward = -inward
    deep = np.array([2, 3, 4.5, 6, 8, 11, 15, 20, 27, 36, 48])
    cuts = np.array([0, 0.06, 0.14, 0.24, 0.36, 0.5])
    t, u, v = (g.ravel() for g in np.meshgrid(deep, cuts, cuts))
    good = u + v < 0.95
    t, u, v = t[good], u[good], v[good]
    p, q = a + np.outer(u * length, along), b - np.outer(v * length, along)
    rings = np.stack([p, q, q + np.outer(t, inward), p + np.outer(t, inward), p], 1)
    fits = shapely.contains(shape.buffer(0.2, join_style="mitre"), shapely.polygons(rings))
    worth = np.where(fits, (1 - u - v) * np.minimum(t, reach) ** 0.5, 0)
    best = worth.argmax()
    if not worth[best]:
        return None
    center = rings[best][:4].mean(0)
    wide, tall, angle = (1 - u[best] - v[best]) * length, t[best], np.degrees(np.arctan2(along[1], along[0]))
    angle = (angle + 90) % 180 - 90
    if abs(angle) > 45:
        wide, tall, angle = tall, wide, angle - 90 * np.sign(angle)
    return (*center, wide, tall, angle)


@lru_cache(maxsize=None)
def cover(shape):
    """윤곽을 (가운데 x, y, 너비, 높이, 각도) 직사각형으로 나눈다. 같은 색끼리 겹치는 것은 괜찮다."""
    found = []
    for part in getattr(shape, "geoms", [shape]):
        if part.area < 0.5:
            continue
        rects = []
        for ring in (part.exterior, *part.interiors):
            points = np.array(ring.coords)
            for a, b in zip(points[:-1], points[1:]):
                if min(abs(b - a)) > 0.6 and np.hypot(*(b - a)) > 2.5:
                    # 변을 끝까지 덮는 얇은 것과 안쪽을 채우는 두꺼운 것
                    rects += {r for r in (slanted(part, a, b, 4), slanted(part, a, b, 60)) if r}
        shapes = [affinity.rotate(box(x - w / 2, y - h / 2, x + w / 2, y + h / 2), r) for x, y, w, h, r in rects]
        left = part.difference(shapely.union_all(shapes)) if shapes else part
        rects += upright(part, left)
        found += rects
    return found


def upright(shape, left):
    """남은 자리를 똑바른 직사각형으로 덮는다. 새로 덮는 넓이가 큰 것부터 고른다."""
    points = np.concatenate([shapely.get_coordinates(shape), shapely.get_coordinates(left),
                             shapely.get_coordinates(shapely.segmentize(shape, 14))])

    def lines(values):
        values = np.unique(np.round(values, 1))
        keep = [values[0]]
        for value in values[1:]:
            if value - keep[-1] > 0.9 or value == values[-1]:
                keep.append(value)
        return np.array(keep)

    xs, ys = lines(points[:, 0]), lines(points[:, 1])
    while len(xs) > 44:
        xs = np.concatenate([xs[:1], xs[1:-1:2], xs[-1:]])
    while len(ys) > 44:
        ys = np.concatenate([ys[:1], ys[1:-1:2], ys[-1:]])
    cells = shapely.box(xs[:-1, None], ys[None, :-1], xs[1:, None], ys[None, 1:])
    inside = shapely.contains(shape.buffer(0.25, join_style="mitre"), cells)
    worth = np.where(inside, shapely.area(shapely.intersection(cells, left)), 0)
    size = np.where(inside, shapely.area(cells), 0)
    whole = shapely.area(cells)

    def total(values):
        return np.pad(values.cumsum(0).cumsum(1), ((1, 0), (1, 0)))

    i0, i1 = np.triu_indices(len(xs), 1)
    j0, j1 = np.triu_indices(len(ys), 1)

    def spans(values):
        s = total(values)
        return s[i1][:, j1] - s[i0][:, j1] - s[i1][:, j0] + s[i0][:, j0]

    legal = spans(whole) - spans(size) < 1e-6
    found = []
    while len(found) < 24:
        gain = np.where(legal, spans(worth), 0)
        i, j = np.unravel_index(gain.argmax(), gain.shape)
        if gain[i, j] < max(1.5, 0.004 * shape.area):
            break
        x0, x1, y0, y1 = xs[i0[i]], xs[i1[i]], ys[j0[j]], ys[j1[j]]
        found.append(((x0 + x1) / 2, (y0 + y1) / 2, x1 - x0, y1 - y0, 0))
        worth[i0[i]:i1[i], j0[j]:j1[j]] = 0
    return found


class Gun:
    """시안 좌표계의 총. x는 총구 쪽, y는 아래로 갈수록 커진다. 두께(half)도 같은 px이다."""

    def __init__(self, scale, x, z, y):
        """그림의 x가 모델의 z에, 방아쇠 위(y)가 모델 높이 8.3에 놓인다."""
        self.scale = scale
        self.origin = x, z, y
        self.shift = (0, 0)
        self.elements = []
        self.parts = []
        self.hinge = None

    @contextmanager
    def at(self, dx, dy):
        """안에서 적는 좌표를 옮긴다. 같은 부품을 다른 줄의 총에 다시 쓸 때."""
        before = self.shift
        self.shift = before[0] + dx, before[1] + dy
        yield self
        self.shift = before

    def spot(self, x, y):
        """그림의 점을 모델의 (z, y)로."""
        px, pz, py = self.origin
        return pz - (x + self.shift[0] - px) * self.scale, 8.3 - (y + self.shift[1] - py) * self.scale

    def put(self, rect, half, material, shade, part, side=0.0):
        x, y, w, h, angle = rect
        z, up = self.spot(x, y)
        w, h, half, side = (t * self.scale for t in (w, h, half, side))
        w, h, half = w / 2 + RANK[material], h / 2 + RANK[material], half + RANK[material]
        lo, hi = [8 + side - half, up - h, z - w], [8 + side + half, up + h, z + w]
        if min(lo) < -16 or max(hi) > 32:
            raise ValueError(f"부품이 -16~32를 벗어남: {lo} {hi}")
        element = {"from": [round(t, 3) for t in lo], "to": [round(t, 3) for t in hi], "faces": faces(material, shade)}
        if angle:
            element["rotation"] = {"origin": [8, round(up, 3), round(z, 3)], "axis": "x", "angle": round(-angle, 2)}
        self.elements.append(element)
        self.parts.append(part)
        return element

    def outline(self, material, half, points, part="body", band=None, side=0.0, grow=0.0):
        """points("x,y x,y ...") 윤곽을 두께만큼 밀어낸다. 위아래로 band만큼 단을 깎는다."""
        shape = Polygon([tuple(map(float, p.split(","))) for p in points.split()])
        if not shape.is_valid:
            raise ValueError(f"윤곽이 스스로 겹친다: {points}")
        if grow:
            shape = shape.buffer(grow, join_style="mitre")
        x0, y0, x1, y1 = shape.bounds
        band = min(7, (y1 - y0) * 0.2) if band is None else band
        if not band:
            layers = [(shape, half, 1)]
        else:
            step = min(1.6, half * 0.14)
            upper = shape.intersection(affinity.translate(shape, 0, band))
            if grow:
                step = 0.25                                       # 덧댄 판은 밑의 몸통보다 늘 바깥에 있어야 한다
            layers = [(shape, half - 2 * step, 2), (upper, half - step, 0),
                      (upper.intersection(affinity.translate(shape, 0, -band)), half, 1)]
        for area, wide, shade in layers:
            for rect in cover(area):
                element = self.put(rect, wide, material, shade, part, side)
                if shade < 2 and band > 0:                        # 층 사이의 얇은 턱이 밝은 점선으로 보이지 않게
                    element["faces"]["up"] = paint(material, 1)

    def bar(self, material, half, x0, y0, x1, y1, part="body", cut=None, side=0.0):
        """긴 상자. cut만큼 네 모서리를 45도로 깎는다."""
        w, h = x1 - x0, y1 - y0
        x, y = (x0 + x1) / 2, (y0 + y1) / 2
        if cut is None:
            cut = min(h, half * 2) * 0.22 if min(h, half * 2) >= 11 and w >= 7 else 0
        if not cut:
            self.put((x, y, w, h, 0), half, material, 1, part, side)
            return
        self.put((x, y, w, h, 0), half - cut, material, 1, part, side)
        self.put((x, y, w, h - 2 * cut, 0), half, material, 1, part, side)
        thin = cut * 0.6
        for sign, face, shade in ((-1, "up", 2), (1, "down", 0)):
            for hand in (-1, 1):
                # 깎인 면의 가운데에 얇은 판을 놓고 앞뒤 축으로 45도 돌린다.
                element = self.put((x, y + sign * (h / 2 - cut / 2), w, 0, 0), cut * 0.7071, material, shade, part,
                                   hand * (half - cut / 2))
                # 판의 앞뒤 끝은 밑의 몸통과 같은 자리에 있으므로 색도 같아야 한다.
                element["faces"] = {**dict.fromkeys(element["faces"], paint(material, shade)),
                                    "north": paint(material, 0), "south": paint(material, 0)}
                cx, cy = (element["from"][0] + element["to"][0]) / 2, element["to" if face == "up" else "from"][1]
                element["from" if face == "up" else "to"][1] = round(cy - (1 if face == "up" else -1) * thin * self.scale, 3)
                element["rotation"] = {"origin": [round(cx, 3), cy, 8], "axis": "z",
                                       "angle": -hand * 45 if face == "up" else hand * 45}

    def flat(self, material, half, x0, y0, x1, y1, part="body", side=0.0):
        """색면 하나. 옆면에 얇게 덧댄다."""
        self.put(((x0 + x1) / 2, (y0 + y1) / 2, x1 - x0, y1 - y0, 0), half, material, 1, part, side)

    def slots(self, half, y0, y1, *spans, material="hole", part="body"):
        """옆면에 나란히 뚫린 구멍. spans는 x 구간들이다."""
        for x0, x1 in spans:
            self.flat(material, half, x0, y0, x1, y1, part)

    def teeth(self, material, half, x0, x1, y0, y1, step, wide):
        """레일 이. x0부터 step마다 하나."""
        x = x0
        while x + wide <= x1 + 0.1:
            self.flat(material, half, x, y0, x + wide, y1)
            x += step

    def bore(self, x, y, size):
        """총구 구멍. 앞면에 검은 네모로 보인다."""
        self.flat("hole", size, x - 1, y - size, x + 1, y + size)

    def pivot(self, x, y):
        """공이나 꺾이는 총열, 노리쇠가 도는 축."""
        self.hinge = self.spot(x, y)

    def aim(self, muzzle, rear, rail):
        """총구 (x, y), 눈을 대는 자리 x, 조준기를 뺀 총 윗면 y."""
        self.muzzle = self.spot(*muzzle)
        self.lens = self.spot(rear, 0)[0]
        self.rail = self.spot(0, rail)[1]
        return self

    def grips(self, right, left, half, hold):
        """오른손과 왼손이 닿는 점. hold가 cup이면 왼손이 아래에서 받치고 fist면 세운 손잡이를 쥔다."""
        self.right, self.left = self.spot(*right), self.spot(*left)
        self.half, self.hold = half * self.scale, hold
        return self

"""총에 붙는 세부. 도트 사이트와 레일, 조정간, 예비 탄을 만들고 각진 부품을 둥글게 깎는다."""
import copy

import numpy as np

# 총별 도트 사이트 (모양, 앞쪽 z, 놓이는 높이 y, 재질). 놓이는 높이보다 위에 있던 가늠자는 치운다.
SIGHTS = {
    "p9_standard": ("mini", 3.4, 11.6, "dark"), "p9_silent": ("mini", 3.4, 11.6, "olive"),
    "p9_revolver": ("mini", 2.4, 12.2, "steel"), "p9_burst": ("mini", 3.4, 11.6, "dark"),
    "p9_rapid": ("holo", 1.2, 12.0, "tan"),
    "s12_pump": ("mini", 7.4, 11.9, "dark"), "s12_double": ("ring", 6.4, 11.4, "brass"),
    "s12_slug": ("tube", 6.0, 12.4, "olive"), "s12_auto": ("holo", 4.4, 12.3, "dark"),
    "s12_wide": ("mini", 5.0, 12.3, "steel"),
    "m9_standard": ("tube", 2.6, 12.5, "dark"), "m9_rapid": ("mini", 4.6, 12.8, "dark"),
    "m9_silent": ("tube", 2.0, 11.8, "olive"), "m9_drum": ("ring", 7.0, 11.8, "steel"),
    "m9_assault": ("holo", 2.0, 12.6, "tan"),
    "r5_standard": ("tube", 5.0, 12.3, "dark"), "r5_precise": ("holo", 4.4, 12.6, "dark"),
    "r5_short": ("mini", 6.2, 12.3, "dark"), "r5_burst": ("holo", 4.6, 12.2, "olive"),
    "r5_heavy": ("tube", 5.4, 12.2, "steel"),
    "ml_standard": ("ring", 7.4, 11.6, "brass"), "ml_twin": ("ring", 7.4, 11.5, "steel"),
    "ml_long": ("ring", 7.4, 11.2, "platinum"), "ml_blunderbuss": ("ring", 7.0, 11.8, "copper"),
    "ml_siege": ("ring", 6.0, 13.0, "brass"),
    "fun_potato": ("tube", 5.0, 15.0, "orange"), "fun_slime": ("mini", 3.6, 18.0, "slime"),
    "fun_air": ("ring", 9.6, 12.4, "orange"), "fun_popper": ("mini", 4.4, 11.8, "orange"),
    "fun_dart": ("holo", 1.6, 13.0, "orange"),
}
METALS = {"steel", "worn", "dark", "brass", "copper", "iron", "platinum", "tank", "rust", "lens"}
SOLID = METALS | {"olive", "polymer", "tan", "orange", "cream", "navy", "slime", "shell"}


def tube(m, z0, z1, y, radius, wall, material, part="body", x=0.0):
    """속이 빈 팔각 통."""
    half = radius * 0.4142 + 0.02
    for k in range(8):
        m.box(z0, z1, y + radius - wall, y + radius, half, material, x=x, part=part)
        if k:
            m.elements[-1]["rotation"] = {"origin": [8 + x, y, z0 + m.shift], "axis": "z", "angle": k * 45}


def glass(m, z, y, half_w, half_h, part):
    m.box(z, z + 0.02, y - half_h, y + half_h, half_w, "glass", part=part)


def rail(m, z0, z1, y, part="body"):
    """피카티니 레일."""
    m.box(z0, z1, y, y + 0.22, 0.62, "dark", part=part)
    z = z0 + 0.1
    while z + 0.4 <= z1:
        m.box(z, z + 0.4, y + 0.22, y + 0.46, 0.72, "steel", part=part)
        z += 0.8


def mini(m, z, y, material, part):
    m.box(z, z + 3.6, y, y + 0.45, 1.12, material, part=part)
    m.box(z + 0.3, z + 3.3, y + 0.06, y + 0.34, 1.2, "steel", part=part)
    for x in (-1.12, 1.12):
        m.box(z + 0.15, z + 1.05, y + 0.4, y + 2.35, 0.15, material, x=x, part=part)
        m.box(z + 0.05, z + 0.65, y + 2.25, y + 2.6, 0.17, material, x=x * 0.88, part=part)
        m.box(z + 0.9, z + 1.7, y + 0.4, y + 1.0, 0.13, material, x=x, part=part)
        m.box(z + 1.9, z + 2.5, y + 0.1, y + 0.4, 0.1, "worn", x=x * 1.08, part=part)      # 밝기 단추
        m.box(z + 2.7, z + 3.1, y + 0.45, y + 0.52, 0.2, "worn", x=x * 0.62, part=part)    # 고정 나사
    m.box(z + 0.05, z + 0.75, y + 2.5, y + 2.78, 0.92, material, part=part)
    m.box(z + 1.9, z + 2.6, y + 0.45, y + 0.72, 0.42, material, part=part)                  # 점을 쏘는 등
    m.box(z + 1.86, z + 1.9, y + 0.5, y + 0.66, 0.12, "ember", part=part)
    glass(m, z + 0.4, y + 1.45, 1.0, 1.05, part)
    return y + 1.5, z + 0.4


def holo(m, z, y, material, part):
    rail(m, z - 0.6, z + 6.8, y, part)
    y += 0.46
    m.box(z, z + 6.2, y, y + 0.9, 1.25, material, part=part)
    m.box(z + 0.3, z + 5.9, y + 0.15, y + 0.6, 1.36, "steel", part=part)
    m.box(z - 0.35, z, y + 0.1, y + 0.75, 0.9, "dark", part=part)
    for x in (-1.42, 1.42):
        m.box(z + 0.9, z + 4.5, y + 0.8, y + 3.35, 0.14, material, x=x, part=part)
        m.box(z + 1.5, z + 3.9, y + 1.3, y + 2.9, 0.06, "dark", x=x * 1.09, part=part)
        m.box(z + 0.9, z + 4.5, y + 3.25, y + 3.6, 0.17, material, x=x * 0.9, part=part)
        m.box(z + 4.9, z + 5.5, y + 0.2, y + 0.6, 0.16, "worn", x=x, part=part)             # 조임 나사
    m.box(z + 0.9, z + 4.5, y + 3.5, y + 3.78, 1.2, material, part=part)
    m.box(z + 1.6, z + 3.8, y + 3.78, y + 3.86, 0.7, "dark", part=part)
    for x in (-0.55, 0.0, 0.55):
        m.box(z + 6.2, z + 6.32, y + 0.28, y + 0.62, 0.18, "worn", x=x, part=part)          # 뒤쪽 단추
    m.box(z + 4.7, z + 5.7, y + 0.9, y + 1.02, 0.8, "dark", part=part)
    glass(m, z + 1.2, y + 2.2, 1.29, 1.32, part)
    glass(m, z + 4.2, y + 2.2, 1.29, 1.32, part)
    return y + 2.25, z + 4.2


def tube_sight(m, z, y, material, part):
    rail(m, z - 0.4, z + 6.0, y, part)
    y += 0.46
    m.box(z + 1.2, z + 4.4, y - 0.2, y + 0.5, 1.0, "dark", part=part)
    m.box(z + 1.6, z + 2.4, y - 0.1, y + 0.35, 0.22, "worn", x=1.15, part=part)
    m.box(z + 3.2, z + 4.0, y - 0.1, y + 0.35, 0.22, "worn", x=1.15, part=part)
    c = y + 2.0
    m.box(z + 1.6, z + 4.0, y + 0.4, c - 1.45, 0.65, material, part=part)
    tube(m, z, z + 5.8, c, 1.62, 0.2, material, part)
    for a, b in ((-0.25, 0.7), (1.7, 2.1), (3.5, 3.9), (5.1, 6.05)):
        tube(m, z + a, z + b, c, 1.76, 0.3, "steel" if b - a < 0.5 else material, part)
    m.box(z + 2.3, z + 3.3, c + 1.6, c + 2.05, 0.5, "dark", part=part)                       # 높이 조절
    m.box(z + 2.45, z + 3.15, c + 2.05, c + 2.2, 0.35, "worn", part=part)
    m.box(z + 2.3, z + 3.3, c - 0.5, c + 0.5, 0.28, "dark", x=1.9, part=part)                # 좌우 조절
    m.box(z + 2.5, z + 3.1, c - 0.3, c + 0.3, 0.1, "worn", x=2.22, part=part)
    m.box(z + 1.0, z + 2.2, c + 0.4, c + 1.3, 0.35, "dark", x=-1.6, part=part)               # 건전지 뚜껑
    glass(m, z + 0.1, c, 1.4, 1.4, part)
    glass(m, z + 5.6, c, 1.4, 1.4, part)
    return c, z + 5.6


def ring_sight(m, z, y, material, part):
    c = y + 2.1
    m.box(z - 0.5, z + 1.7, y - 0.1, y + 0.3, 0.7, material, part=part)
    m.box(z + 0.1, z + 1.1, y + 0.3, c - 1.35, 0.28, material, part=part)
    for x in (-0.45, 0.45):
        m.box(z - 0.35, z + 0.0, y + 0.3, y + 0.42, 0.14, "worn", x=x, part=part)
    tube(m, z + 0.2, z + 1.0, c, 1.62, 0.24, material, part)
    tube(m, z + 0.42, z + 0.78, c, 1.76, 0.2, "worn", part)
    for x in (-1.0, 1.0):
        m.box(z + 0.4, z + 0.8, c - 0.2, c + 0.2, 0.18, "worn", x=x * 1.86, part=part)
    m.box(z + 0.4, z + 0.8, c + 1.7, c + 2.1, 0.2, "worn", part=part)
    glass(m, z + 0.6, c, 1.42, 1.42, part)
    return c, z + 0.6


STYLES = {"mini": mini, "holo": holo, "tube": tube_sight, "ring": ring_sight}


def mount(name, m):
    """예전 가늠자를 치우고 도트 사이트를 올린다. 조준하면 이 부품 대신 화면의 조준기가 보인다."""
    if name not in SIGHTS:
        return
    style, z, y, material = SIGHTS[name]
    keep = [i for i, e in enumerate(m.elements)
            if not (e["from"][1] >= y - 0.05 and "rotation" not in e and
                    (e["to"][2] - e["from"][2] < 9 or e["from"][1] > y + 1))]
    m.elements, m.parts, m.materials = ([part[i] for i in keep] for part in (m.elements, m.parts, m.materials))
    for e in m.elements:
        # 앞 가늠쇠는 창을 가리지 않게 낮춘다.
        if e["to"][1] > y + 0.9 and "rotation" not in e and e["to"][2] - e["from"][2] < 3:
            e["to"][1] = round(y + 0.9, 3)
    _, lens = STYLES[style](m, z, y, material, "sight")
    m.lens = lens + m.shift
    m.rail = y


def furnish(name, m):
    """총 종류마다 다른 작은 부품."""
    kind = name.split("_")[0]
    if name.startswith("p9") and name != "p9_revolver":
        for x in (-1.02, 1.02):
            m.box(6.4, 7.6, 9.0, 9.35, 0.12, "worn", x=x)                 # 안전장치
            m.box(3.6, 5.2, 9.05, 9.3, 0.1, "steel", x=x)                 # 슬라이드 멈치
            m.box(0.2, 0.5, 8.5, 8.8, 0.08, "worn", x=x)
        m.box(5.2, 5.7, 7.2, 7.6, 1.08, "worn")                           # 탄창 멈치
        m.box(-2.2, 1.0, 7.5, 7.8, 0.5, "dark")
    elif name in ("r5_standard", "r5_precise", "r5_short"):
        for x in (-1.1, 1.1):
            m.box(10.6, 11.8, 9.3, 9.6, 0.1, "worn", x=x)                 # 조정간
            m.box(10.4, 10.8, 9.2, 9.7, 0.14, "worn", x=x)
            m.box(4.0, 4.4, 9.0, 9.4, 0.08, "worn", x=x)                  # 고정 핀
            m.box(12.6, 13.0, 9.0, 9.4, 0.08, "worn", x=x)
        m.box(8.2, 8.9, 9.0, 9.5, 0.12, "worn", x=1.12)                   # 탄창 멈치
        m.box(6.6, 10.2, 9.55, 9.85, 0.12, "dark", x=1.12)                # 배출구 덮개
        m.box(12.6, 13.8, 11.5, 11.85, 0.9, "dark")                       # 장전 손잡이
    elif kind == "m9":
        for x in (-1.2, 1.2):
            m.box(8.6, 9.8, 9.1, 9.4, 0.12, "worn", x=x)
            m.box(1.2, 1.6, 9.0, 9.4, 0.1, "worn", x=x)
        m.box(6.4, 7.0, 8.0, 8.5, 0.5, "worn")
    elif name in ("s12_pump", "s12_slug", "s12_wide"):
        for i in range(4):                                                 # 옆에 꽂은 예비 탄
            z = 7.0 + i * 1.15 if name != "s12_wide" else 5.0 + i * 1.15
            m.box(z, z + 0.86, 8.7, 10.4, 0.3, "shell", x=-1.5)
            m.box(z, z + 0.86, 8.3, 8.75, 0.32, "brass", x=-1.5)
        z = 6.7 if name != "s12_wide" else 4.7
        m.box(z, z + 4.9, 9.3, 9.8, 0.42, "dark", x=-1.42)
    elif kind == "d7":
        for x in (-1.0, 1.0):
            m.box(12.2, 12.6, 9.4, 9.8, 0.12, "worn", x=x)
        m.box(16.6, 22.6, 9.0, 10.0, 0.98, "dark")
    if name in ("r5_standard", "r5_precise", "r5_heavy", "s12_slug", "s12_pump", "d7_standard", "d7_bolt"):
        z = -10.6 if kind != "s12" else -11.4
        m.box(z, z + 0.4, 6.9 if kind != "s12" else 7.6, 10.2, 0.12, "worn")   # 멜빵 고리


def refine(m):
    """단면이 정사각형에 가까운 부품은 팔각으로, 긴 몸통은 모서리를 깎는다."""
    elements, parts, materials = [], [], []

    def put(element, part, material):
        elements.append(element)
        parts.append(part)
        materials.append(material)

    for element, part, material in zip(m.elements, m.parts, m.materials):
        (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
        w, h, d = x1 - x0, y1 - y0, z1 - z0
        turned = "rotation" in element
        square = abs(w - h) <= 0.24 * max(w, h) and max(w, h) >= 0.85
        if not turned and square and material in SOLID and d >= 0.35:
            cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
            for k in range(4):
                a, b = (w, h) if k % 2 == 0 else ((w + h) / 2,) * 2
                wide, tall = (a, b * 0.4142) if k in (0, 1) else (a * 0.4142, b)
                piece = copy.deepcopy(element)
                gap = 0.012 * k                                           # 끝면이 겹쳐 번쩍이지 않게
                piece["from"] = [round(cx - wide / 2, 3), round(cy - tall / 2, 3), round(z0 + gap, 3)]
                piece["to"] = [round(cx + wide / 2, 3), round(cy + tall / 2, 3), round(z1 - gap, 3)]
                if k % 2:
                    piece["rotation"] = {"origin": [cx, cy, z0], "axis": "z", "angle": 45}
                put(piece, part, material)
        elif d >= 4 and h >= 1.9 and w >= 1.5 and material not in ("glass", "lens"):
            cut = min(0.34, h * 0.13)
            for lo, hi, inset in ((y0, y0 + cut, cut), (y0 + cut, y1 - cut, 0), (y1 - cut, y1, cut)):
                piece = copy.deepcopy(element)
                piece["from"] = [round(x0 + inset, 3), round(lo, 3), round(z0 + inset * 0.6, 3)]
                piece["to"] = [round(x1 - inset, 3), round(hi, 3), round(z1 - inset * 0.6, 3)]
                put(piece, part, material)
        else:
            put(element, part, material)
    m.elements, m.parts, m.materials = elements, parts, materials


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

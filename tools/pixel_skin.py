"""총 부품의 면마다 도트를 찍는다. 재질별로 색 단계를 정해 두고 그 안에서만 고른다."""
import zlib

import numpy as np
from PIL import Image

DENSITY = 3  # 모델 1단위에 들어가는 점의 수

#             가장 어두운 색 -> 가장 밝은 색, 질감
RAMPS = {
    "steel":    ("16181b 24272a 34383b 464b4e 5d6365 7f8688 abb2b2", "metal"),
    "worn":     ("1f2021 313332 464846 5e605c 797b75 9b9d95 c6c6bb", "metal"),
    "dark":     ("0a0b0c 131416 1d1f21 292b2d 383a3c 505354 74787a", "metal"),
    "polymer":  ("0e0f10 191a1a 252624 32332f 40413b 55564e 74746a", "grip"),
    "olive":    ("1a1f16 293022 394230 4a553d 5c684b 76825f 9aa47e", "grip"),
    "wood":     ("2a160c 432513 5e371d 7a4b29 946038 b27a4b d19c69", "wood"),
    "walnut":   ("1a0e09 2c1810 41251a 573424 6d4531 875b43 a87a5d", "wood"),
    "brass":    ("38260c 5a3f15 7e5b20 a07a30 c09a48 dcbc6c f5e0a2", "metal"),
    "copper":   ("35180d 572a18 7a3f26 9a5637 b7714d d3946d efbd98", "metal"),
    "shell":    ("300d0b 4c1613 6b221b 8b3126 a94435 c4604e de8a77", "ribbed"),
    "tan":      ("3a2f1f 564831 736144 8e7a58 a7926d c0ac87 dbcba9", "grip"),
    "iron":     ("22201e 383430 504b45 69635b 837c72 a29a8e c8c1b4", "metal"),
    "rust":     ("26140d 412216 5e3322 7b4730 965d42 b17a5b cfa07f", "rust"),
    "platinum": ("3a4145 565f63 747e82 939da0 b0b9bb cdd4d5 eff3f3", "metal"),
    "lens":     ("0a1420 10263a 183d58 245a78 3f8299 7ab6c0 d8f2ee", "lens"),
    "cord":     ("40351f 5d4f33 7b6b49 998862 b4a37c cdbe98 e6dab8", "cord"),
    "ember":    ("7c1a08 a82c0c cf4614 ec6a20 fb9438 ffc062 fff0b4", "ember"),
    "potato":   ("3f2a10 5d411c 7d5b2c 9a743d b58d50 cda76a e4c78f", "potato"),
    "slime":    ("23371b 365428 4d7338 67924a 84b060 a5cb80 d3eab0", "slime"),
    "tank":     ("1c272d 2d3c44 40535c 556b75 6d848e 8ca2aa b6c7cb", "metal"),
    "cream":    ("6d6653 8b836d a89f87 c2b9a0 d6cfb8 e7e2cf f8f5e9", "grip"),
    "orange":   ("4d1f08 743110 9d471a c26026 de7d3a f09d5b fcc58d", "grip"),
    "navy":     ("0f1b25 192b3a 263f52 35546a 476b83 6188a0 8badc0", "grip"),
    "glove":    ("0f0f0e 1b1b19 282824 363530 46443d 5c5950 7b776a", "leather"),
    "knuckle":  ("070807 101110 191a18 242522 32332f 484943 696a61", "leather"),
    "cloth_olive": ("20271a 313a27 434e35 556244 687654 818f6b a3af8b", "cloth"),
    "cloth_rust":  ("381a0f 562a18 743c23 915031 aa6743 c1835d d9a582", "cloth"),
}
TONES = {name: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in ramp.split()], float)
         for name, (ramp, _) in RAMPS.items()}


def screw(tone, y, x):
    tone[y:y + 3, x:x + 3] = [[1, 1, 1], [2, 5, 3], [1, 2, 1]]
    tone[y + 1, x + 1] = 0.6
    tone[y, x + 1] = 4.4


def paint(material, w, h, side, rng):
    """w×h 점짜리 면 하나. 긴 쪽이 가로가 되게 넘겨받는다. side는 옆면·윗면·아랫면·앞뒷면."""
    kind = RAMPS[material][1]
    base = {"side": 3.0, "up": 4.0, "down": 1.6, "end": 2.6}[side]
    tone = np.full((h, w), base)
    ys, xs = np.mgrid[0:h, 0:w]
    if side == "side" and h > 3:
        # 위에서 빛이 드는 둥근 면
        tone += np.interp(ys / (h - 1), [0, 0.18, 0.55, 1], [0.9, 0.8, 0.0, -1.2])
    elif side == "up" and h > 3:
        tone += 0.7 - 1.5 * np.abs(ys / (h - 1) - 0.42)

    if kind in ("metal", "rust"):
        rows = rng.normal(0, 0.16, (h, 1))
        tone += rows + rng.normal(0, 0.12, (h, w))
        for _ in range(w * h // 110):                               # 긁힌 자국
            y, x, n = rng.integers(h), rng.integers(max(w - 3, 1)), rng.integers(2, 7)
            tone[y, x:x + n] += rng.choice([1.3, 1.0, -0.9])
        if side == "side" and h >= 5 and w >= 14:
            step = int(rng.integers(11, 18))
            for x in range(step, w - 5, step):                       # 이음매
                tone[1:-1, x] = 0.9
                tone[1:-1, x + 1] += 0.9
        if side == "side" and h >= 8 and w >= 18:
            screw(tone, h // 2 - 1, 3)
            screw(tone, h // 2 - 1, w - 6)
            if w >= 34:                                              # 새겨 넣은 번호
                x = w // 2 - 7
                for i in range(6):
                    glyph = rng.random((3, 2)) < 0.65
                    tone[h // 2 - 1:h // 2 + 2, x + i * 3:x + i * 3 + 2][glyph] = 5.2
        elif side == "side" and h >= 6 and w >= 9:
            screw(tone, h // 2 - 1, w - 5)
        if kind == "rust":
            blot = np.kron(rng.random((h // 3 + 1, w // 3 + 1)), np.ones((3, 3)))[:h, :w] + rng.random((h, w)) * 0.4
            tone[blot > 0.95] -= 1.4
            tone[blot > 1.2] -= 0.9
    elif kind == "grip":
        tone += rng.normal(0, 0.10, (h, w))
        if side in ("side", "end") and h >= 8 and w >= 8:
            inner = tone[2:-2, 2:-2]                                 # 미끄럼막이 무늬
            yy, xx = np.mgrid[0:inner.shape[0], 0:inner.shape[1]]
            inner[(yy + xx) % 4 == 0] -= 1.1
            inner[(yy - xx) % 4 == 0] -= 0.7
            inner[((yy + xx) % 4 == 2) & ((yy - xx) % 4 == 2)] += 1.1
            tone[1, 1:-1] = np.maximum(tone[1, 1:-1] - 1.4, 0)
            tone[-2, 1:-1] += 0.8
        elif side == "side" and h >= 5 and w >= 8:
            tone[2:-2, 3:-3:4] -= 1.3
            tone[2:-2, 4:-3:4] += 0.6
    elif kind == "wood":
        phase = rng.uniform(0, 6)
        wave = ys + 0.9 * np.sin(xs * 0.17 + phase) + 0.5 * np.sin(xs * 0.41 + phase * 2)
        grain = np.sin(wave * 2.3 + rng.normal(0, 0.10, (h, w)))
        tone += np.where(grain > 0.55, 0.8, np.where(grain < -0.6, -1.0, 0))
        tone[rng.random((h, w)) < 0.05] -= 1.0
        if h >= 7 and w >= 16 and side == "side":                    # 옹이
            y, x = h // 2, int(rng.integers(5, w - 6))
            ring = np.hypot((ys - y) * 1.5, xs - x)
            tone[ring < 3.2] = 2.6
            tone[(ring >= 1.4) & (ring < 2.4)] = 1.2
            tone[ring < 1.0] = 0.6
    elif kind == "ribbed":
        tone[:, ::3] -= 1.1
        tone[:, 1::3] += 0.5
    elif kind == "lens":
        tone = 1.0 + 2.6 * (1 - ys / max(h - 1, 1)) * (xs / max(w - 1, 1)) + 0.0 * xs
        glint = (xs + ys) % max(w, 6)
        tone[(glint >= 1) & (glint <= 2)] = 5.6
        return np.clip(np.rint(tone), 0, 6).astype(int)
    elif kind == "cord":
        tone += np.where((xs + ys) % 4 < 2, 1.0, -1.0)
    elif kind == "ember":
        return np.clip(np.rint(3 + rng.normal(0, 1.2, (h, w)) + 1.4 * (np.minimum(ys, h - 1 - ys) > 0)), 1, 6).astype(int)
    elif kind == "potato":
        tone += rng.normal(0, 0.35, (h, w))
        for _ in range(max(w * h // 40, 1)):
            y, x = rng.integers(h), rng.integers(w)
            tone[y, x:x + 2] = 0.8
    elif kind == "slime":
        for _ in range(max(w * h // 45, 1)):                          # 속에 뜬 방울
            y, x, r = rng.integers(h), rng.integers(w), rng.uniform(1, 2.6)
            ring = np.hypot(ys - y, xs - x)
            tone[ring < r] += 0.9
            tone[(ring < r * 0.5)] += 1.0
    elif kind == "leather":
        tone += rng.normal(0, 0.18, (h, w))
        if h >= 6 and w >= 5:                                         # 박음질
            tone[-3, 1:-1:2] += 1.8
            tone[-2, 1:-1] -= 0.6
            tone[2, 1:-1] -= 0.5
    elif kind == "cloth":
        tone += np.where((xs + ys) % 2 == 0, 0.18, -0.18)
        fold = np.sin(xs * 0.55 + 1.4 * np.sin(ys * 0.5 + rng.uniform(0, 6)) + rng.uniform(0, 6))
        tone += np.where(fold > 0.7, 0.9, np.where(fold < -0.75, -1.1, 0))
        if h >= 8:
            tone[h // 2, ::2] += 0.9
            tone[h // 2 + 1] -= 0.8

    # 모서리: 위는 닳아 밝고 아래와 양 끝은 어둡다.
    if h >= 3:
        tone[0] += 1.0 if side != "down" else 0.2
        tone[-1] -= 1.2
        if kind in ("metal", "rust"):
            tone[0, rng.random(w) < 0.3] += 1.2
    if w >= 5:
        tone[:, 0] += 0.3
        tone[:, -1] -= 0.8
        if h >= 3:
            tone[0, 0] -= 1.2
            tone[0, -1] -= 1.0
            tone[-1, 0] -= 0.6
    return np.clip(np.rint(tone), 0, 6).astype(int)


def skin(name, elements, materials):
    """부품마다 면을 칠해 한 장에 모으고 uv를 적는다. 양 옆면은 같은 그림을 뒤집어 쓴다."""
    tiles = []
    for index, (element, material) in enumerate(zip(elements, materials)):
        if material == "glass":
            whole = {"uv": [0, 0, 16, 16], "texture": "#glass"}
            element["faces"] = {"north": whole, "south": whole}
            continue
        dx, dy, dz = (b - a for a, b in zip(element["from"], element["to"]))
        for faces, side, across, down in ((("east", "west"), "side", dz, dy), (("up",), "up", dx, dz),
                                          (("down",), "down", dx, dz), (("north", "south"), "end", dx, dy)):
            w, h = (max(1, round(t * DENSITY)) for t in (across, down))
            rng = np.random.default_rng(zlib.crc32(f"{name}/{index}/{side}".encode()))
            turned = h > w
            tone = paint(material, *((h, w) if turned else (w, h)), side, rng)
            if turned:
                tone = tone.T
            tiles.append((TONES[material][tone], element, faces, w, h))
    size = 64
    while True:
        spots = pack([(w, h) for *_, w, h in tiles], size)
        if spots:
            break
        size *= 2
    sheet = np.zeros((size, size, 3))
    for (image, element, faces, w, h), (x, y) in zip(tiles, spots):
        sheet[y:y + h, x:x + w] = image
        u0, v0, u1, v1 = (round(t * 16 / size, 5) for t in (x, y, x + w, y + h))
        for face in faces:
            flip = face == "west"
            element["faces"][face] = {"uv": [u1, v0, u0, v1] if flip else [u0, v0, u1, v1], "texture": "#parts"}
    return Image.fromarray(sheet.astype("uint8"), "RGB")


def pack(sizes, size):
    spots = [None] * len(sizes)
    x = y = row = 0
    for i in sorted(range(len(sizes)), key=lambda i: (-sizes[i][1], -sizes[i][0])):
        w, h = sizes[i]
        if x + w > size:
            x, y, row = 0, y + row, 0
        if y + h > size or w > size:
            return None
        spots[i] = (x, y)
        x, row = x + w, max(row, h)
    return spots

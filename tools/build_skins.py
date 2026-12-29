"""봇의 64x64 스킨을 그린다. 올리브는 철모와 고글, 러스트는 두건과 방독면."""
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / 'client/src/main/resources/assets/zbs/textures/entity'

TEAMS = {
    'olive': dict(cloth=((92, 107, 62), (74, 88, 50), (108, 122, 76)), hard=((70, 84, 48), (54, 66, 38), (88, 102, 62)),
                  strap=((44, 48, 34), (34, 38, 27), (56, 60, 44)), lens=(222, 178, 74), glint=(250, 226, 158)),
    'rust': dict(cloth=((158, 86, 44), (132, 70, 36), (178, 102, 56)), hard=((124, 62, 34), (100, 49, 27), (146, 77, 44)),
                 strap=((58, 44, 36), (44, 34, 28), (74, 57, 46)), lens=(96, 128, 134), glint=(188, 208, 206)),
}
SKIN = ((196, 146, 112), (176, 128, 97), (210, 162, 128))
BLACK = ((38, 38, 41), (29, 29, 32), (50, 50, 54))
KHAKI = ((128, 114, 82), (108, 96, 68), (146, 131, 97))


class Skin:
    def __init__(self, seed):
        self.image = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.random = random.Random(seed)

    def dot(self, x, y, color):
        self.image.putpixel((x, y), (*color, 255))

    def fill(self, x, y, w, h, tones, light=0.14, dark=0.24):
        """바탕색에 어두운 점과 밝은 점을 섞는다. 아래로 갈수록 어둡다."""
        for j in range(h):
            for i in range(w):
                roll = self.random.random()
                deep = dark + (0.25 if j >= h - 2 and h > 4 else 0)
                self.dot(x + i, y + j, tones[1] if roll < deep else tones[2] if roll > 1 - light else tones[0])

    def flat(self, x, y, w, h, color):
        for j in range(h):
            for i in range(w):
                self.dot(x + i, y + j, color)

    def box(self, u, v, w, h, d, tones):
        """몸의 한 부분을 여섯 면 모두 칠한다."""
        self.fill(u + d, v, w * 2, d, tones)
        self.fill(u, v + d, (w + d) * 2, h, tones)

    def ring(self, u, v, w, d, y, h, tones):
        """몸을 한 바퀴 두르는 띠."""
        self.fill(u, v + d + y, (w + d) * 2, h, tones, 0.1, 0.2)


def head(s, team, colors):
    lens, glint = colors['lens'], colors['glint']
    s.box(0, 0, 8, 8, 8, SKIN)
    # 얼굴 가리개. 눈 둘레만 남긴다.
    s.fill(16, 0, 8, 8, BLACK)
    s.ring(0, 0, 8, 8, 5, 3, BLACK)
    s.ring(0, 0, 8, 8, 0, 2, BLACK)
    for x in (0, 16, 24):
        s.fill(x, 8, 8, 8, BLACK)
    for x in (9, 14):
        s.dot(x, 12, (232, 228, 218))
    for x in (10, 13):
        s.dot(x, 12, (44, 36, 30))
    hard = colors['hard']
    if team == 'olive':
        # 철모: 앞뒤로 챙이 내려오고 고글을 이마에 올렸다.
        s.fill(40, 0, 8, 8, hard)
        s.ring(32, 0, 8, 8, 0, 4, hard)
        for x in (32, 48, 56):
            s.fill(x, 12, 8, 2, hard)
        for x in range(32, 64):
            s.dot(x, 11 if 40 <= x < 48 else 13, hard[1])
        s.ring(32, 0, 8, 8, 1, 1, colors['strap'])
        for x in (41, 42, 45, 46):
            s.dot(x, 9, lens)
            s.dot(x, 10, tuple(c * 3 // 4 for c in lens))
        s.dot(41, 9, glint)
        s.dot(45, 9, glint)
        # 턱끈
        for x in (38, 49):
            s.flat(x, 14, 1, 2, colors['strap'][0])
    else:
        # 두건 위로 방독면.
        s.fill(40, 0, 8, 8, hard)
        s.ring(32, 0, 8, 8, 0, 2, hard)
        for x in (32, 48):
            s.fill(x, 10, 8, 6, hard)
        s.fill(56, 10, 8, 6, hard)
        for x in (37, 38, 39, 48, 49, 50):
            s.flat(x, 11, 1, 1, colors['strap'][1])
        for x in (41, 45):
            s.flat(x, 11, 2, 2, lens)
            s.dot(x, 11, glint)
        for x, y in ((40, 11), (43, 11), (44, 11), (47, 11), (40, 12), (43, 12), (44, 12), (47, 12)):
            s.dot(x, y, BLACK[0])
        s.fill(40, 10, 8, 1, BLACK)
        s.fill(40, 13, 8, 3, BLACK)
        s.flat(42, 14, 4, 2, (74, 76, 78))
        for x in (43, 44):
            s.dot(x, 14, (110, 112, 112))
            s.dot(x, 15, (52, 53, 55))


def body(s, colors):
    cloth, strap = colors['cloth'], colors['strap']
    s.box(16, 16, 8, 12, 4, cloth)
    s.box(16, 32, 8, 12, 4, strap)
    # 조끼 어깨 옆과 허리 아래는 옷이 보인다.
    for x in range(16, 40):
        for y in (36, 47):
            if x not in (21, 22, 25, 26, 33, 34, 37, 38) or y == 47:
                s.image.putpixel((x, y), (0, 0, 0, 0))
    for x in (20, 23, 26):
        s.fill(x, 42, 2, 4, KHAKI)
        s.flat(x, 42, 2, 1, KHAKI[1])
    s.flat(21, 38, 3, 2, colors['hard'][2])
    s.flat(25, 38, 1, 3, BLACK[2])
    s.fill(33, 38, 6, 6, KHAKI)
    s.flat(33, 40, 6, 1, KHAKI[1])


def arm(s, u, v, outer_u, outer_v, colors):
    s.box(u, v, 4, 12, 4, colors['cloth'])
    s.ring(u, v, 4, 4, 8, 4, BLACK)
    s.fill(u + 8, v, 4, 4, BLACK)
    # 어깨 패치와 팔꿈치 보호대
    s.ring(outer_u, outer_v, 4, 4, 4, 2, colors['strap'])
    s.flat(outer_u + (1 if u == 40 else 9), outer_v + 5, 2, 2, colors['hard'][2])
    s.ring(outer_u, outer_v, 4, 4, 8, 1, BLACK)


def leg(s, u, v, outer_u, outer_v, colors):
    tones = colors['hard']
    s.box(u, v, 4, 12, 4, tones)
    s.ring(u, v, 4, 4, 9, 3, BLACK)
    s.fill(u + 8, v, 4, 4, BLACK)
    s.fill(outer_u + 4, outer_v + 8, 4, 3, colors['strap'])
    s.ring(outer_u, outer_v, 4, 4, 1, 1, colors['strap'])
    s.fill(outer_u + (0 if u == 0 else 8), outer_v + 5, 4, 3, KHAKI)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for team, colors in TEAMS.items():
        s = Skin(team)
        head(s, team, colors)
        body(s, colors)
        arm(s, 40, 16, 40, 32, colors)
        arm(s, 32, 48, 48, 48, colors)
        leg(s, 0, 16, 0, 32, colors)
        leg(s, 16, 48, 0, 48, colors)
        s.image.save(OUT / f'bot_{team}.png')


if __name__ == '__main__':
    main()

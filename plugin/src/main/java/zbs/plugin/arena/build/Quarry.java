package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;

/**
 * 노천 채석장. 동서 116칸, 남북 108칸.
 *
 * <p>가운데가 가장 낮고 바깥으로 갈수록 한 단에 4칸씩 두 번 높아진다. 길은 셋이다. 바닥을 가로지르는 구덩이,
 * 단을 따라 도는 운반로, 동서 절벽 속 갱도. 쇄석기에서 나온 벨트가 구덩이 위를 남북으로 잇는다.
 */
public final class Quarry {

    private static final int X = 58;
    private static final int Z = 54;
    private static final int STEP = 4;
    private static final String SAND = "smooth_sandstone";
    private static final String SAND_SLAB = "smooth_sandstone_slab";
    private static final String STEEL = "polished_deepslate";
    /** 경사로. 시작 x, z, 높이, 끝 x, z, 높이, 반폭. 반대쪽 절반에도 똑같이 난다. */
    private static final double[][] RAMPS = {{7, 41, 8, 25, 27, 4, 3}, {-9, 41, 8, -22, 28, 4, 2.5},
        {-2, 31, 4, 13, 18, 0, 3}, {-31, 17, 4, -19, 6, 0, 2.5}, {-45, 12, 8, -33, 0, 4, 2.5}};
    /** 절벽에 드러난 지층. 아래에서 위로. */
    private static final String[] STRATA = {"brown_terracotta", "orange_terracotta", "terracotta", "white_terracotta",
        "orange_terracotta", "terracotta", "yellow_terracotta", "white_terracotta", "brown_terracotta",
        "orange_terracotta", "orange_terracotta", "white_terracotta", "terracotta"};

    private final Canvas c;

    public Quarry(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        land();
        for (int turn : new int[] {0, 2}) {
            Canvas half = turn == 0 ? c : c.at(-1, 0, -1, 2);
            gallery(half);
            pit(half);
            terraces(half);
            camp(half);
            belt(half);
        }
        crusher();
        Parts.seal(c, -X - 1, -Z - 1, X, Z, -1, 28);
    }

    // ── 땅

    private void land() {
        double[][] top = new double[2 * X + 10][2 * Z + 10];
        for (int x = -X - 4; x < X + 4; x++) {
            for (int z = -Z - 4; z < Z + 4; z++) {
                top[x + X + 4][z + Z + 4] = height(x, z);
            }
        }
        for (int x = -X - 4; x < X + 4; x++) {
            for (int z = -Z - 4; z < Z + 4; z++) {
                double h = top[x + X + 4][z + Z + 4];
                boolean road = ramp(x, z) >= 0;
                if (!road && underCliff(top, x + X + 4, z + Z + 4, h)) {
                    // 절벽 밑에 흘러내린 돌부스러기
                    double fallen = Nature.even(x, z, 4, 31);
                    h += fallen > 0.6 ? 1 : fallen > 0.46 ? 0.5 : 0;
                }
                ground(x, z, h, road);
            }
        }
    }

    private void ground(int x, int z, double h, boolean road) {
        int full = (int) Math.floor(h);
        c.fill(x, -3, z, x, -1, z, "sandstone");
        int bend = (int) Math.round(3 * Nature.even(x, z, 17, 5));
        for (int y = 0; y < full; y++) {
            c.set(x, y, z, STRATA[(y + bend) % STRATA.length]);
        }
        if (full <= 3 * STEP) {
            // 바퀴가 다닌 자리는 다져진 흙이다.
            boolean worn = road || Nature.even(x, z, 11, 9) > 0.56;
            c.set(x, full - 1, z, worn ? "packed_mud" : SAND);
        }
        if (h > full) {
            c.set(x, full, z, road ? "mud_brick_slab" : SAND_SLAB);
        }
    }

    private static boolean underCliff(double[][] top, int i, int j, double h) {
        for (int di = -1; di <= 1; di++) {
            for (int dj = -1; dj <= 1; dj++) {
                int ni = Math.clamp(i + di, 0, 2 * X + 7);
                int nj = Math.clamp(j + dj, 0, 2 * Z + 7);
                if (top[ni][nj] > h + 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double height(int x, int z) {
        double ramp = ramp(x, z);
        if (ramp >= 0) {
            return Math.round(ramp * 2) / 2.0;
        }
        double d = Math.hypot((x + 0.5) / 56, (z + 0.5) / 52) + (Nature.even(x, z, 13, 1) - 0.5) * 0.2
                + (Nature.even(x, z, 4, 2) - 0.5) * 0.05;
        if (d < 0.5) {
            return 0;
        }
        if (d < 0.74) {
            return STEP;
        }
        if (d < 0.97) {
            return 2 * STEP;
        }
        return Math.min(21, 13 + Math.floor((d - 0.97) * 26) + Math.floor(Nature.even(x, z, 9, 3) * 5));
    }

    /** 경사로 위면 그 높이, 아니면 -1. */
    private static double ramp(int x, int z) {
        double best = -1;
        for (double[] r : RAMPS) {
            for (int side = 0; side < 2; side++) {
                double px = side == 0 ? x : -1 - x;
                double pz = side == 0 ? z : -1 - z;
                double dx = r[3] - r[0];
                double dz = r[4] - r[1];
                double t = ((px - r[0]) * dx + (pz - r[1]) * dz) / (dx * dx + dz * dz);
                if (t >= 0 && t <= 1 && Math.hypot(px - r[0] - dx * t, pz - r[1] - dz * t) <= r[6]) {
                    best = r[2] + (r[5] - r[2]) * t;
                }
            }
        }
        return best;
    }

    // ── 구조물. 모두 남쪽 절반만 그리고 돌려서 한 번 더 놓는다

    /** 동쪽 절벽 속 갱도. 구덩이에서 두 군데로 들어가 위쪽 단으로 올라간다. */
    private static void gallery(Canvas h) {
        h.clear(35, 0, -13, 38, 2, 12);
        h.fill(35, -1, -13, 38, -1, 12, "packed_mud");
        for (int[] mouth : new int[][] {{8, 11}, {-12, -9}}) {
            h.clear(23, 0, mouth[0], 34, 2, mouth[1]);
            h.fill(23, -1, mouth[0], 34, -1, mouth[1], "packed_mud");
            for (int x : new int[] {27, 31}) {
                h.fill(x, 2, mouth[0], x, 2, mouth[1], "stripped_spruce_log[axis=z]");
                h.fill(x, 0, mouth[0], x, 1, mouth[0], "spruce_log");
                h.fill(x, 0, mouth[1], x, 1, mouth[1], "spruce_log");
            }
            h.set(29, 2, mouth[0], "lantern[hanging=true]");
        }
        for (int z = -11; z <= 11; z += 5) {
            h.fill(35, 2, z, 38, 2, z, "stripped_spruce_log[axis=x]");
            h.fill(35, 0, z, 35, 1, z, "spruce_log");
            h.set(36, 1, z, "lantern[hanging=true]");
        }
        // 위로 오르는 길
        for (int i = 0; i < 2 * STEP; i++) {
            h.clear(39 + i, i, -2, 39 + i, i + 3, 1);
            h.fill(39 + i, i, -2, 39 + i, i, 1, "mud_brick_stairs[facing=east]");
            h.fill(39 + i, i - 1, -2, 39 + i, i - 1, 1, "packed_mud");
        }
        h.clear(47, 2 * STEP, -2, 49, 2 * STEP + 2, 1);
        h.fill(47, 2 * STEP - 1, -2, 49, 2 * STEP - 1, 1, SAND);
        // 광차와 선로
        for (int z = -12; z <= 12; z++) {
            h.set(37, 0, z, "rail[shape=north_south]");
        }
        cart(h, 36, 3);
        h.glow(25, 1, -11, 38, 11, 6, 10);
    }

    private static void cart(Canvas h, int x, int z) {
        h.clear(x, 0, z, x + 1, 0, z + 2);
        h.fill(x, 0, z, x + 1, 0, z + 2, "waxed_cut_copper");
        h.fill(x, 1, z, x + 1, 1, z + 2, SAND_SLAB);
    }

    /** 가장 낮은 바닥. 덤프트럭과 잘라 둔 돌덩이가 엄폐물이다. */
    private static void pit(Canvas h) {
        Parts.hauler(h.at(-17, 0, 10, 0));
        slabs(h, 5, 11, 3, 2);
        slabs(h, 15, 3, 2, 3);
        slabs(h, -9, 19, 2, 2);
        Nature.boulder(h, 20, 9, 2.6, 2.2, 2.6, 4, "sandstone", "sandstone_slab");
        Nature.boulder(h, -6, 8, 1.8, 2.2, 1.6, 8, "sandstone", "sandstone_slab");
        Nature.boulder(h, 1, 21, 2.4, 1.8, 2, 5, "sandstone", "sandstone_slab");
        // 부순 돌 무더기
        cone(h, 14, 12, 4, 3);
        Parts.drums(h, -21, 3, "red");
    }

    /** 톱으로 잘라 낸 네모난 돌을 어긋나게 쌓은 것. */
    private static void slabs(Canvas h, int x, int z, int count, int height) {
        for (int i = 0; i < count; i++) {
            int tall = i == 0 ? height : height - 1;
            h.fill(x + i * 3, 0, z + i % 2, x + i * 3 + 1, tall - 1, z + i % 2 + 2, "cut_sandstone");
        }
        h.set(x, height, z, "cut_sandstone_slab");
    }

    private static void cone(Canvas h, int x, int z, int radius, double height) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double left = 1 - Math.hypot(dx, dz) / (radius + 0.3);
                if (left > 0) {
                    Nature.heap(h, x + dx, 0, z + dz, Math.max(0.5, height * left), "sandstone", "sandstone_slab");
                }
            }
        }
    }

    /** 두 단 위의 장비와 바위. */
    private static void terraces(Canvas h) {
        Canvas low = h.at(0, STEP, 0, 0);
        Canvas high = h.at(0, 2 * STEP, 0, 0);
        excavator(low.at(-33, 0, 7, 0));
        slabs(low, 9, 32, 2, 2);
        slabs(low, -14, 31, 2, 2);
        Nature.boulder(low, 33, 16, 2, 2.4, 2.2, 12, "sandstone", "sandstone_slab");
        Nature.boulder(low, -34, -7, 1.8, 2, 2, 14, "sandstone", "sandstone_slab");
        Parts.crate(low, 35, 3, 2, 2);
        Parts.hauler(high.at(33, 0, 34, 1));
        Nature.boulder(high, -30, 34, 3, 2.2, 2.6, 15, "sandstone", "sandstone_slab");
        Nature.boulder(high, 45, 13, 2.2, 2.8, 2.4, 16, "sandstone", "sandstone_slab");
        Nature.boulder(high, -47, 2, 1.8, 2.4, 1.8, 17, "sandstone", "sandstone_slab");
        Nature.boulder(high, -43, 22, 2.4, 2, 2.2, 18, "sandstone", "sandstone_slab");
        cone(high, 42, 24, 3, 2.5);
        // 단 끝에 세운 낮은 방호벽. 군데군데 비어 있다.
        Parts.barrier(high, 27, 32, 30, 32);
        Parts.barrier(high, -17, 39, -14, 39);
        Parts.barrier(low, 17, 25, 17, 27);
    }

    /** 굴착기. 앞은 동쪽이다. */
    private static void excavator(Canvas e) {
        for (int z : new int[] {0, 3}) {
            e.fill(0, 0, z, 5, 0, z, "black_concrete");
            e.set(0, 0, z, STEEL);
            e.set(5, 0, z, STEEL);
        }
        e.fill(1, 0, 1, 4, 0, 2, "gray_concrete");
        e.fill(0, 1, 0, 3, 2, 3, "yellow_terracotta");
        e.fill(0, 1, 0, 0, 2, 3, "gray_concrete");
        e.fill(3, 2, 0, 4, 3, 1, "gray_stained_glass");
        e.fill(3, 4, 0, 4, 4, 1, "smooth_stone_slab");
        e.fill(4, 1, 0, 4, 1, 1, "yellow_terracotta");
        // 굽은 팔
        int[][] arm = {{4, 2}, {5, 3}, {6, 4}, {7, 5}, {8, 5}, {9, 4}, {9, 3}, {10, 2}};
        for (int[] at : arm) {
            e.set(at[0], at[1], 2, "yellow_terracotta");
        }
        e.set(10, 1, 2, STEEL);
        e.set(11, 1, 2, STEEL);
        e.fill(10, 0, 2, 11, 0, 3, "polished_deepslate_slab");
    }

    /** 위쪽 단의 현장 사무소. 시작 위치다. */
    private static void camp(Canvas h) {
        Canvas a = h.at(0, 2 * STEP, 0, 0);
        cabin(a.at(-24, 0, 43, 3), "white_concrete", "green_terracotta");
        cabin(a.at(17, 0, 47, 3), "light_gray_concrete", "orange_terracotta");
        // 건너편 시작 위치가 보이지 않게 막아 선 바위와 돌더미
        Nature.boulder(a, -5, 37, 5, 2.4, 4.6, 23, "sandstone", "sandstone_slab");
        Nature.boulder(a, 5, 38, 3.6, 2, 4, 24, "sandstone", "sandstone_slab");
        slabs(a, -15, 40, 2, 3);
        Parts.crate(a, 7, 44, 2, 2);
        Parts.drums(a, -11, 45, "yellow");
        for (int x : new int[] {-13, 12}) {
            a.fill(x, 0, 43, x, 5, 43, STEEL);
            a.fill(x, 6, 42, x, 6, 43, "sea_lantern");
        }
    }

    /** 조립식 사무소. 길이 9(z), 폭 5(-x). 양 끝이 트여 있다. */
    private static void cabin(Canvas b, String wall, String band) {
        b.fill(0, 0, 0, 4, 3, 8, wall);
        b.fill(0, 0, 0, 4, 0, 8, STEEL);
        b.clear(1, 0, 1, 3, 2, 7);
        b.fill(0, 3, 0, 4, 3, 8, band);
        b.fill(0, 4, 0, 4, 4, 8, "smooth_stone_slab");
        b.clear(2, 0, 0, 3, 1, 0);
        b.clear(1, 0, 8, 2, 1, 8);
        for (int z : new int[] {2, 5}) {
            b.clear(0, 1, z, 0, 1, z + 1);
            b.clear(4, 1, z, 4, 1, z + 1);
        }
        b.set(2, 2, 4, "lantern[hanging=true]");
        b.set(1, 0, 4, "spruce_slab[type=top]");
        b.glow(2, 1, 2, 2, 6, 4, 11);
    }

    /** 쇄석기에서 아래쪽 단까지 가는 벨트. 걸어서 건넌다. */
    private static void belt(Canvas h) {
        for (int z = 5; z <= 27; z++) {
            h.fill(-2, STEP, z, 1, STEP + 1, z, "air");
            h.fill(-1, STEP - 1, z, 0, STEP - 1, z, "gray_concrete");
            h.set(-2, STEP - 1, z, STEEL);
            h.set(1, STEP - 1, z, STEEL);
            if (z % 6 < 4 && z < 25) {
                h.set(-2, STEP, z, "polished_deepslate_slab");
                h.set(1, STEP, z, "polished_deepslate_slab");
            }
        }
        for (int z = 9; z < 24; z += 7) {
            for (int x : new int[] {-2, 1}) {
                h.fill(x, 0, z, x, STEP - 2, z, STEEL);
            }
        }
        // 벨트에 실린 돌. 웅크리면 몸이 가려진다.
        for (int[] rock : new int[][] {{-1, 9}, {0, 15}, {-1, 20}}) {
            h.set(rock[0], STEP, rock[1], "sandstone");
            h.set(rock[0], STEP, rock[1] + 1, "sandstone_slab");
        }
    }

    /** 가운데 쇄석기. 밑은 뚫려 있고 위 발판에서 두 벨트가 갈라진다. */
    private void crusher() {
        c.fill(-8, STEP - 1, -5, 7, STEP - 1, 4, "smooth_stone");
        c.fill(-8, STEP - 1, -5, 7, STEP - 1, -5, "yellow_terracotta");
        c.fill(-8, STEP - 1, 4, 7, STEP - 1, 4, "yellow_terracotta");
        for (int x : new int[] {-8, -3, 2, 7}) {
            for (int z : new int[] {-5, 4}) {
                c.fill(x, 0, z, x, STEP - 2, z, STEEL);
            }
        }
        // 깔때기. 위로 갈수록 넓어진다.
        for (int y = 0; y < 5; y++) {
            int r = 1 + (y + 1) / 2;
            c.fill(-1 - r, STEP + 2 + y, -r - 1, r, STEP + 2 + y, r, y == 4 ? STEEL : "yellow_terracotta");
            if (y > 1) {
                c.clear(-r, STEP + 2 + y, -r, r - 1, STEP + 2 + y, r - 1);
                c.fill(-r, STEP + 2, -r, r - 1, STEP + 2, r - 1, "yellow_terracotta");
            }
        }
        c.fill(-2, STEP, -2, 1, STEP + 1, 1, "gray_concrete");
        for (int x : new int[] {-4, 3}) {
            for (int z : new int[] {-4, 3}) {
                c.fill(x, STEP, z, x, STEP + 5, z, STEEL);
            }
        }
        for (int turn : new int[] {0, 2}) {
            Canvas h = turn == 0 ? c : c.at(-1, 0, -1, 2);
            Parts.openStairs(h, -12, 0, -2, 1, STEP, "polished_andesite");
            Parts.rail(h, -8, STEP, 2, -8, 4);
            Parts.rail(h, -8, STEP, 4, -4, 4);
            Parts.rail(h, 2, STEP, 4, 7, 4);
        }
        c.glow(-7, 1, -3, 6, 3, 5, 9);
    }

    public List<Location> north() {
        return List.of(c.spot(-6, 8, -44, 0), c.spot(4, 8, -44, 0), c.spot(-3, 8, -46, 0), c.spot(1, 8, -46, 0));
    }

    public List<Location> south() {
        return List.of(c.spot(5, 8, 43, 180), c.spot(-5, 8, 43, 180), c.spot(2, 8, 45, 180),
                c.spot(-2, 8, 45, 180));
    }

    public Location middle() {
        return c.spot(0, 16, 12, 180);
    }
}

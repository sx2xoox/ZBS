package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;

/**
 * 구도심 골목 코너. 동서 126칸, 남북 116칸.
 *
 * <p>길은 넷이다. 큰길 교차로, 건물 뒤를 도는 골목, 주차장, 상가 안 계단을 거쳐 옥상으로 가는 길.
 */
public final class OldTown {

    private static final String ROAD = "gray_concrete";
    private static final String WALK = "polished_andesite";
    private static final int X = 63;
    private static final int Z = 58;
    private static final int STOREY = 5;

    private final Canvas c;

    public OldTown(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        ground();
        border();
        // 북서 상가와 남동 상가는 들어갈 수 있고 옥상까지 오른다.
        shop(c.at(-37, 0, -12, 0), "bricks", "white_concrete", "orange", "신흥 철물", "당구장");
        shop(c.at(36, 0, 11, 2), "calcite", "stone_bricks", "green", "중앙 상회", "다방");
        // 북동 상가
        shop(c.at(12, 0, -12, 0), "white_terracotta", "bricks", "cyan", "명성 사진관", "한의원");
        parking(c);
        bridges();
        street();
        alleys();
        Parts.seal(c, -X - 1, -Z - 1, X, Z, -1, 26);
    }

    private void ground() {
        c.fill(-X, -3, -Z, X - 1, -2, Z - 1, "stone");
        c.fill(-X, -1, -Z, X - 1, -1, Z - 1, "stone_bricks");
        // 인도, 그 안쪽 차도
        c.fill(-X, -1, -10, X - 1, -1, 9, WALK);
        c.fill(-9, -1, -Z, 8, -1, Z - 1, WALK);
        c.fill(-X, -1, -6, X - 1, -1, 5, ROAD);
        c.fill(-6, -1, -Z, 5, -1, Z - 1, ROAD);
        for (int x = -X + 2; x < X - 2; x += 6) {
            if (Math.abs(x) > 9) {
                c.fill(x, -1, -1, x + 2, -1, 0, "white_concrete");
            }
        }
        for (int z = -Z + 2; z < Z - 2; z += 6) {
            if (Math.abs(z) > 9) {
                c.fill(-1, -1, z, 0, -1, z + 2, "white_concrete");
            }
        }
        // 횡단보도 넷
        for (int i = -5; i <= 4; i += 2) {
            c.fill(-9, -1, i, -7, -1, i, "white_concrete");
            c.fill(6, -1, i, 8, -1, i, "white_concrete");
            c.fill(i, -1, -9, i, -1, -7, "white_concrete");
            c.fill(i, -1, 6, i, -1, 8, "white_concrete");
        }
    }

    /** 맵을 두르는 건물 벽. 들어갈 수 없다. */
    private void border() {
        String[] skins = {"light_gray_concrete", "bricks", "white_terracotta", "calcite", "stone_bricks"};
        int[][] north = {{-63, -40, 13}, {-39, -20, 10}, {-19, -10, 15}, {9, 24, 11}, {25, 40, 14}, {41, 62, 10}};
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < north.length; i++) {
                int[] b = north[i];
                Canvas f = side == 0 ? c.at(0, 0, -Z + 3, 0) : c.at(-1, 0, Z - 4, 2);
                facade(f, b[0], b[1], b[2], skins[(i + side * 2) % skins.length], i % 2 == 0);
            }
        }
        int[][] ends = {{-55, -29, 12}, {-28, -11, 14}, {10, 27, 10}, {28, 54, 13}};
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < ends.length; i++) {
                Canvas f = side == 0 ? c.at(-X + 3, 0, 0, 3) : c.at(X - 4, 0, 0, 1);
                facade(f, ends[i][0], ends[i][1], ends[i][2], skins[(i + 1 + side) % skins.length], i % 2 == 1);
            }
        }
        // 길 끝은 공사 가림막으로 막는다.
        for (int side : new int[] {0, 1, 2, 3}) {
            boolean avenue = side % 2 == 1;
            Canvas f = switch (side) {
                case 0 -> c.at(0, 0, -Z + 1, 0);
                case 1 -> c.at(X - 2, 0, 0, 1);
                case 2 -> c.at(-1, 0, Z - 2, 2);
                default -> c.at(-X + 1, 0, 0, 3);
            };
            int half = avenue ? 12 : 11;
            f.fill(-half, 0, 0, half, 4, 0, "white_concrete");
            f.fill(-half, 1, 0, half, 1, 0, "orange_terracotta");
            for (int x = -half; x <= half; x += 5) {
                f.fill(x, 0, 0, x, 5, 0, "polished_deepslate");
            }
        }
    }

    /** 창이 한 칸 들어간 앞면. 두께 3칸, 정면은 z=0이다. */
    private static void facade(Canvas f, int x0, int x1, int height, String skin, boolean shutters) {
        f.fill(x0, 0, -3, x1, height, 0, skin);
        f.fill(x0, 0, 0, x1, 0, 0, "polished_andesite");
        f.fill(x0, height + 1, -3, x1, height + 1, 0, "smooth_stone_slab");
        for (int y = 5; y + 2 <= height; y += 4) {
            for (int x = x0 + 2; x + 1 < x1; x += 4) {
                f.clear(x, y, 0, x + 1, y + 1, 0);
                f.fill(x, y, -1, x + 1, y + 1, -1, "gray_stained_glass");
                f.fill(x, y - 1, 1, x + 1, y - 1, 1, "smooth_stone_slab[type=top]");
            }
            f.fill(x0, y + 3, 0, x1, y + 3, 0, "polished_andesite");
        }
        for (int x = x0 + 2; x + 3 < x1; x += 7) {
            f.fill(x, 1, 0, x + 3, 2, 0, shutters ? "light_gray_terracotta" : "gray_stained_glass");
            f.fill(x, 3, 1, x + 3, 3, 1, shutters ? "green_terracotta" : "orange_terracotta");
        }
    }

    /**
     * 들어갈 수 있는 2층 상가. 폭 25(x), 깊이 23(-z), 정면은 z=0이다. 1층은 앞뒤와 옆으로 문이 넷,
     * 계단이 둘 있고 옥상은 난간을 두른다.
     */
    private static void shop(Canvas s, String skin, String trim, String color, String first, String second) {
        int w = 24;
        int d = -22;
        for (int floor = 0; floor < 2; floor++) {
            int y = floor * STOREY;
            s.walls(0, y, d, w, y + STOREY - 2, 0, skin);
            s.fill(0, y + STOREY - 1, d, w, y + STOREY - 1, 0, trim);
            s.fill(1, y + STOREY - 1, d + 1, w - 1, y + STOREY - 1, -1, "smooth_stone");
            for (int x = 5; x < w; x += 7) {
                for (int z = -5; z > d; z -= 6) {
                    s.fill(x, y + STOREY - 1, z, x + 1, y + STOREY - 1, z, "sea_lantern");
                }
            }
        }
        s.fill(1, -1, d + 1, w - 1, -1, -1, "spruce_planks");
        // 모서리 기둥
        for (int x : new int[] {0, w}) {
            for (int z : new int[] {d, 0}) {
                s.fill(x, 0, z, x, STOREY * 2 - 1, z, trim);
            }
        }
        // 1층 문: 앞 둘, 뒤 하나, 옆 둘
        s.clear(3, 0, 0, 5, 2, 0);
        s.clear(18, 0, 0, 20, 2, 0);
        s.clear(11, 0, d, 13, 2, d);
        s.clear(0, 0, -16, 0, 2, -14);
        s.clear(w, 0, -9, w, 2, -7);
        // 1층 진열창. 아래 한 칸만 막는다.
        for (int x : new int[] {8, 13}) {
            s.clear(x, 1, 0, x + 2, 2, 0);
        }
        // 2층 창. 넘어 다닐 수 있게 뚫려 있다.
        for (int x = 3; x < w - 1; x += 5) {
            s.clear(x, STOREY + 1, 0, x + 1, STOREY + 2, 0);
            s.fill(x, STOREY, 1, x + 1, STOREY, 1, "smooth_stone_slab[type=top]");
            s.clear(x, STOREY + 1, d, x + 1, STOREY + 2, d);
        }
        for (int z = -18; z < -2; z += 6) {
            s.clear(0, STOREY + 1, z, 0, STOREY + 2, z + 1);
            s.clear(w, STOREY + 1, z, w, STOREY + 2, z + 1);
        }
        // 차양과 간판
        s.fill(2, 3, 1, 21, 3, 1, color + "_terracotta");
        s.fill(2, 3, 2, 21, 3, 2, "smooth_stone_slab[type=top]");
        s.fill(2, 4, 2, 11, 4, 2, "smooth_quartz");
        s.text(7, 4, 3.05, 4, 0x262925, first);
        s.fill(1, STOREY + 4, 1, 10, STOREY + 4, 1, color + "_terracotta");
        s.text(6, STOREY + 4.1, 2.1, 4, 0xEDE7D6, second);
        // 1층 → 2층, 2층 → 옥상. 서로 반대쪽 벽에 있다.
        s.clear(3, STOREY - 1, d + 1, 8, STOREY - 1, d + 3);
        Parts.openStairs(s, 4, 0, d + 1, d + 3, STOREY, "polished_andesite");
        s.fill(3, STOREY, d + 4, 8, STOREY, d + 4, "iron_bars");
        s.clear(14, STOREY * 2 - 1, -4, 19, STOREY * 2 - 1, -2);
        Parts.openStairs(s, 15, STOREY, -4, -2, STOREY, "polished_andesite");
        // 1층 판매대
        s.fill(9, 0, -6, 15, 0, -6, "stripped_spruce_wood");
        s.fill(9, 1, -6, 15, 1, -6, "spruce_slab");
        s.fill(5, 0, -12, 5, 1, -9, "white_concrete");
        s.fill(18, 0, -18, 18, 1, -13, "white_concrete");
        s.fill(10, 0, -15, 14, 1, -14, "white_concrete");
        // 2층 칸막이와 탁자
        s.fill(12, STOREY, -21, 12, STOREY + 3, -15, trim);
        s.clear(12, STOREY, -18, 12, STOREY + 2, -17);
        for (int[] at : new int[][] {{4, -8}, {17, -12}, {4, -14}}) {
            s.fill(at[0], STOREY, at[1], at[0] + 3, STOREY, at[1] + 1, "green_terracotta");
        }
        // 옥상
        int top = STOREY * 2;
        s.walls(0, top, d, w, top, 0, trim);
        s.fill(4, top, -14, 7, top + 1, -11, "light_gray_terracotta");
        s.fill(4, top + 2, -14, 7, top + 2, -11, "smooth_stone_slab");
        s.fill(17, top, -17, 20, top + 2, -14, "yellow_terracotta");
        s.fill(11, top, -9, 13, top + 1, -9, trim);
    }

    /** 남서쪽 주차장. 차와 낮은 담이 엄폐물이다. */
    private static void parking(Canvas c) {
        c.fill(-41, -1, 11, -11, -1, 39, ROAD);
        for (int x = -41; x <= -11; x += 6) {
            c.fill(x, -1, 13, x, -1, 19, "white_concrete");
            c.fill(x, -1, 31, x, -1, 37, "white_concrete");
        }
        String[] paints = {"red_terracotta", "white_concrete", "cyan_terracotta", "yellow_terracotta",
            "light_gray_concrete"};
        int[][] spots = {{-38, 13, 1}, {-26, 20, 3}, {-14, 13, 1}, {-32, 38, 3}, {-20, 31, 1}, {-31, 25, 0},
            {-17, 25, 2}};
        for (int i = 0; i < spots.length; i++) {
            Parts.car(c.at(spots[i][0], 0, spots[i][1], spots[i][2]), paints[i % paints.length]);
        }
        // 길가 담. 두 군데가 트여 있다.
        for (int[] wall : new int[][] {{-41, 10, -33, 10}, {-28, 10, -21, 10}, {-16, 10, -11, 10}, {-10, 11, -10, 18},
            {-10, 24, -10, 31}, {-10, 36, -10, 39}}) {
            c.fill(wall[0], 0, wall[1], wall[2], 1, wall[3], "bricks");
            c.fill(wall[0], 2, wall[1], wall[2], 2, wall[3], "smooth_stone_slab");
        }
        // 관리실. 안이 비어 있고 문이 둘이다.
        c.walls(-41, 0, 21, -37, 3, 26, "white_concrete");
        c.fill(-41, 4, 21, -37, 4, 26, "green_terracotta");
        c.clear(-37, 0, 23, -37, 2, 24);
        c.clear(-40, 0, 26, -38, 2, 26);
        c.clear(-37, 1, 21, -38, 2, 21);
        // 차고 지붕. 위로 올라가 옥상 길과 이어진다.
        c.fill(-41, 4, 34, -26, 4, 39, "smooth_stone");
        c.fill(-41, 4, 33, -26, 4, 33, "orange_terracotta");
        for (int x : new int[] {-41, -34, -27}) {
            c.fill(x, 0, 34, x + 1, 3, 34, "polished_deepslate");
        }
        Parts.openStairs(c, -25 - 5, 0, 40, 42, STOREY, "polished_andesite");
        c.fill(-25, 4, 40, -24, 4, 42, "smooth_stone");
        c.fill(-26, 4, 39, -24, 4, 39, "smooth_stone");
    }

    /** 옥상끼리, 2층끼리 잇는 다리. */
    private void bridges() {
        int top = STOREY * 2;
        // 북쪽 길 위: 북서 상가 옥상 ↔ 북동 상가 옥상
        c.fill(-13, top - 1, -24, 12, top - 1, -22, "smooth_stone");
        c.clear(-13, top, -24, -13, top, -22);
        c.clear(12, top, -24, 12, top, -22);
        Parts.rail(c, -12, top, -25, 11, -25);
        c.fill(-12, top - 1, -25, 11, top - 1, -25, "polished_andesite");
        c.fill(-2, top, -22, 1, top, -22, "waxed_cut_copper");
        // 큰길 위 육교: 북동 상가 2층 ↔ 남동 상가 2층
        c.fill(28, STOREY - 1, -11, 31, STOREY - 1, 10, "smooth_stone");
        c.clear(28, STOREY, -12, 31, STOREY + 2, -12);
        c.clear(28, STOREY, 11, 31, STOREY + 2, 11);
        Parts.rail(c, 27, STOREY, -11, 27, 10);
        Parts.rail(c, 32, STOREY, -11, 32, 10);
        c.fill(27, STOREY - 1, -11, 27, STOREY - 1, 10, "green_terracotta");
        c.fill(32, STOREY - 1, -11, 32, STOREY - 1, 10, "green_terracotta");
        c.fill(28, STOREY, -1, 29, STOREY, 0, "waxed_cut_copper");
        for (int x : new int[] {27, 32}) {
            for (int z : new int[] {-7, 6}) {
                c.fill(x, 0, z, x, STOREY - 2, z, "polished_deepslate");
            }
        }
    }

    private void street() {
        Parts.car(c.at(-50, 0, 2, 0), "white_concrete");
        Parts.car(c.at(49, 0, -3, 2), "green_terracotta");
        Parts.car(c.at(-34, 0, -5, 0), "yellow_terracotta");
        Parts.car(c.at(-18, 0, 4, 2), "white_concrete");
        Parts.car(c.at(17, 0, -4, 0), "red_terracotta");
        Parts.car(c.at(45, 0, 4, 2), "cyan_terracotta");
        Parts.car(c.at(3, 0, 22, 1), "light_gray_concrete");
        Parts.car(c.at(-3, 0, -24, 3), "red_terracotta");
        // 교차로 한가운데 넘어진 버스. 속으로 지나갈 수 있다.
        c.fill(-6, 0, -2, 5, 3, 1, "green_terracotta");
        c.clear(-6, 0, -1, 5, 2, 0);
        c.fill(-6, 3, -1, 5, 3, 0, "white_concrete");
        for (int x : new int[] {-4, 0, 3}) {
            c.fill(x, 1, -2, x + 1, 2, -2, "gray_stained_glass");
            c.fill(x, 1, 1, x + 1, 2, 1, "gray_stained_glass");
        }
        c.clear(-2, 0, 1, -1, 2, 1);
        c.clear(2, 0, -2, 2, 2, -2);
        Parts.barrier(c, -46, -8, -46, -4);
        Parts.barrier(c, 45, 3, 45, 7);
        Parts.barrier(c, -26, 7, -23, 7);
        Parts.barrier(c, 22, -8, 25, -8);
        Parts.barrier(c, -4, -38, -1, -38);
        Parts.barrier(c, 0, 37, 3, 37);
        for (int[] at : new int[][] {{-41, -8}, {-12, 8}, {13, -8}, {40, 8}, {-8, -30}, {7, 30}}) {
            c.fill(at[0], 0, at[1], at[0], 5, at[1], "polished_deepslate");
            c.set(at[0], 6, at[1], "sea_lantern");
        }
        // 버스 정류장
        c.fill(-44, 0, 9, -40, 2, 9, "gray_stained_glass");
        c.fill(-44, 3, 8, -40, 3, 9, "smooth_stone_slab");
        c.fill(-43, 0, 8, -41, 0, 8, "spruce_stairs[facing=south]");
    }

    /** 건물 뒤와 옆 골목의 엄폐물. */
    private void alleys() {
        for (int[] at : new int[][] {{-34, -39, 2}, {-18, -43, 3}, {18, -38, 2}, {33, -43, 3}, {42, -28, 2},
            {42, 24, 2}, {30, 40, 2}, {16, 38, 3}, {-46, -22, 2}, {-47, 30, 2}, {-46, -36, 2}, {47, -14, 2}}) {
            Parts.crate(c, at[0], at[1], at[2], 2);
        }
        Parts.barrier(c, -27, -41, -24, -41);
        Parts.barrier(c, 24, -40, 27, -40);
        Parts.barrier(c, 45, -38, 45, -34);
        Parts.barrier(c, 44, 34, 47, 34);
        Parts.barrier(c, 22, 43, 26, 43);
        Parts.barrier(c, -48, 14, -45, 14);
        // 바깥 골목. 화단과 좌판이 긴 시선을 끊는다.
        for (int[] bed : new int[][] {{-53, -30}, {-53, 20}, {51, -24}, {51, 32}}) {
            c.fill(bed[0], 0, bed[1], bed[0] + 2, 0, bed[1] + 5, "bricks");
            c.fill(bed[0] + 1, 0, bed[1] + 1, bed[0] + 1, 0, bed[1] + 4, "podzol");
            c.fill(bed[0] + 1, 1, bed[1] + 1, bed[0] + 1, 1, bed[1] + 4, "azalea_leaves");
        }
        for (int[] stall : new int[][] {{-32, -50}, {28, -50}, {-34, 47}, {26, 48}}) {
            c.fill(stall[0], 0, stall[1], stall[0] + 4, 0, stall[1] + 1, "stripped_spruce_wood");
            for (int x : new int[] {stall[0], stall[0] + 4}) {
                c.fill(x, 1, stall[1], x, 2, stall[1], "spruce_fence");
            }
            for (int x = 0; x < 5; x++) {
                c.fill(stall[0] + x, 3, stall[1] - 1, stall[0] + x, 3, stall[1] + 2,
                        x % 2 == 0 ? "smooth_quartz_slab" : "waxed_cut_copper_slab");
            }
        }
        Parts.crate(c, -44, -50, 3, 2);
        Parts.crate(c, 41, 48, 3, 2);
        Parts.barrier(c, -52, -14, -49, -14);
        Parts.barrier(c, 48, 14, 51, 14);
        Parts.drums(c, -42, -30, "cyan");
        Parts.drums(c, 40, -20, "red");
        Parts.drums(c, 40, 30, "yellow");
        for (int[] at : new int[][] {{-44, -26}, {44, -26}, {44, 28}, {-44, 28}, {-25, -45}, {25, -45}, {25, 44},
            {-25, 45}}) {
            c.fill(at[0], 0, at[1], at[0], 3, at[1], "polished_deepslate");
            c.set(at[0], 4, at[1], "sea_lantern");
        }
    }

    public List<Location> west() {
        return List.of(c.spot(-58, 0, -4, -90), c.spot(-58, 0, 3, -90), c.spot(-56, 0, -9, -90),
                c.spot(-56, 0, 8, -90));
    }

    public List<Location> east() {
        return List.of(c.spot(57, 0, 3, 90), c.spot(57, 0, -4, 90), c.spot(55, 0, 8, 90),
                c.spot(55, 0, -9, 90));
    }

    public Location middle() {
        return c.spot(0, 9, 8, 180);
    }
}

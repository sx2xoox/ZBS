package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;

/**
 * 지하 전철역 승강장. 동서 122칸, 남북 98칸.
 *
 * <p>길은 셋이다. 가운데 선로와 객차 안, 양쪽 승강장과 그 위 2층 회랑, 벽 너머 기계실과 상가.
 * 양 끝의 비상 연결 통로가 셋을 잇는다. 승강장 바닥이 y=0, 선로 바닥이 y=-2다.
 */
public final class Subway {

    private static final String WALL = "light_gray_concrete";
    private static final String TILE = "smooth_quartz";
    private static final String FLOOR = "polished_andesite";
    private static final String CEILING = "light_gray_terracotta";
    private static final String ACCENT = "orange_terracotta";
    private static final String LAMP = "sea_lantern";
    private static final String ALARM = "waxed_copper_bulb[lit=true]";
    private static final int WEST = -61;
    private static final int EAST = 60;
    private static final int GALLERY = 6;
    private static final int ROOF = 11;

    private final Canvas c;

    public Subway(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        shell();
        tracks();
        train(-34, -7, 3);
        train(-6, 2, 3);
        platforms();
        gallery();
        ends();
        machineRooms();
        arcade();
        signs();
        c.glow(WEST + 3, 4, -46, EAST - 2, 46, 5, 15);
        c.glow(WEST + 3, 9, -17, EAST - 2, 17, 5, 14);
    }

    private void shell() {
        c.fill(WEST, -3, -49, EAST, -1, 48, FLOOR);
        c.fill(WEST, 0, -49, EAST, ROOF, 48, WALL);
        // 승강장이 있는 큰 방
        c.clear(WEST + 1, 0, -20, EAST - 1, ROOF - 1, 19);
        c.fill(WEST + 1, ROOF, -20, EAST - 1, ROOF, 19, CEILING);
        for (int z : new int[] {-21, 20}) {
            c.fill(WEST + 1, 0, z, EAST - 1, 3, z, TILE);
            c.fill(WEST + 1, 4, z, EAST - 1, 4, z, ACCENT);
        }
        // 천장 들보와 등
        for (int x = -56; x <= 56; x += 8) {
            c.fill(x, ROOF - 1, -20, x, ROOF - 1, 19, "polished_deepslate");
        }
        for (int z : new int[] {-12, 0, 11}) {
            Parts.lamps(c, -60, 52, 8, ROOF, z, LAMP);
        }
    }

    private void tracks() {
        c.clear(WEST + 9, -2, -7, EAST - 9, -1, 6);
        c.fill(WEST + 9, -3, -7, EAST - 9, -3, 6, "gravel");
        for (int start : new int[] {-7, 2}) {
            for (int x = WEST + 9; x <= EAST - 9; x++) {
                if (x % 2 == 0) {
                    c.fill(x, -3, start, x, -3, start + 4, "dark_oak_planks");
                }
                c.set(x, -2, start + 1, "rail[shape=east_west]");
                c.set(x, -2, start + 3, "rail[shape=east_west]");
            }
        }
        // 두 선로 사이 기둥. 사이로 건너다닌다.
        for (int x = -49; x <= 49; x += 7) {
            c.fill(x, -2, -1, x + 1, ROOF - 1, 0, WALL);
            c.fill(x, 0, -1, x + 1, 0, 0, ACCENT);
        }
        // 선로에서 승강장으로 오르는 계단. 양쪽 가장자리에 넷씩.
        for (int x : new int[] {-40, -14, 13, 38}) {
            for (int[] side : new int[][] {{-8, 2}, {7, 0}}) {
                Canvas step = c.at(x, 0, side[0], side[1]);
                for (int w = 0; w < 3; w++) {
                    step.clear(w, -2, 0, w, -1, 0);
                    step.set(w, -2, 0, "polished_andesite_stairs[facing=south]");
                    step.clear(w, -1, 1, w, -1, 1);
                    step.set(w, -1, 1, "polished_andesite_stairs[facing=south]");
                    step.set(w, -2, 1, FLOOR);
                }
            }
        }
    }

    /** 멈춰 선 전동차. 문이 모두 열려 있어 속으로 지나다닌다. 바닥이 승강장과 같은 높이다. */
    private void train(int x0, int z0, int cars) {
        for (int car = 0; car < cars; car++) {
            Canvas t = c.at(x0 + car * 14, 0, z0, 0);
            t.fill(0, -2, 1, 12, -2, 3, "polished_deepslate");
            t.fill(0, -1, 0, 12, -1, 4, "smooth_stone");
            t.fill(0, 0, 0, 12, 3, 4, "white_concrete");
            t.fill(0, 0, 0, 12, 0, 0, ACCENT);
            t.fill(0, 0, 4, 12, 0, 4, ACCENT);
            t.clear(0, 0, 1, 12, 2, 3);
            t.fill(0, 4, 1, 12, 4, 3, "smooth_stone_slab");
            t.fill(0, 3, 2, 12, 3, 2, LAMP);
            for (int z : new int[] {0, 4}) {
                for (int x : new int[] {2, 6, 10}) {
                    t.clear(x, 0, z, x + 1, 2, z);
                }
                for (int x : new int[] {4, 8}) {
                    t.fill(x, 1, z, x + 1, 1, z, "gray_stained_glass");
                }
                t.set(0, 1, z, "gray_stained_glass");
                t.set(12, 1, z, "white_concrete");
            }
            // 긴 의자. 문 사이에만 있다.
            for (int x : new int[] {4, 8}) {
                t.fill(x, 0, 1, x + 1, 0, 1, "waxed_cut_copper_stairs[facing=north]");
                t.fill(x, 0, 3, x + 1, 0, 3, "waxed_cut_copper_stairs[facing=south]");
            }
            if (car < cars - 1) {
                t.fill(13, -1, 1, 13, -1, 3, "polished_deepslate");
                t.fill(13, 3, 1, 13, 3, 3, "polished_deepslate");
                t.fill(13, 0, 0, 13, 3, 0, "black_concrete");
                t.fill(13, 0, 4, 13, 3, 4, "black_concrete");
            }
        }
        // 운전실 쪽 끝벽
        for (int x : new int[] {x0 - 1, x0 + cars * 14 - 1}) {
            c.fill(x, -1, z0, x, 3, z0 + 4, "white_concrete");
            c.fill(x, 1, z0 + 1, x, 2, z0 + 3, "gray_stained_glass");
            c.fill(x, 0, z0, x, 0, z0 + 4, ACCENT);
        }
    }

    private void platforms() {
        for (int side : new int[] {0, 2}) {
            // 북쪽 승강장은 남쪽을 돌려서 짓는다. 180도 돌면 한 칸 밀린다.
            Canvas p = side == 0 ? c : c.at(-1, 0, -1, 2);
            p.fill(WEST + 9, -1, 7, EAST - 9, -1, 7, "polished_diorite");
            p.fill(WEST + 9, -1, 8, EAST - 9, -1, 8, "yellow_terracotta");
            for (int x = -38; x <= 38; x += 15) {
                pillar(p, x, 10);
            }
            kiosk(p, -25, 11);
            kiosk(p, 19, 11);
            for (int x : new int[] {-32, -3, 27}) {
                bench(p, x, 17);
            }
            vending(p, -12, 19);
            vending(p, 8, 19);
            Parts.crate(p, 38, 13, 2, 2);
            Parts.crate(p, -44, 12, 2, 2);
            Parts.barrier(p, 46, 10, 46, 13);
            bench(p, -50, 17);
            Parts.crate(p, -49, 8, 2, 2);
            Parts.barrier(p, 3, 10, 6, 10);
            Parts.barrier(p, -16, 14, -16, 17);
        }
    }

    private static void pillar(Canvas p, int x, int z) {
        p.fill(x, 0, z, x + 1, GALLERY - 1, z + 1, TILE);
        p.fill(x, 1, z, x + 1, 1, z + 1, ACCENT);
        p.fill(x, GALLERY, z, x + 1, ROOF - 1, z + 1, TILE);
    }

    /** 승강장 매점. 앞뒤로 창이 뚫려 있고 안을 지나갈 수 있다. */
    private static void kiosk(Canvas p, int x, int z) {
        p.fill(x, 0, z, x + 5, 3, z + 3, "waxed_cut_copper");
        p.fill(x, 0, z, x + 5, 0, z + 3, "polished_deepslate");
        p.clear(x + 1, 0, z + 1, x + 4, 2, z + 2);
        p.clear(x + 1, 1, z, x + 4, 2, z);
        p.clear(x + 1, 1, z + 3, x + 4, 2, z + 3);
        p.clear(x, 0, z + 1, x, 2, z + 1);
        p.clear(x + 5, 0, z + 2, x + 5, 2, z + 2);
        p.fill(x + 2, 3, z + 1, x + 3, 3, z + 2, LAMP);
    }

    private static void bench(Canvas p, int x, int z) {
        p.fill(x, 0, z, x + 3, 0, z, "spruce_stairs[facing=south]");
        p.fill(x, 0, z + 1, x + 3, 1, z + 1, "smooth_stone");
    }

    private static void vending(Canvas p, int x, int z) {
        p.fill(x, 0, z, x + 1, 2, z, "red_concrete");
        p.fill(x + 2, 0, z, x + 2, 2, z, "cyan_terracotta");
        p.set(x, 1, z, LAMP);
        p.set(x + 2, 1, z, LAMP);
    }

    /** 2층 회랑. 두 승강장 위를 따라가고 가운데 개찰구 다리로 이어진다. */
    private void gallery() {
        for (int side : new int[] {0, 2}) {
            Canvas p = side == 0 ? c : c.at(-1, 0, -1, 2);
            p.fill(WEST + 9, GALLERY - 1, 14, EAST - 9, GALLERY - 1, 19, "smooth_stone");
            p.fill(WEST + 9, GALLERY - 1, 13, EAST - 9, GALLERY - 1, 13, ACCENT);
            Parts.rail(p, WEST + 9, GALLERY, 13, EAST - 9, 13);
            Parts.lamps(p, -40, 40, 10, GALLERY - 1, 16, ALARM);
            // 승강장에서 오르는 계단 둘. 난간을 끊고 벽 쪽에 붙인다.
            for (int x : new int[] {-24, 24}) {
                p.clear(x - 6, GALLERY - 1, 17, x - 1, GALLERY - 1, 19);
                Parts.openStairs(p, x - 6, 0, 17, 19, GALLERY, "polished_andesite");
                Parts.rail(p, x - 6, GALLERY, 16, x - 1, 16);
            }
            // 회랑의 엄폐물
            for (int x : new int[] {-38, -12, 12, 36}) {
                p.fill(x, GALLERY, 16, x + 2, GALLERY, 16, "cyan_terracotta");
                p.fill(x, GALLERY + 1, 16, x + 2, GALLERY + 1, 16, "polished_andesite_slab");
            }
        }
        // 개찰구 다리
        c.fill(-8, GALLERY - 1, -13, 7, GALLERY - 1, 12, "smooth_stone");
        c.fill(-8, GALLERY - 1, -13, -8, GALLERY - 1, 12, ACCENT);
        c.fill(7, GALLERY - 1, -13, 7, GALLERY - 1, 12, ACCENT);
        c.clear(-7, GALLERY, -14, 6, GALLERY, -14);
        c.clear(-7, GALLERY, 13, 6, GALLERY, 13);
        Parts.rail(c, -8, GALLERY, -13, -8, 12);
        Parts.rail(c, 7, GALLERY, -13, 7, 12);
        for (int x = -6; x <= 5; x += 3) {
            c.fill(x, GALLERY, -2, x, GALLERY, 1, "polished_deepslate");
            c.set(x, GALLERY + 1, -2, "waxed_cut_copper_slab");
            c.set(x, GALLERY + 1, 1, "waxed_cut_copper_slab");
        }
        // 역무실 상자 둘이 다리의 긴 시선을 끊는다.
        for (int z : new int[] {-10, 7}) {
            c.fill(-3, GALLERY, z, 2, GALLERY + 2, z + 2, TILE);
            c.fill(-3, GALLERY + 1, z, 2, GALLERY + 1, z + 2, "gray_stained_glass");
            c.fill(-3, GALLERY + 3, z, 2, GALLERY + 3, z + 2, "smooth_stone_slab");
        }
    }

    /** 양 끝의 비상 연결 통로. 시작 위치이며 네 갈래로 나간다. */
    private void ends() {
        for (int x : new int[] {WEST + 9, EAST - 9}) {
            c.fill(x, 0, -20, x, ROOF - 1, 19, WALL);
            c.fill(x, 0, -20, x, 0, 19, ACCENT);
            for (int[] gate : new int[][] {{-18, -14}, {-11, -9}, {-3, 2}, {8, 10}, {13, 17}}) {
                c.clear(x, 0, gate[0], x, 3, gate[1]);
            }
            // 회랑으로 나가는 문
            c.clear(x, GALLERY, -18, x, GALLERY + 2, -16);
            c.clear(x, GALLERY, 15, x, GALLERY + 2, 17);
        }
        for (int turn : new int[] {0, 2}) {
            Canvas e = turn == 0 ? c : c.at(-1, 0, -1, 2);
            // 2층 발판과 계단
            e.fill(WEST + 1, GALLERY - 1, 11, WEST + 8, GALLERY - 1, 19, "smooth_stone");
            e.fill(WEST + 1, GALLERY - 1, -20, WEST + 8, GALLERY - 1, -12, "smooth_stone");
            Parts.rail(e, WEST + 4, GALLERY, 11, WEST + 8, 11);
            Parts.rail(e, WEST + 4, GALLERY, -12, WEST + 8, -12);
            Canvas up = e.at(WEST + 1, 0, 5, 1);
            Parts.openStairs(up, 0, 0, -2, 0, GALLERY, "polished_andesite");
            Canvas down = e.at(WEST + 3, 0, -6, 3);
            Parts.openStairs(down, 0, 0, -2, 0, GALLERY, "polished_andesite");
            e.fill(WEST + 5, -3, -3, WEST + 9, -1, 2, "smooth_stone");
            for (int z : new int[] {-16, 0, 15}) {
                e.set(WEST + 5, GALLERY - 1, z == 0 ? 12 : z, ALARM);
            }
            // 선로로 내려가는 경사
            for (int z = -3; z <= 2; z++) {
                e.clear(WEST + 10, -1, z, WEST + 11, -1, z);
                e.clear(WEST + 11, -2, z, WEST + 11, -2, z);
                e.set(WEST + 10, -1, z, "polished_andesite_stairs[facing=west]");
                e.set(WEST + 10, -2, z, FLOOR);
                e.set(WEST + 11, -2, z, "polished_andesite_stairs[facing=west]");
            }
            // 벽 너머 방으로 가는 문
            for (int z : new int[] {-21, 20}) {
                e.clear(WEST + 3, 0, z - (z < 0 ? 1 : 0), WEST + 5, 2, z + (z < 0 ? 0 : 1));
            }
        }
    }

    /** 북쪽 벽 너머 기계실. 세 방이 이어지고 승강장으로 문이 다섯 난다. */
    private void machineRooms() {
        room(-60, -48, -20, -23);
        room(-18, -48, 17, -23);
        room(19, -48, 59, -23);
        for (int x : new int[] {-19, 18}) {
            c.clear(x, 0, -41, x, 2, -39);
            c.clear(x, 0, -28, x, 2, -26);
        }
        for (int x : new int[] {-38, -26, -4, 21, 36}) {
            c.clear(x, 0, -22, x + 2, 2, -21);
        }
        // 발전기 두 줄
        for (int x : new int[] {-46, -34}) {
            for (int z : new int[] {-40, -31}) {
                c.fill(x, 0, z, x + 6, 1, z + 3, "green_terracotta");
                c.fill(x + 1, 2, z + 1, x + 5, 2, z + 2, "polished_deepslate");
                c.fill(x + 6, 0, z, x + 6, 2, z + 3, "waxed_cut_copper");
                c.fill(x + 3, 3, z + 1, x + 3, 5, z + 1, "polished_deepslate");
            }
        }
        // 넓어진 바깥쪽 통로의 배전반과 배관 묶음
        c.fill(-58, 0, -38, -56, 2, -30, "light_gray_terracotta");
        c.fill(-55, 1, -37, -55, 1, -31, "polished_deepslate");
        c.fill(-30, 0, -47, -24, 0, -46, "waxed_cut_copper");
        c.fill(-29, 1, -47, -25, 1, -47, "waxed_cut_copper");
        c.fill(-9, 0, -47, -5, 1, -47, "smooth_stone");
        c.fill(4, 0, -47, 8, 1, -47, "smooth_stone");
        Parts.crate(c, 54, -46, 3, 2);
        Parts.crate(c, 55, -30, 2, 2);
        Parts.crate(c, 33, -47, 2, 2);
        // 물탱크와 배관
        for (int x : new int[] {-13, 7}) {
            c.fill(x, 0, -38, x + 4, 3, -34, "cyan_terracotta");
            c.fill(x + 1, 4, -37, x + 3, 4, -35, "smooth_stone_slab");
        }
        c.fill(-8, 2, -36, 6, 2, -36, "waxed_copper_block");
        c.fill(-3, 0, -30, 2, 1, -30, "smooth_stone");
        c.fill(-15, 0, -27, -12, 1, -26, "smooth_stone");
        c.fill(11, 0, -27, 14, 1, -26, "smooth_stone");
        c.fill(-2, 0, -43, 1, 2, -42, "white_terracotta");
        // 자재 창고
        for (int[] at : new int[][] {{25, -41}, {25, -34}, {34, -38}, {42, -42}, {42, -33}, {34, -29}, {48, -38}}) {
            Parts.crate(c, at[0], at[1], 3, 2);
        }
        c.fill(28, 0, -37, 28, 2, -30, "spruce_planks");
        c.fill(46, 0, -28, 50, 1, -28, "smooth_stone");
    }

    /** 남쪽 벽 너머 지하상가. */
    private void arcade() {
        room(-60, 22, -20, 47);
        room(-18, 22, 17, 47);
        room(19, 22, 59, 47);
        for (int x : new int[] {-19, 18}) {
            c.clear(x, 0, 25, x, 2, 28);
            c.clear(x, 0, 37, x, 2, 40);
        }
        for (int x : new int[] {-40, -28, -1, 24, 38}) {
            c.clear(x, 0, 20, x + 2, 2, 21);
        }
        // 편의점 진열대
        for (int z = 27; z <= 39; z += 4) {
            c.fill(-49, 0, z, -40, 1, z, "white_concrete");
            c.fill(-36, 0, z, -26, 1, z, "white_concrete");
            c.fill(-49, 1, z, -40, 1, z, z % 8 == 3 ? "red_terracotta" : "yellow_terracotta");
            c.fill(-36, 1, z, -26, 1, z, z % 8 == 3 ? "cyan_terracotta" : "red_terracotta");
        }
        // 바깥쪽 벽의 냉장고와 벽보 기둥
        c.fill(-60, 0, 28, -59, 2, 38, "cyan_terracotta");
        c.fill(-58, 0, 29, -58, 2, 37, "gray_stained_glass");
        c.fill(-54, 0, 43, -51, 1, 44, "smooth_stone");
        c.fill(-34, 0, 44, -30, 1, 44, "white_concrete");
        for (int x : new int[] {-10, 8}) {
            c.fill(x, 0, 44, x + 1, 4, 45, TILE);
            c.fill(x, 1, 44, x + 1, 1, 45, ACCENT);
        }
        for (int z : new int[] {30, 40}) {
            c.fill(54, 0, z, 56, 1, z, "smooth_stone");
        }
        // 매표 창구와 대기 의자
        c.fill(-10, 0, 32, 9, 0, 34, TILE);
        c.fill(-10, 1, 32, 9, 2, 34, "gray_stained_glass");
        c.fill(-10, 3, 32, 9, 3, 34, ACCENT);
        c.clear(-9, 0, 33, 8, 2, 33);
        c.clear(-2, 0, 32, 1, 2, 34);
        for (int x : new int[] {-14, 12}) {
            c.fill(x, 0, 27, x + 2, 1, 27, "smooth_stone");
            c.fill(x, 0, 39, x + 2, 1, 39, "smooth_stone");
        }
        // 물품 보관함
        for (int x : new int[] {24, 32, 40}) {
            c.fill(x, 0, 27, x + 1, 2, 32, "cyan_terracotta");
            c.fill(x + 3, 0, 35, x + 4, 2, 40, "cyan_terracotta");
        }
        c.fill(47, 0, 27, 49, 1, 27, "smooth_stone");
        c.fill(47, 0, 36, 49, 1, 36, "smooth_stone");
    }

    private void room(int x0, int z0, int x1, int z1) {
        c.clear(x0, 0, z0, x1, 4, z1);
        c.fill(x0, 5, z0, x1, 5, z1, CEILING);
        c.fill(x0, -1, z0, x1, -1, z1, "smooth_stone");
        for (int x = x0 + 4; x <= x1 - 3; x += 9) {
            for (int z = z0 + 4; z <= z1 - 2; z += 7) {
                c.fill(x, 5, z, x + 1, 5, z, LAMP);
            }
        }
        for (int x = x0 + 8; x < x1; x += 12) {
            c.set(x, 3, z0, ALARM);
            c.set(x, 3, z1, ALARM);
        }
    }

    private void signs() {
        for (int x : new int[] {-30, 0, 30}) {
            c.text(x + 0.5, 2.6, -19.95, 5, 0x262925, "구도심 남역");
            c.at(-1, 0, -1, 2).text(x + 0.5, 2.6, -18.95, 5, 0x262925, "구도심 남역");
        }
        c.text(0, GALLERY + 3.2, -6.95, 4, 0xD97A2B, "개찰구");
    }

    public List<Location> west() {
        return List.of(c.spot(-56, 0, -9, -90), c.spot(-56, 0, 8, -90), c.spot(-54, 0, -15, -90),
                c.spot(-54, 0, 15, -90));
    }

    public List<Location> east() {
        return List.of(c.spot(55, 0, 8, 90), c.spot(55, 0, -9, 90), c.spot(53, 0, 14, 90),
                c.spot(53, 0, -16, 90));
    }

    public Location middle() {
        return c.spot(0, GALLERY + 3, 3, -90);
    }
}

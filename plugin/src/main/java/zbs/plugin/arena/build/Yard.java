package zbs.plugin.arena.build;

import java.util.List;
import org.bukkit.Location;

/**
 * 옥상 컨테이너장. 112×112칸.
 *
 * <p>길은 넷이다. 가운데 하역장, 서쪽과 동쪽의 컨테이너 골목, 그 위를 잇는 2층 캣워크와 크레인.
 */
public final class Yard {

    private static final String DECK = "smooth_stone";
    private static final String LINE = "yellow_terracotta";
    private static final String STEEL = "polished_deepslate";
    private static final int EDGE = 56;
    private static final int WALK = 5;

    private final Canvas c;

    public Yard(Canvas canvas) {
        c = canvas;
    }

    public void build() {
        roof();
        // 두 팀 쪽이 같은 조건이 되도록 반 바퀴 돌려 한 번 더 짓는다.
        for (int turn : new int[] {0, 2}) {
            Canvas half = turn == 0 ? c : c.at(-1, 0, -1, 2);
            westMaze(half);
            workshop(half);
            loading(half);
            spawnShed(half.at(0, 0, 6, 0));
            outskirts(half);
            catwalk(half);
        }
        crane();
        skyline();
        Parts.seal(c, -EDGE - 1, -EDGE - 1, EDGE, EDGE, -1, 22);
    }

    private void roof() {
        c.fill(-EDGE, -4, -EDGE, EDGE - 1, -1, EDGE - 1, "stone_bricks");
        c.fill(-EDGE, -1, -EDGE, EDGE - 1, -1, EDGE - 1, DECK);
        // 하역장은 어두운 방수 바닥에 노란 구획선
        c.fill(-18, -1, -26, 17, -1, 25, "gray_concrete");
        for (int z : new int[] {-26, -13, 12, 25}) {
            c.fill(-18, -1, z, 17, -1, z, LINE);
        }
        for (int x : new int[] {-18, 17}) {
            c.fill(x, -1, -26, x, -1, 25, LINE);
        }
        c.walls(-EDGE, 0, -EDGE, EDGE - 1, 1, EDGE - 1, "white_terracotta");
        c.walls(-EDGE, 2, -EDGE, EDGE - 1, 2, EDGE - 1, "smooth_stone_slab");
    }

    /** 서쪽 골목. 컨테이너 여섯 개가 엇갈려 서서 폭 3~4칸 길을 낸다. */
    private static void westMaze(Canvas h) {
        Parts.container(h.at(-46, 0, 21, 0), "orange", true, true);
        Parts.container(h.at(-24, 0, 17, 1), "cyan", true, true);
        Parts.container(h.at(-44, 0, 12, 0), "red", true, true);
        Parts.container(h.at(-31, 0, 2, 1), "yellow", true, true);
        Parts.container(h.at(-46, 0, 0, 0), "white", true, true);
        Parts.container(h.at(-36, 4, 13, 0), "cyan", false, false);
        Parts.drums(h, -47, 18, "green");
        Parts.drums(h, -30, 28, "red");
        Parts.crate(h, -40, 28, 2, 2);
        Parts.crate(h, -48, 7, 2, 2);
        Parts.crate(h, -38, 8, 2, 1);
        Parts.barrier(h, -25, 7, -25, 9);
    }

    /** 컨테이너 골목 맞은편. 앞뒤가 트인 정비동과 배관 더미, 물탱크가 옆길을 이룬다. */
    private static void workshop(Canvas h) {
        h.walls(-45, 0, -24, -31, 4, -13, "bricks");
        h.walls(-45, 0, -24, -31, 0, -13, "polished_andesite");
        h.fill(-46, 5, -25, -30, 5, -12, "gray_concrete");
        h.fill(-44, -1, -23, -32, -1, -14, "polished_andesite");
        h.clear(-43, 0, -13, -40, 3, -13);
        h.clear(-36, 0, -24, -33, 3, -24);
        h.clear(-31, 0, -20, -31, 2, -18);
        h.clear(-45, 0, -17, -45, 2, -15);
        for (int[] pane : new int[][] {{-37, -13}, {-43, -24}}) {
            h.clear(pane[0], 1, pane[1], pane[0] + 3, 2, pane[1]);
        }
        h.fill(-40, 0, -19, -36, 0, -18, "stripped_spruce_wood");
        h.fill(-40, 1, -18, -36, 1, -18, "stripped_spruce_wood");
        h.fill(-41, 5, -19, -40, 5, -18, "sea_lantern");
        h.fill(-36, 5, -19, -35, 5, -18, "sea_lantern");
        h.glow(-42, 3, -21, -33, -15, 5, 11);
        // 정비동 지붕의 공조기
        h.fill(-41, 6, -20, -36, 7, -16, "light_gray_terracotta");
        // 하역장 옆 배관 더미
        for (int row = 0; row < 3; row++) {
            h.fill(-27 + row, 0, -20, -27 + row, row == 1 ? 1 : 0, -11, "waxed_cut_copper");
        }
        h.fill(-27, 0, -7, -24, 2, -5, "cyan_terracotta");
        h.fill(-27, 3, -7, -24, 3, -5, "smooth_stone_slab");
        // 난간 쪽 물탱크 둘과 담
        for (int z : new int[] {-34, -8}) {
            h.fill(-44, 0, z, -40, 3, z + 4, "white_concrete");
            h.fill(-44, 1, z, -40, 1, z + 4, "cyan_terracotta");
            h.fill(-43, 4, z + 1, -41, 4, z + 3, "smooth_stone_slab");
        }
        Parts.barrier(h, -34, -30, -29, -30);
        Parts.barrier(h, -36, -8, -32, -8);
        Parts.crate(h, -26, -29, 3, 2);
        Parts.crate(h, -48, -20, 2, 2);
    }

    /** 가운데 하역장의 절반. 낮은 엄폐물만 둔다. */
    private static void loading(Canvas h) {
        // 지게차
        h.fill(-11, 0, 15, -9, 0, 16, "yellow_concrete");
        h.fill(-11, 1, 15, -11, 1, 16, "yellow_concrete");
        h.fill(-11, 2, 15, -11, 2, 16, "black_concrete");
        h.fill(-10, 3, 15, -9, 3, 16, "smooth_stone_slab");
        h.fill(-8, 0, 15, -8, 3, 16, "iron_bars");
        Parts.crate(h, 6, 16, 3, 2);
        Parts.crate(h, 9, 18, 2, 1);
        Parts.crate(h, -4, 21, 2, 2);
        Parts.crate(h, -14, 7, 2, 2);
        Parts.barrier(h, 0, 11, 4, 11);
        Parts.barrier(h, 11, 6, 11, 9);
        Parts.barrier(h, -8, 5, -5, 5);
        for (int x = 10; x < 14; x++) {
            h.set(x, 0, 23, "stripped_spruce_log[axis=x]");
            h.set(x, 0, 24, "stripped_spruce_log[axis=x]");
            h.set(x, 1, 23, "stripped_spruce_log[axis=x]");
        }
    }

    /** 옥상 출입구 건물. 시작 위치이며 네 쪽으로 나간다. */
    private static void spawnShed(Canvas h) {
        h.walls(-13, 0, 35, 12, 4, 48, "white_concrete");
        h.fill(-13, 0, 35, 12, 0, 35, "green_terracotta");
        h.fill(-13, 5, 35, 12, 5, 48, "gray_concrete");
        h.fill(-12, -1, 36, 11, -1, 47, "polished_andesite");
        h.clear(-10, 0, 35, -7, 2, 35);
        h.clear(6, 0, 35, 9, 2, 35);
        h.clear(-13, 0, 40, -13, 2, 43);
        h.clear(12, 0, 40, 12, 2, 43);
        h.fill(-3, 1, 35, 2, 2, 35, "gray_stained_glass");
        h.fill(-4, 0, 39, 3, 1, 39, "smooth_stone");
        for (int x : new int[] {-9, 7}) {
            h.fill(x, 5, 42, x + 1, 5, 42, "sea_lantern");
        }
        // 냉각탑과 환풍구
        h.fill(20, 0, 38, 25, 3, 43, "light_gray_terracotta");
        h.fill(21, 4, 39, 24, 4, 42, "iron_trapdoor[half=bottom]");
        h.fill(-28, 0, 36, -23, 2, 40, "light_gray_terracotta");
        h.fill(-27, 3, 37, -24, 3, 39, "iron_trapdoor[half=bottom]");
        Parts.barrier(h, 32, 34, 36, 34);
        Parts.barrier(h, -38, 38, -34, 38);
        Parts.crate(h, 42, 42, 3, 2);
        Parts.crate(h, -46, 42, 3, 3);
        Parts.barrier(h, -8, 30, -5, 30);
        Parts.barrier(h, 4, 30, 7, 30);
    }

    /** 난간을 따라 도는 바깥 길과 시작 건물 앞마당. */
    private static void outskirts(Canvas h) {
        Parts.container(h.at(-52, 0, -14, 1), "light_gray", true, true);
        // 난간 옆 공조 덕트. 꺾인 관이 길을 두 갈래로 나눈다.
        h.fill(-53, 0, 4, -52, 1, 14, "light_gray_concrete");
        h.fill(-53, 0, 4, -50, 1, 5, "light_gray_concrete");
        h.fill(-53, 2, 6, -52, 2, 13, "smooth_stone_slab");
        for (int z : new int[] {7, 10, 13}) {
            h.fill(-53, 0, z, -52, 1, z, "polished_deepslate");
        }
        Parts.crate(h, -54, 30, 2, 2);
        Parts.crate(h, -52, 32, 2, 1);
        Parts.barrier(h, -54, -34, -51, -34);
        Parts.drums(h, -53, 20, "cyan");
        Parts.barrier(h, -17, 35, -14, 35);
        Parts.barrier(h, 13, 34, 13, 37);
        Parts.crate(h, 26, 35, 2, 2);
        Parts.crate(h, -40, 36, 3, 2);
    }

    /** 컨테이너 위 2층 길. 골목 쪽 계단과 하역장 쪽 계단으로 오른다. */
    private static void catwalk(Canvas h) {
        String deck = "smooth_stone_slab[type=top]";
        h.fill(-22, WALK - 1, -31, -20, WALK - 1, 30, deck);
        for (int z = -28; z <= 28; z += 8) {
            h.fill(-22, 0, z, -22, WALK - 2, z, STEEL);
            h.fill(-20, 0, z, -20, WALK - 2, z, STEEL);
        }
        Parts.rail(h, -20, WALK, -26, -20, 4);
        Parts.rail(h, -20, WALK, 9, -20, 26);
        Parts.rail(h, -22, WALK, 18, -22, 26);
        // 하역장에서 오르는 계단
        Canvas up = h.at(-21, 0, 35, 3);
        for (int i = 0; i < WALK; i++) {
            up.fill(i, i, -1, i, i, 1, "polished_andesite_stairs[facing=east]");
            if (i > 0) {
                up.fill(i, i - 1, -1, i, i - 1, 1, STEEL);
            }
        }
        // 컨테이너 지붕으로 건너가는 발판
        h.fill(-24, 3, 5, -23, 3, 8, "smooth_stone_slab[type=top]");
        h.fill(-27, 3, 5, -25, 3, 8, "smooth_stone_slab[type=top]");
        // 캣워크 위 엄폐 상자
        h.fill(-22, WALK, 15, -21, WALK, 15, "waxed_cut_copper");
        h.fill(-22, WALK, -8, -21, WALK, -8, "waxed_cut_copper");
    }

    /** 하역장을 가로지르는 크레인. 다리를 타고 건너갈 수 있다. */
    private void crane() {
        String deck = "yellow_concrete";
        for (int x : new int[] {-19, 18}) {
            for (int z : new int[] {-4, 3}) {
                c.fill(x, 0, z, x, 11, z, deck);
            }
            c.fill(x, 11, -4, x, 11, 3, deck);
        }
        c.fill(-19, 12, -1, 18, 12, 0, deck);
        c.fill(-19, 11, -4, 18, 11, -4, deck);
        c.fill(-19, 11, 3, 18, 11, 3, deck);
        // 캣워크끼리 잇는 좁은 다리
        c.fill(-19, WALK - 1, -1, 18, WALK - 1, 0, "smooth_stone_slab[type=top]");
        c.clear(-20, WALK, -1, -20, WALK, 0);
        c.clear(19, WALK, -1, 19, WALK, 0);
        Parts.rail(c, -13, WALK, -1, -7, -1);
        Parts.rail(c, 6, WALK, 0, 12, 0);
        c.fill(-2, WALK, -1, -2, WALK, -1, "waxed_cut_copper");
        c.fill(1, WALK, 0, 1, WALK, 0, "waxed_cut_copper");
        // 매달린 컨테이너
        Parts.container(c.at(-6, 7, -2, 0), "orange", false, false);
        for (int x : new int[] {-4, 3}) {
            c.set(x, 11, -1, "iron_chain");
            c.set(x, 11, 0, "iron_chain");
        }
        // 다리 아래 하역장 한가운데 트럭 짐칸
        c.fill(-5, 0, -3, 4, 0, 2, STEEL);
        c.fill(-5, 1, -3, 4, 1, -3, "light_gray_concrete");
        c.fill(-5, 1, 2, 4, 1, 2, "light_gray_concrete");
        c.clear(-1, 1, -3, 0, 1, 2);
    }

    /** 난간 너머로 보이는 이웃 건물들. 갈 수는 없다. */
    private void skyline() {
        int[][] blocks = {{-88, -40, 22, 34, 7}, {-84, 8, 18, 30, -3}, {66, -46, 20, 36, -2}, {64, 6, 24, 30, 9},
            {-40, -88, 34, 20, 5}, {6, -84, 30, 18, -4}, {-34, 66, 30, 20, -3}, {8, 64, 34, 22, 8}};
        String[] skins = {"light_gray_concrete", "white_terracotta", "bricks", "calcite"};
        for (int i = 0; i < blocks.length; i++) {
            int[] b = blocks[i];
            String skin = skins[i % skins.length];
            c.fill(b[0], -20, b[1], b[0] + b[2], b[4], b[1] + b[3], skin);
            c.fill(b[0] + 1, b[4], b[1] + 1, b[0] + b[2] - 1, b[4], b[1] + b[3] - 1, "gray_concrete");
            for (int y = b[4] - 3; y > -18; y -= 5) {
                for (int x = b[0] + 2; x < b[0] + b[2] - 2; x += 4) {
                    c.fill(x, y - 1, b[1], x + 1, y, b[1], "gray_stained_glass");
                    c.fill(x, y - 1, b[1] + b[3], x + 1, y, b[1] + b[3], "gray_stained_glass");
                }
                for (int z = b[1] + 2; z < b[1] + b[3] - 2; z += 4) {
                    c.fill(b[0], y - 1, z, b[0], y, z + 1, "gray_stained_glass");
                    c.fill(b[0] + b[2], y - 1, z, b[0] + b[2], y, z + 1, "gray_stained_glass");
                }
            }
            c.fill(b[0] + 4, b[4] + 1, b[1] + 5, b[0] + 8, b[4] + 4, b[1] + 9, "smooth_stone");
        }
    }

    public List<Location> north() {
        return List.of(c.spot(-7, 0, -47, 0), c.spot(6, 0, -47, 0), c.spot(-3, 0, -50, 0), c.spot(2, 0, -50, 0));
    }

    public List<Location> south() {
        return List.of(c.spot(6, 0, 46, 180), c.spot(-7, 0, 46, 180), c.spot(2, 0, 49, 180),
                c.spot(-3, 0, 49, 180));
    }

    public Location middle() {
        return c.spot(0, WALK + 1, 6, 180);
    }
}

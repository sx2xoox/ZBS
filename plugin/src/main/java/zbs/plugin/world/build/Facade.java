package zbs.plugin.world.build;

/**
 * 외벽 부품. z=0이 외벽면이고 창과 셔터는 z=-1로 파이며, 기둥과 소품은 z=1부터 튀어나온다.
 * 벽은 이 클래스로만 뚫고 꾸며서 평평한 한 겹 벽이 나오지 않게 한다.
 */
final class Facade {

    private Facade() {
    }

    /** 창 하나. 온전한 창, 깨진 창, 판자로 막은 창, 방범창이 섞인다. */
    static void window(Canvas c, int x, int y, int width, int height, String sill) {
        int state = c.between(0, 99);
        String board = c.any("spruce_planks", "dark_oak_planks");
        for (int i = x; i < x + width; i++) {
            for (int j = y; j < y + height; j++) {
                c.set(i, j, 0, "air");
                boolean whole = state < 42 ? !c.chance(12) : state >= 88 && c.chance(75);
                boolean shard = state >= 42 && state < 62 && c.chance(25);
                c.set(i, j, -1, whole || shard ? "gray_stained_glass_pane" : "air");
                if (state >= 62 && state < 88) {
                    c.set(i, j, -1, board);
                    if (c.chance(55)) {
                        c.set(i, j, 0, "spruce_trapdoor[facing=south,open=true,half=" + c.any("top", "bottom") + "]");
                    }
                } else if (state >= 88) {
                    c.set(i, j, 0, "iron_bars");
                }
            }
            c.add(i, y - 1, 1, sill + "[type=top]");
        }
        // 창턱 끝으로 빗물이 흘러내린 자국
        if (c.chance(45)) {
            int side = c.chance(50) ? x : x + width - 1;
            c.wear(side, y - 1, 0);
            c.wear(side, y - 2, 0);
        }
    }

    /** 실외기. 벽에서 한 칸 튀어나온다. */
    static void airConditioner(Canvas c, int x, int y) {
        if (c.empty(x, y, 1) && c.empty(x, y, 2)) {
            c.set(x, y, 1, "smooth_quartz");
            c.set(x, y, 2, "iron_trapdoor[facing=south,open=true]");
            c.add(x, y - 1, 1, "iron_chain");
            c.wear(x, y - 1, 0);
        }
    }

    static void pipe(Canvas c, int x, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            c.add(x, y, 1, "waxed_lightning_rod[facing=up]");
        }
        c.wear(x, y0, 0);
        c.wear(x, y0 + 1, 0);
        c.wear(x + 1, y0, 0);
    }

    static void vines(Canvas c, int x, int top, int length) {
        for (int y = top; y > top - length && y >= 0; y--) {
            for (int dx = -1; dx <= 1; dx++) {
                int fade = (top - y) * 100 / Math.max(1, length);
                if (c.chance(dx == 0 ? 95 : 62 - fade / 2) && c.empty(x + dx, y, 1)
                        && c.block(x + dx, y, 0).getType().isOccluding()) {
                    c.set(x + dx, y, 1, c.chance(38) ? "oak_leaves"
                            : "vine[north=true]");
                }
            }
        }
    }

    /** 셔터 내린 점포 한 칸. torn이면 아래가 뜯겨 드나들 수 있다. */
    static void shutter(Canvas c, int x, int width, boolean torn) {
        String slat = c.any("light_gray_concrete", "waxed_cut_copper", "gray_terracotta", "polished_tuff");
        for (int i = x; i < x + width; i++) {
            int gap = torn ? 2 + (c.chance(25) ? 1 : 0) : 0;
            for (int y = 0; y < 3; y++) {
                c.set(i, y, 0, "air");
                c.set(i, y, -1, "air");
                if (y >= gap && !(torn && c.chance(20))) {
                    c.set(i, y, -1, slat);
                }
            }
        }
        if (torn) {
            c.heap(x, 1, x + width - 1, 2, 0);
        }
    }

    /** 유리 전면 점포. 문 자리는 비어 있다. */
    static void shopWindow(Canvas c, int x, int width, int doorX) {
        for (int i = x; i < x + width; i++) {
            for (int y = 0; y < 3; y++) {
                c.set(i, y, 0, "air");
                boolean base = y == 0 && i != doorX;
                c.set(i, y, -1, base ? "polished_andesite" : i == doorX || c.chance(45) ? "air"
                        : "gray_stained_glass_pane");
            }
        }
        for (int i = x; i < x + width; i++) {
            if (i != doorX && c.chance(22)) {
                c.set(i, 1, -1, "spruce_planks");
                c.set(i, 2, -1, c.any("spruce_planks", "air"));
            }
        }
    }

    /** 간판 띠와 찢어진 차양. */
    static void awning(Canvas c, int x, int width, int y, String cloth, String stripe) {
        String canvas = c.any("granite", "mud_brick", "stone_brick", "brick");
        for (int i = x; i < x + width; i++) {
            if (!c.chance(12)) {
                c.set(i, y + 1, 1, i % 3 == 0 ? stripe : cloth);
            }
            if (!c.chance(22)) {
                c.set(i, y, 1, canvas + "_stairs[facing=north,half=top]");
                if (c.chance(65)) {
                    c.set(i, y, 2, canvas + "_slab[type=top]");
                }
            }
        }
    }

    /** 층마다 방향을 바꾸는 비상계단. 실제로 오르내릴 수 있다. 폭 7칸, 깊이 2칸. */
    static void fireEscape(Canvas c, int x, int[] floors, int roof) {
        for (int level = 1; level < floors.length; level++) {
            int y = floors[level];
            int below = floors[level - 1];
            int rise = y - below;
            boolean rightward = level % 2 == 1;
            if (level > 1) {
                climb(c, x, below, rise, rightward);
            }
            for (int i = 0; i < 7; i++) {
                c.set(x + i, y - 1, 1, "waxed_copper_grate");
                int step = rightward ? i - 1 : 5 - i;
                if (level == 1 || step < 0 || step >= rise - 1) {
                    c.set(x + i, y - 1, 2, "waxed_copper_grate");
                }
                c.add(x + i, y, 3, "iron_bars");
                c.set(x + i, y - 1, 3, "deepslate_tile_slab[type=top]");
            }
            c.add(x - 1, y, 1, "iron_bars");
            c.add(x - 1, y, 2, "iron_bars");
            c.add(x + 7, y, 1, "iron_bars");
            c.add(x + 7, y, 2, "iron_bars");
            // 층마다 나가는 문
            c.set(x + 3, y, 0, "air");
            c.set(x + 3, y + 1, 0, "air");
            c.set(x + 3, y, -1, "air");
            c.set(x + 3, y + 1, -1, "air");
        }
        // 지상에서 첫 층으로 오르는 사다리
        for (int y = 0; y < floors[1]; y++) {
            c.set(x, y, 1, "ladder[facing=south]");
            if (!c.block(x, y, 0).getType().isOccluding()) {
                c.set(x, y, 0, "polished_andesite");
            }
        }
        c.set(x, floors[1], 2, "air");
        for (int y = floors[floors.length - 1]; y < roof + 1; y++) {
            c.set(x + 6, y, 1, "ladder[facing=south]");
            if (!c.block(x + 6, y, 0).getType().isOccluding()) {
                c.set(x + 6, y, 0, "polished_andesite");
            }
        }
        c.set(x + 6, roof, 1, "ladder[facing=south]");
        for (int y = roof; y < roof + 3; y++) {
            c.set(x + 6, y + 1, 0, "air");
        }
    }

    private static void climb(Canvas c, int x, int y, int rise, boolean rightward) {
        for (int step = 0; step < rise; step++) {
            int sx = rightward ? x + 1 + step : x + 5 - step;
            c.set(sx, y + step, 2, "deepslate_tile_stairs[facing=" + (rightward ? "east" : "west") + "]");
        }
    }
}

package zbs.plugin.world.build;

/** 옥상 구조물. 건물마다 다른 조합을 얹어 하늘선이 겹치지 않게 한다. */
final class Roof {

    private Roof() {
    }

    /** 난간. 군데군데 무너져 있고 철제 난간과 섞인다. */
    static void parapet(Canvas c, int w, int d, int y, Mix wall, boolean railing) {
        for (int x = 0; x < w; x++) {
            edge(c, x, y, 0, wall, railing);
            edge(c, x, y, -d + 1, wall, railing);
        }
        for (int z = -d + 2; z < 0; z++) {
            edge(c, 0, y, z, wall, railing);
            edge(c, w - 1, y, z, wall, railing);
        }
        int gap = c.between(2, Math.max(3, w - 5));
        for (int x = gap; x < gap + 3; x++) {
            c.set(x, y, 0, c.any("air", "cobblestone_slab", "stone_brick_slab"));
            c.set(x, y + 1, 0, "air");
        }
    }

    private static void edge(Canvas c, int x, int y, int z, Mix wall, boolean railing) {
        c.set(x, y, z, wall);
        if (!c.chance(9)) {
            c.set(x, y + 1, z, railing ? "iron_bars" : "stone_brick_slab");
        }
    }

    static void waterTank(Canvas c, int x, int z, int y) {
        for (int[] leg : new int[][] {{0, 0}, {3, 0}, {0, 3}, {3, 3}}) {
            c.fill(x + leg[0], y, z + leg[1], x + leg[0], y + 1, z + leg[1], "polished_deepslate_wall");
        }
        for (int dx = 0; dx < 4; dx++) {
            for (int dz = 0; dz < 4; dz++) {
                c.set(x + dx, y + 2, z + dz, "deepslate_tile_slab[type=top]");
                boolean corner = (dx == 0 || dx == 3) && (dz == 0 || dz == 3);
                for (int h = 3; h < 6; h++) {
                    c.set(x + dx, y + h, z + dz, corner ? "stripped_dark_oak_log"
                            : "light_gray_concrete");
                }
                c.set(x + dx, y + 6, z + dz, "smooth_stone_slab");
            }
        }
        for (int h = 0; h < 6; h++) {
            c.set(x + 4, y + h, z + 1, "ladder[facing=east]");
        }
    }

    static void vents(Canvas c, int x, int z, int y) {
        c.set(x, y, z, "terracotta");
        c.set(x, y + 1, z, "waxed_copper_grate");
        c.set(x + 2, y, z, "light_gray_concrete");
        c.set(x + 3, y, z, "light_gray_concrete");
        c.set(x + 2, y + 1, z, "iron_trapdoor[half=bottom,open=false]");
        c.set(x + 3, y + 1, z, "iron_trapdoor[half=bottom,open=false]");
        for (int i = 1; i <= 3; i++) {
            c.add(x, y, z + i, "waxed_cut_copper_slab");
        }
    }

    static void antenna(Canvas c, int x, int z, int y, int height) {
        c.set(x, y, z, "stone_brick_wall");
        for (int h = 1; h < height; h++) {
            c.set(x, y + h, z, "iron_bars");
        }
        for (int dx = -2; dx <= 2; dx++) {
            c.add(x + dx, y + height - 2, z, "iron_bars");
            if (Math.abs(dx) < 2) {
                c.add(x + dx, y + height - 4, z, "iron_bars");
            }
        }
        c.set(x, y + height, z, "lightning_rod[facing=up]");
    }

    /** 빨래 건조대와 화분. 사람이 살던 옥상. */
    static void laundry(Canvas c, int x, int z, int y) {
        for (int end : new int[] {0, 5}) {
            c.set(x + end, y, z, "spruce_fence");
            c.set(x + end, y + 1, z, "spruce_fence");
        }
        for (int i = 1; i < 5; i++) {
            c.set(x + i, y + 1, z, "iron_chain[axis=x]");
            if (c.chance(45)) {
                c.set(x + i, y, z, c.any("white_stained_glass_pane", "brown_stained_glass_pane"));
            }
        }
        for (int i = 0; i < 4; i++) {
            c.add(x + i, y, z + 2, c.any("decorated_pot", "composter", "dead_bush", "potted_dead_bush"));
        }
    }

    /** 물이 고이는 난간 구석에만 낀 이끼와 낙엽. */
    static void weather(Canvas c, int w, int d, int y) {
        int[][] corners = {{1, -1, 1, -1}, {w - 2, -1, -1, -1}, {1, -d + 2, 1, 1}, {w - 2, -d + 2, -1, 1}};
        int first = c.between(0, 3);
        for (int i = 0; i < 2; i++) {
            int[] corner = corners[(first + i * 2) % 4];
            int reach = c.between(2, 4);
            for (int a = 0; a < reach; a++) {
                for (int b = 0; a + b < reach; b++) {
                    c.add(corner[0] + a * corner[2], y, corner[1] + b * corner[3], i == 0 ? "moss_carpet"
                            : "leaf_litter[segment_amount=4]");
                }
            }
        }
    }
}

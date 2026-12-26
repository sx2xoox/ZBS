package zbs.plugin.world.build;

/** 거리 소품. 차량은 앞을 동쪽(+x)으로 두고 그린다. */
final class Props {

    private Props() {
    }

    /** @param paint 반 블록과 계단이 함께 있는 재질. 한 대는 한 색으로 칠해 윤곽이 읽히게 한다. */
    static void car(Canvas c, boolean pickup, String paint) {
        String body = paint.endsWith("brick") ? paint + "s" : paint;
        int cabin = pickup ? 3 : 2;
        for (int z = 0; z < 3; z++) {
            boolean side = z != 1;
            for (int x = 0; x < 7; x++) {
                boolean wheel = side && (x == 1 || x == 5);
                c.set(x, 0, z, wheel ? "black_concrete" : x == 0 || x == 6 ? "light_gray_concrete" : body);
            }
            for (int x = cabin; x < 5; x++) {
                c.set(x, 1, z, side || x == cabin || x == 4 ? "gray_stained_glass" : "air");
                c.set(x, 2, z, paint + "_slab");
            }
            if (pickup) {
                for (int x = 0; x < 3; x++) {
                    c.set(x, 1, z, side || x == 0 ? paint + "_slab" : "air");
                }
            } else {
                c.set(0, 1, z, paint + "_slab");
                c.set(1, 1, z, paint + "_stairs[facing=east]");
            }
            c.set(5, 1, z, paint + "_slab");
            c.set(6, 1, z, paint + "_slab");
            if (side) {
                c.set(7, 0, z, "birch_button[face=wall,facing=east]");
            }
        }
    }

    /** 멈춰 선 시내버스. 길이 12칸, 폭 3칸. */
    static void bus(Canvas c) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 3; z++) {
                boolean side = z != 1;
                boolean end = x == 0 || x == 11;
                boolean wheel = side && (x == 2 || x == 9);
                c.set(x, 0, z, wheel ? "black_concrete" : "brown_concrete");
                c.set(x, 1, z, !side && !end ? "air" : "smooth_quartz");
                boolean post = side && x % 3 == 0;
                c.set(x, 2, z, !side && !end ? "air" : post ? "smooth_quartz" : c.chance(18) ? "air" : "gray_stained_glass");
                c.set(x, 3, z, "smooth_quartz_slab");
            }
        }
        for (int x : new int[] {7, 8}) {
            c.set(x, 1, 2, "air");
            c.set(x, 2, 2, "air");
        }
        c.set(12, 0, 0, "birch_button[face=wall,facing=east]");
        c.set(12, 0, 2, "birch_button[face=wall,facing=east]");
        for (int x = 2; x < 7; x += 2) {
            c.set(x, 1, 1, "polished_blackstone_stairs[facing=west]");
        }
    }

    /** 아스팔트 주차장. 칸 선과 바퀴막이가 있고 모서리에만 흙이 드러난다. */
    static void lot(Canvas c, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                c.set(x, -1, z, Mix.ROAD);
                boolean stall = z < z0 + 7 || z > z1 - 7;
                if (stall && (x - x0) % 5 == 0 && !c.chance(8)) {
                    c.set(x, -1, z, "white_concrete");
                }
            }
            if ((x - x0) % 5 == 2 || (x - x0) % 5 == 3) {
                c.set(x, 0, z0 + 1, "smooth_stone_slab");
                c.set(x, 0, z1 - 1, "smooth_stone_slab");
            }
        }
        for (int[] corner : new int[][] {{x0, z0}, {x1 - 1, z0}, {x0, z1 - 1}, {x1 - 1, z1 - 1}}) {
            c.fill(corner[0], -1, corner[1], corner[0] + 1, -1, corner[1] + 1, Mix.CORNER);
        }
    }

    /** 돌기둥 사이에 철망을 세운 담장. x축을 따라간다. */
    static void fence(Canvas c, int x0, int x1, int z) {
        for (int x = x0; x <= x1; x++) {
            boolean post = (x - x0) % 6 == 0 || x == x1;
            c.set(x, 0, z, post ? Mix.TRIM : Mix.CONCRETE);
            c.set(x, 1, z, post ? "polished_andesite" : "stone_brick_slab");
            if (post) {
                c.set(x, 2, z, "smooth_stone_slab");
            }
        }
    }

    /** 네모나게 다시 깐 아스팔트. */
    static void patch(Canvas c, int x0, int z0, int width, int depth) {
        for (int x = x0; x < x0 + width; x++) {
            for (int z = z0; z < z0 + depth; z++) {
                c.wear(x, -1, z);
            }
        }
    }

    /** 연석으로 두른 가로수 화단. */
    static void planter(Canvas c, int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean middle = dx == 0 && dz == 0;
                c.set(x + dx, -1, z + dz, "coarse_dirt");
                if (!middle) {
                    c.set(x + dx, 0, z + dz, "smooth_stone_slab");
                }
            }
        }
        tree(c, x, 0, z);
    }

    /** 바람에 몰린 낙엽. 가운데가 두껍고 가장자리로 갈수록 얇다. */
    static void leaves(Canvas c, int x, int z, int reach) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int amount = 4 - Math.abs(dx) * 3 / Math.max(1, reach) - Math.abs(dz);
                if (amount > 0 && c.block(x + dx, -1, z + dz).getType().isOccluding()) {
                    c.add(x + dx, 0, z + dz, "leaf_litter[segment_amount=" + amount + ",facing="
                            + c.any("north", "east", "south", "west") + "]");
                }
            }
        }
    }

    static void pole(Canvas c, int x, int z, int height, boolean alongX) {
        for (int y = 0; y < height; y++) {
            c.set(x, y, z, y == 0 ? "stripped_dark_oak_log" : "dark_oak_fence");
        }
        for (int arm = -1; arm <= 1; arm++) {
            c.set(alongX ? x : x + arm, height, alongX ? z + arm : z, "spruce_slab");
            if (arm != 0) {
                c.set(alongX ? x : x + arm, height - 1, alongX ? z + arm : z, "dark_oak_fence");
            }
        }
        if (c.chance(60)) {
            c.set(alongX ? x : x + 1, height - 3, alongX ? z + 1 : z, "gray_concrete");
        }
    }

    /** 두 전봇대 사이에 늘어진 전선. x축을 따라간다. */
    static void wire(Canvas c, int x0, int x1, int y, int z) {
        for (int x = x0; x <= x1; x++) {
            double t = (x - x0) / (double) (x1 - x0);
            int sag = (int) Math.round(Math.sin(t * Math.PI) * Math.min(2.4, (x1 - x0) / 9.0));
            c.add(x, y - sag, z, "iron_chain[axis=x]");
        }
    }

    static void streetLamp(Canvas c, int x, int z, int state) {
        c.set(x, 0, z, "polished_andesite");
        int height = state == 2 ? 3 : 6;
        for (int y = 1; y < height; y++) {
            c.set(x, y, z, "andesite_wall");
        }
        if (state == 2) {
            c.heap(x - 1, z + 1, x + 3, z + 1, 0);
            c.add(x + 1, 0, z, "andesite_wall");
            c.add(x + 2, 0, z, "andesite_wall");
            return;
        }
        c.set(x, height, z, "andesite_slab");
        c.set(x, height, z + 1, "andesite_slab");
        c.set(x, height, z + 2, "andesite_slab[type=top]");
        c.set(x, height - 1, z + 2, state == 0 ? "lantern[hanging=true]" : "iron_chain");
    }

    static void sandbags(Canvas c, int x0, int x1, int z) {
        for (int x = x0; x <= x1; x++) {
            c.set(x, 0, z, "packed_mud");
            if (x > x0 && x < x1) {
                c.set(x, 1, z, (x - x0) % 3 == 2 ? "packed_mud" : "mud_brick_slab");
            }
            if (c.chance(35)) {
                c.add(x, 0, z + 1, "mud_brick_slab");
            }
        }
    }

    static void barrier(Canvas c, int x, int z, int length) {
        for (int i = 0; i < length; i++) {
            c.set(x + i, 0, z, "light_gray_concrete");
            if (!c.chance(12)) {
                c.set(x + i, 1, z, i % 3 == 1 ? "waxed_cut_copper_slab" : "smooth_stone_slab");
            }
        }
    }

    static void railing(Canvas c, int x, int z, int length) {
        for (int i = 0; i < length; i++) {
            if (!c.chance(14)) {
                c.add(x + i, 0, z, "iron_bars");
            }
        }
    }

    static void trash(Canvas c, int x, int z) {
        c.add(x, 0, z, "cauldron");
        c.add(x + 1, 0, z, c.any("composter", "barrel[facing=up]"));
        c.add(x, 0, z + 1, "gray_carpet");
    }

    static void tree(Canvas c, int x, int y, int z) {
        int height = c.between(4, 7);
        boolean dead = c.chance(22);
        String log = c.any("oak_log", "oak_log", "spruce_log");
        for (int h = 0; h < height; h++) {
            c.set(x, y + h, z, log);
        }
        if (dead) {
            c.add(x + 1, y + height - 2, z, "oak_log[axis=x]");
            c.add(x - 1, y + height - 1, z, "oak_log[axis=x]");
            c.add(x, y + height - 3, z + 1, "oak_log[axis=z]");
            return;
        }
        double radius = c.between(20, 32) / 10.0;
        String leaf = "oak_leaves";
        int reach = (int) Math.ceil(radius);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double distance = Math.sqrt(dx * dx + dy * dy * 1.7 + dz * dz) + c.random().nextDouble() * 0.7;
                    if (distance < radius + 0.2) {
                        c.add(x + dx, y + height - 1 + dy, z + dz, leaf);
                    }
                }
            }
        }
    }
}

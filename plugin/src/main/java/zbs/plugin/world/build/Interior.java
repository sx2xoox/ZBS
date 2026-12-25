package zbs.plugin.world.build;

/** 용도별 실내 소품. 방은 정면(+z) 가운데와 뒤쪽 가운데에 통로를 남긴다. */
final class Interior {

    enum Use { STORE, CLINIC, POLICE, APARTMENT, OFFICE, HARDWARE }

    private Interior() {
    }

    /** x0~x1, z0~z1은 벽을 뺀 바닥 범위. */
    static void furnish(Canvas c, Use use, int x0, int z0, int x1, int z1, int y) {
        switch (use) {
            case STORE -> store(c, x0, z0, x1, z1, y);
            case CLINIC -> clinic(c, x0, z0, x1, z1, y);
            case POLICE -> police(c, x0, z0, x1, z1, y);
            case APARTMENT -> apartment(c, x0, z0, x1, z1, y);
            case OFFICE -> office(c, x0, z0, x1, z1, y);
            case HARDWARE -> hardware(c, x0, z0, x1, z1, y);
        }
        c.rubble(x0, z0, x1, z1, y, (x1 - x0) * (z1 - z0) / 12);
        // 방 셋 중 하나만 등이 살아 있다.
        int lampX = (x0 + x1) / 2;
        int lampZ = (z0 + z1) / 2;
        for (int h = y + 3; h < y + 8 && c.empty(lampX, h, lampZ); h++) {
            c.set(lampX, h, lampZ, "iron_chain");
        }
        c.add(lampX, y + 2, lampZ, c.any("lantern[hanging=true]", "iron_chain", "iron_chain"));
        c.add(c.chance(50) ? x0 : x1, y + 2, c.chance(50) ? z0 : z1, "cobweb");
    }

    private static void store(Canvas c, int x0, int z0, int x1, int z1, int y) {
        for (int z = z0 + 2; z <= z1 - 2; z += 2) {
            boolean fallen = c.chance(28);
            for (int x = x0 + 1; x <= x1 - 4; x++) {
                if (x == (x0 + x1) / 2 - 1) {
                    continue;
                }
                if (fallen) {
                    c.add(x, y, z, "spruce_trapdoor[half=bottom,open=false]");
                } else {
                    c.add(x, y, z, "spruce_slab[type=top]");
                    if (c.chance(70)) {
                        c.add(x, y + 1, z, "spruce_trapdoor[half=top,open=false]");
                    } else if (c.chance(45)) {
                        c.add(x, y + 1, z, c.any("flower_pot", "brown_candle[candles=3]", "green_candle[candles=2]"));
                    }
                }
            }
        }
        // 계산대
        for (int z = z1 - 4; z <= z1 - 2; z++) {
            c.set(x1 - 1, y, z, z == z1 - 3 ? "smooth_stone" : "polished_andesite");
        }
        c.set(x1 - 1, y + 1, z1 - 3, "heavy_weighted_pressure_plate");
        // 냉장고 줄. 하나는 앞으로 쓰러졌다.
        for (int x = x0; x <= x1; x += 2) {
            if (x == (x0 + x1) / 2 || x == (x0 + x1) / 2 + 1) {
                continue;
            }
            if (c.chance(30)) {
                c.set(x, y, z0 + 1, "white_concrete");
                c.set(x, y, z0, "white_concrete");
                c.add(x, y + 1, z0 + 1, "iron_trapdoor[half=bottom,open=false]");
            } else {
                c.set(x, y, z0, "white_concrete");
                c.set(x, y + 1, z0, "smooth_quartz");
                c.add(x, y, z0 + 1, "iron_trapdoor[facing=south,open=true]");
                c.add(x, y + 1, z0 + 1, "iron_trapdoor[facing=south,open=true]");
            }
        }
        c.loot(x1, y, z1 - 4, "west");
        c.loot(x0, y, z1 - 1, "up");
    }

    private static void clinic(Canvas c, int x0, int z0, int x1, int z1, int y) {
        int mid = (x0 + x1) / 2;
        for (int z = z0 + 1; z <= z1 - 2; z += 3) {
            for (int side = 0; side < 2; side++) {
                int head = side == 0 ? x0 : x1;
                int in = side == 0 ? 1 : -1;
                if (Math.abs(head + in * 2 - mid) < 1) {
                    continue;
                }
                c.set(head, y, z, "white_wool");
                c.set(head + in, y, z, c.any("white_wool", "light_gray_wool", "red_terracotta"));
                c.add(head, y + 1, z, "white_carpet");
                // 침대 사이 커튼
                for (int i = 0; i < 2; i++) {
                    for (int h = 0; h < 3; h++) {
                        if (!c.chance(24)) {
                            c.add(head + in * i, y + h, z + 1, "white_stained_glass_pane");
                        }
                    }
                }
            }
        }
        // 약품 선반
        for (int x = x0; x <= x0 + 2; x++) {
            c.set(x, y, z0, "smooth_quartz");
            c.set(x, y + 1, z0, "quartz_slab[type=bottom]");
            c.add(x, y + 2, z0, c.any("white_candle[candles=4]", "light_blue_candle[candles=2]", "air"));
        }
        // 뒤집힌 휠체어
        c.add(mid + 1, y, z1 - 1, "polished_blackstone_stairs[facing=east]");
        c.add(mid + 1, y, z1 - 2, "iron_trapdoor[facing=north,open=true]");
        c.loot(x1, y, z0, "south");
        c.loot(x0, y, z1, "east");
    }

    private static void police(Canvas c, int x0, int z0, int x1, int z1, int y) {
        // 유치장
        int cell = x0 + 4;
        for (int z = z0; z <= z0 + 4; z++) {
            for (int h = 0; h < 3; h++) {
                if (!(z == z0 + 2 && h < 2)) {
                    c.set(cell, y + h, z, "iron_bars");
                }
            }
        }
        for (int x = x0; x < cell; x++) {
            for (int h = 0; h < 3; h++) {
                c.set(x, y + h, z0 + 4, "iron_bars");
            }
        }
        c.set(x0, y, z0, "smooth_stone_slab[type=top]");
        c.set(x0, y, z0 + 1, "smooth_stone_slab[type=top]");
        // 접수대와 서류
        for (int x = x0 + 2; x <= x1 - 3; x++) {
            c.set(x, y, z1 - 3, c.chance(18) ? "spruce_trapdoor[half=bottom,open=false]" : "dark_oak_planks");
            if (c.chance(40)) {
                c.add(x, y + 1, z1 - 3, "white_carpet");
            }
        }
        for (int i = 0; i < 7; i++) {
            c.add(c.between(cell + 1, x1), y, c.between(z0, z1), "white_carpet");
        }
        // 사물함
        for (int z = z0; z <= z0 + 3; z++) {
            c.set(x1, y, z, "gray_concrete");
            c.set(x1, y + 1, z, "gray_concrete");
            if (c.chance(65)) {
                c.add(x1 - 1, y + 1, z, "iron_trapdoor[facing=west,open=true]");
            }
        }
        // 문 안쪽 바리케이드
        for (int x = x0 + 1; x <= x1 - 4; x++) {
            c.add(x, y, z1, c.any("packed_mud", "packed_mud", "mud_brick_slab"));
        }
        c.loot(x0 + 1, y, z0, "south");
        c.loot(x1, y, z0 + 5, "west");
        c.loot(x1 - 1, y, z1 - 3, "up");
    }

    private static void apartment(Canvas c, int x0, int z0, int x1, int z1, int y) {
        boolean flip = c.chance(50);
        int near = flip ? x1 : x0;
        int far = flip ? x0 : x1;
        int in = flip ? -1 : 1;
        // 부엌
        c.set(near, y, z0, "smooth_quartz");
        c.set(near, y, z0 + 1, "cauldron");
        c.set(near, y, z0 + 2, "furnace[facing=" + (flip ? "west" : "east") + "]");
        c.set(near, y + 2, z0, "spruce_trapdoor[half=top,open=false]");
        c.set(near, y + 2, z0 + 1, "spruce_trapdoor[half=top,open=false]");
        // 잠자리와 옷장
        String cloth = c.any("brown", "gray", "green", "light_gray");
        c.set(far, y, z1, cloth + "_wool");
        c.set(far, y, z1 - 1, "white_wool");
        c.add(far, y, z1 - 2, "spruce_slab[type=top]");
        c.add(far, y + 1, z1 - 2, c.any("flower_pot", "candle", "decorated_pot"));
        c.set(far, y, z0, "stripped_spruce_log");
        c.set(far, y + 1, z0, "stripped_spruce_log");
        // 식탁
        int tx = (x0 + x1) / 2;
        int tz = (z0 + z1) / 2;
        c.set(tx, y, tz, "spruce_fence");
        c.set(tx, y + 1, tz, c.chance(70) ? "spruce_pressure_plate" : "air");
        c.add(tx + in, y, tz, "spruce_stairs[facing=" + (flip ? "west" : "east") + "]");
        c.add(tx, y, tz - 1, c.any("spruce_stairs[facing=north]", "spruce_stairs[facing=east,half=top]", "air"));
        for (int i = 0; i < 4; i++) {
            c.add(tx + c.between(-1, 1), y, tz + c.between(1, 2), cloth + "_carpet");
        }
        if (c.chance(60)) {
            c.loot(near, y, z1, c.any("up", "north"));
        }
    }

    private static void office(Canvas c, int x0, int z0, int x1, int z1, int y) {
        for (int z = z0 + 1; z <= z1 - 1; z += 3) {
            for (int x = x0 + 1; x <= x1 - 2; x += 4) {
                if (c.chance(18)) {
                    c.add(x, y, z, "dark_oak_trapdoor[facing=south,open=true]");
                    continue;
                }
                c.add(x, y, z, "dark_oak_slab[type=top]");
                c.add(x + 1, y, z, "dark_oak_slab[type=top]");
                c.add(x, y + 1, z, c.any("white_carpet", "gray_concrete", "white_carpet", "flower_pot"));
                c.add(x, y, z + 1, c.any("dark_oak_stairs[facing=south]", "dark_oak_stairs[facing=east]", "air"));
            }
        }
        for (int z = z0; z <= z1; z += c.between(1, 2)) {
            c.add(x1, y, z, "light_gray_concrete");
            if (c.chance(60)) {
                c.add(x1, y + 1, z, "bookshelf");
            }
        }
        c.loot(x0, y, z0, "south");
        c.set(x0, y, z0 + 1, "air");
        c.set(x0, y, z0 + 2, "air");
    }

    private static void hardware(Canvas c, int x0, int z0, int x1, int z1, int y) {
        for (int z = z0; z <= z1 - 1; z++) {
            c.set(x0, y, z, c.any("spruce_planks", "crafting_table", "spruce_slab[type=top]", "barrel[facing=east]"));
            if (c.chance(60)) {
                c.set(x0, y + 1, z, c.any("spruce_trapdoor[half=top,open=false]", "spruce_slab[type=top]"));
            }
        }
        c.add(x1, y, z0, "stripped_oak_log[axis=z]");
        c.add(x1, y, z0 + 1, "stripped_oak_log[axis=z]");
        c.add(x1, y + 1, z0, "oak_log[axis=z]");
        c.add(x1, y, z1 - 1, "damaged_anvil[facing=north]");
        c.add(x1, y, z1 - 3, "grindstone[face=floor,facing=west]");
        c.add((x0 + x1) / 2, y + 2, z0, "iron_chain");
        c.loot(x1, y, z1, "west");
        c.loot(x0 + 1, y, z0, "up");
    }
}

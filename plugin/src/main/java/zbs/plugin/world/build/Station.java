package zbs.plugin.world.build;

import org.bukkit.DyeColor;

/** 시안 3. 섬식 승강장 하나와 매표 층. 좌우 터널에는 빛이 없다. */
final class Station {

    /** 발 높이. */
    static final int PLATFORM = -18;
    private static final int CONCOURSE = -10;
    private static final int WEST = 48;
    private static final int EAST = 112;
    private static final int TUNNEL = 26;
    private static final int HALF = 13;

    private final Canvas c;

    Station(Canvas canvas) {
        this.c = canvas;
    }

    void build() {
        hall();
        tracks();
        platform();
        concourse();
        entrance();
        dressing();
    }

    private void hall() {
        for (int x = WEST - 1; x <= EAST + 1; x++) {
            for (int z = -HALF - 1; z <= HALF + 1; z++) {
                boolean end = x < WEST || x > EAST;
                boolean side = Math.abs(z) > HALF;
                for (int y = PLATFORM - 3; y < CONCOURSE - 1; y++) {
                    boolean mouth = end && Math.abs(Math.abs(z) - 10) <= 2 && y < PLATFORM + 4
                            && !(y == PLATFORM + 3 && Math.abs(Math.abs(z) - 10) == 2);
                    if (mouth) {
                        c.set(x, y, z, "air");
                    } else if (end || side) {
                        tile(x, y, z, y - PLATFORM);
                    } else {
                        c.set(x, y, z, "air");
                    }
                }
                c.set(x, CONCOURSE - 2, z, Mix.STATION_WALL);
                c.set(x, PLATFORM - 4, z, Mix.STATION_WALL);
                // 벽 아랫단과 띠를 한 칸 내밀어 깊이를 만든다.
                if (!end && Math.abs(z) == HALF) {
                    if (Math.floorMod(x, 8) == 4) {
                        for (int y = PLATFORM - 3; y < CONCOURSE - 2; y++) {
                            c.set(x, y, z, Mix.TRIM);
                        }
                    }
                    c.set(x, PLATFORM - 1, z, Mix.TRIM);
                    c.set(x, CONCOURSE - 3, z, "stone_brick_slab[type=top]");
                }
            }
        }
    }

    /** 밝은 타일 벽. 눈높이에 올리브색 띠를 두르고 바닥 쪽만 어둡다. */
    private void tile(int x, int y, int z, int height) {
        if (height == 3) {
            c.set(x, y, z, c.chance(92) ? "green_terracotta" : "lime_terracotta");
        } else {
            c.set(x, y, z, height < 0 ? Mix.STATION_WALL : Mix.TILE);
        }
    }

    private void tracks() {
        for (int lane : new int[] {-10, 10}) {
            for (int x = WEST - TUNNEL; x <= EAST + TUNNEL; x++) {
                boolean tunnel = x < WEST || x > EAST;
                if (tunnel) {
                    for (int dz = -3; dz <= 3; dz++) {
                        for (int y = PLATFORM - 4; y <= PLATFORM + 4; y++) {
                            int across = Math.abs(dz);
                            boolean open = y > PLATFORM - 4 && across <= 2 && y < PLATFORM + 4
                                    && !(across == 2 && y == PLATFORM + 3);
                            if (open) {
                                c.set(x, y, lane + dz, "air");
                            } else {
                                c.set(x, y, lane + dz, Math.floorMod(x, 9) == 0 ? Mix.STEEL : Mix.STATION_WALL);
                            }
                        }
                    }
                }
                for (int dz = -2; dz <= 2; dz++) {
                    c.set(x, PLATFORM - 4, lane + dz, c.any("gravel", "gravel", "tuff", "cobblestone"));
                    if (Math.floorMod(x, 2) == 0 && Math.abs(dz) < 2) {
                        c.set(x, PLATFORM - 4, lane + dz, c.any("dark_oak_planks", "polished_deepslate"));
                    }
                }
                if (!c.chance(2)) {
                    c.set(x, PLATFORM - 3, lane - 1, "waxed_lightning_rod[facing=east]");
                    c.set(x, PLATFORM - 3, lane + 1, "waxed_lightning_rod[facing=east]");
                }
            }
        }
        // 양 끝은 무너져 막혔다.
        for (int x : new int[] {WEST - TUNNEL, EAST + TUNNEL}) {
            int in = x < WEST ? 1 : -1;
            for (int lane : new int[] {-10, 10}) {
                for (int depth = 0; depth < 6; depth++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        int pile = depth == 0 ? 7 : Math.max(0, 7 - depth - c.between(0, 1));
                        for (int y = 0; y < pile; y++) {
                            c.set(x + in * depth, PLATFORM - 3 + y, lane + dz, Mix.RETAINING);
                        }
                    }
                }
            }
        }
    }

    private void platform() {
        for (int x = WEST; x <= EAST; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = PLATFORM - 3; y < PLATFORM - 1; y++) {
                    c.set(x, y, z, Mix.STATION_WALL);
                }
                c.set(x, PLATFORM - 1, z, Mix.STATION_FLOOR);
            }
            for (int side : new int[] {-1, 1}) {
                c.set(x, PLATFORM - 1, side * 7, "smooth_stone");
                if (!c.chance(6)) {
                    c.set(x, PLATFORM - 1, side * 6, c.chance(75) ? "yellow_concrete" : "yellow_concrete_powder");
                }
            }
            if (Math.floorMod(x, 8) == 0) {
                beam(x);
            }
        }
        // 승강장 안전문. 북쪽만 남았고 남쪽은 거의 뜯겼다.
        for (int x = WEST + 2; x < EAST; x += 4) {
            boolean kept = !c.chance(14);
            for (int side : new int[] {-1, 1}) {
                if (side < 0 ? kept : c.chance(22)) {
                    c.set(x, PLATFORM, side * 7, "smooth_quartz");
                    c.set(x, PLATFORM + 1, side * 7, c.any("white_concrete", "light_gray_concrete"));
                    c.set(x, PLATFORM + 2, side * 7, "smooth_stone_slab");
                    c.set(x + 1, PLATFORM, side * 7, "iron_bars");
                    if (!c.chance(30)) {
                        c.set(x + 1, PLATFORM + 1, side * 7, "iron_bars");
                    }
                }
            }
        }
    }

    /** 승강장 양 끝에서 선로로 오르내리는 점검 계단. 없으면 선로에 떨어진 사람도 좀비도 갇힌다. */
    private void trackSteps() {
        for (int side : new int[] {-8, 8}) {
            for (int end : new int[] {WEST, EAST}) {
                int out = end == WEST ? 1 : -1;
                for (int step = 0; step < 3; step++) {
                    int x = end + out * step;
                    int y = PLATFORM - 1 - step;
                    c.fill(x, PLATFORM - 3, side, x, y, side, Mix.STATION_WALL);
                    c.fill(x, y + 1, side, x, y + 3, side, "air");
                    if (step > 0) {
                        c.set(x, y, side, "stone_brick_stairs[facing=" + (out == 1 ? "west" : "east") + "]");
                    }
                }
                c.fill(end, PLATFORM, side < 0 ? -7 : 7, end, PLATFORM + 2, side < 0 ? -7 : 7, "air");
            }
        }
    }

    /** 철골 기둥 두 개와 천장보. */
    private void beam(int x) {
        for (int z = -HALF + 1; z < HALF; z++) {
            c.set(x, CONCOURSE - 3, z, Mix.STEEL);
        }
        for (int z : new int[] {-3, 3}) {
            for (int y = PLATFORM; y < CONCOURSE - 3; y++) {
                c.set(x, y, z, y == PLATFORM ? "polished_andesite" : Mix.STEEL.at(c.random().nextDouble()));
            }
            c.set(x - 1, CONCOURSE - 4, z, "polished_deepslate_stairs[facing=east,half=top]");
            c.set(x + 1, CONCOURSE - 4, z, "polished_deepslate_stairs[facing=west,half=top]");
            c.set(x, PLATFORM, z + 1, "polished_andesite_slab");
            c.set(x, PLATFORM, z - 1, "polished_andesite_slab");
        }
    }

    /** 매표 층. 개찰구를 지나 승강장으로 내려간다. */
    private void concourse() {
        int x0 = 52;
        int x1 = 86;
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = -10; z <= 11; z++) {
                boolean wall = x < x0 || x > x1 || z == -10 || z == 11;
                c.set(x, CONCOURSE - 1, z, Mix.STATION_FLOOR);
                c.set(x, CONCOURSE + 4, z, Mix.STATION_WALL);
                for (int y = CONCOURSE; y < CONCOURSE + 4; y++) {
                    if (wall) {
                        tile(x, y, z, y - CONCOURSE + 1);
                    } else {
                        c.set(x, y, z, "air");
                    }
                }
                if (!wall && (z == -9 || z == 10) && Math.floorMod(x, 6) == 0) {
                    for (int y = CONCOURSE; y < CONCOURSE + 4; y++) {
                        c.set(x, y, z, Mix.TRIM);
                    }
                }
                if (!wall && Math.floorMod(x, 6) == 0) {
                    c.set(x, CONCOURSE + 3, z, Mix.STEEL);
                }
            }
        }
        for (int x = x0 + 14; x <= 76; x++) {
            c.set(x, CONCOURSE - 1, 5, "yellow_concrete");
        }
        // 개찰구. 가운데 셋은 부서져 열려 있다.
        for (int z = -9; z <= 10; z++) {
            boolean lane = Math.floorMod(z, 3) == 0;
            if (!lane) {
                c.set(74, CONCOURSE, z, Math.floorMod(z, 3) == 1 ? "smooth_quartz" : "light_gray_concrete");
                c.set(74, CONCOURSE + 1, z, c.any("smooth_stone_slab", "polished_blackstone_slab", "air"));
            } else if (Math.abs(z) > 3) {
                // 열린 트랩도어를 쓰면 좀비가 지나갈 수 있는 칸으로 알고 계속 부딪힌다.
                c.set(74, CONCOURSE, z, "iron_bars");
            }
        }
        // 승강장으로 내려가는 계단. 매표 층에서 여덟 단.
        for (int step = 0; step < CONCOURSE - PLATFORM; step++) {
            int x = 77 + step;
            int y = CONCOURSE - 1 - step;
            for (int z = -1; z <= 1; z++) {
                for (int h = y + 1; h <= Math.min(CONCOURSE - 1, y + 5); h++) {
                    c.set(x, h, z, "air");
                }
                for (int h = PLATFORM; h < y; h++) {
                    c.set(x, h, z, Mix.STATION_WALL);
                }
                c.set(x, y, z, "stone_brick_stairs[facing=west]");
            }
            for (int z : new int[] {-2, 2}) {
                for (int h = PLATFORM; h <= Math.min(y + 1, CONCOURSE - 3); h++) {
                    c.set(x, h, z, Mix.STATION_WALL);
                }
                c.set(x, CONCOURSE, z, "iron_bars");
            }
        }
        // 역무실
        for (int x = x0; x <= x0 + 9; x++) {
            for (int y = CONCOURSE; y < CONCOURSE + 4; y++) {
                boolean window = y == CONCOURSE + 1 && x > x0 + 4;
                c.set(x, y, -4, window ? c.any("gray_stained_glass_pane", "air") : Mix.PLASTER.at(c.random().nextDouble()));
            }
        }
        for (int z = -9; z < -4; z++) {
            for (int y = CONCOURSE; y < CONCOURSE + 4; y++) {
                c.set(x0 + 10, y, z, Mix.PLASTER);
            }
        }
        Interior.furnish(c, Interior.Use.OFFICE, x0, -9, x0 + 9, -5, CONCOURSE);
        for (int y = CONCOURSE; y < CONCOURSE + 2; y++) {
            c.set(x0 + 2, y, -4, "air");
            c.set(x0 + 2, y, -5, "air");
        }
        // 무인 발매기와 의자
        for (int x : new int[] {65, 67, 69}) {
            c.set(x, CONCOURSE, -9, "gray_concrete");
            c.set(x, CONCOURSE + 1, -9, x == 67 ? "polished_blackstone" : "light_blue_terracotta");
            c.set(x, CONCOURSE + 2, -9, "smooth_stone_slab");
        }
        bench(56, CONCOURSE, 3);
        bench(62, CONCOURSE, 3);
        c.sign(72, CONCOURSE + 2, -8, "birch", DyeColor.BLACK, "나가는 곳", "", "구도심 교차로", "");
        c.set(72, CONCOURSE + 2, -9, "stone_bricks");
        c.set(60, CONCOURSE + 2, 3, "lantern[hanging=true]");
        c.set(60, CONCOURSE + 3, 3, "polished_deepslate");
        c.set(80, CONCOURSE + 3, -5, "waxed_copper_bulb[lit=false]");
        c.rubble(x0, -9, x1, 9, CONCOURSE, 10);
        for (int z : new int[] {-3, 0, 3}) {
            c.fill(73, CONCOURSE, z, 75, CONCOURSE + 1, z, "air");
        }
    }

    /** 남쪽 보도의 지상 출입구. x 62에서 53으로 내려간다. */
    private void entrance() {
        for (int step = 0; step < -CONCOURSE; step++) {
            int x = 66 - step;
            int y = -1 - step;
            for (int z = 8; z <= 10; z++) {
                for (int h = y + 1; h <= Math.min(0, y + 5); h++) {
                    c.set(x, h, z, "air");
                }
                c.set(x, y, z, "stone_brick_stairs[facing=east]");
                c.set(x, y - 1, z, Mix.STATION_WALL);
                if (y + 5 < -1) {
                    c.set(x, y + 5, z, Mix.STATION_WALL);
                }
            }
            for (int z : new int[] {7, 11}) {
                for (int h = y; h <= Math.min(-1, y + 5); h++) {
                    c.set(x, h, z, Mix.STATION_WALL);
                }
            }
        }
        // 계단 아래 매표 층과 이어지는 자리
        for (int x = 53; x <= 56; x++) {
            for (int z = 7; z <= 10; z++) {
                for (int y = CONCOURSE; y < CONCOURSE + 3; y++) {
                    c.set(x, y, z, "air");
                }
            }
        }
        for (int z = 11; z >= 7; z -= 4) {
            for (int x = 60; x <= 66; x++) {
                c.set(x, 0, z, Mix.TRIM);
                c.set(x, 1, z, x % 3 == 0 ? "polished_andesite" : c.any("gray_stained_glass_pane", "iron_bars", "air"));
                if (x % 3 == 0) {
                    c.set(x, 2, z, "polished_andesite");
                }
            }
        }
        for (int z = 7; z <= 11; z++) {
            c.set(60, 0, z, Mix.TRIM);
            c.set(60, 1, z, Mix.TRIM);
            c.set(60, 2, z, Mix.TRIM);
        }
        for (int x = 59; x <= 68; x++) {
            for (int z = 6; z <= 12; z++) {
                if (!c.chance(6)) {
                    boolean rim = x == 59 || x == 68 || z == 6 || z == 12;
                    c.set(x, 3, z, rim ? "deepslate_tile_slab" : "smooth_stone_slab");
                }
            }
        }
        for (int z : new int[] {8, 9, 10}) {
            c.set(67, 3, z, "orange_terracotta");
        }
        c.at(67, 0, 9, 3).sign(0, 3, 1, "birch", DyeColor.BLACK, "1호선", "구도심역", "", "전력 꺼짐");
        c.set(65, 2, 8, "iron_chain");
        c.set(67, -1, 9, "yellow_concrete");
        c.set(67, -1, 8, "yellow_concrete");
        c.set(67, -1, 10, "yellow_terracotta");
    }

    private void bench(int x, int y, int z) {
        for (int i = 0; i < 4; i++) {
            c.add(x + i, y, z, c.chance(15) ? "stone_brick_slab" : "polished_andesite_stairs[facing=south]");
        }
    }

    /** 선로 축을 따라 여덟 칸마다 등을 단다. 넷 중 하나는 꺼져 있고, 터널 안쪽은 비워 어둠으로 끝낸다. */
    private void lights() {
        int ceiling = CONCOURSE - 3;
        for (int lane : new int[] {-10, 10}) {
            for (int x = WEST + 4; x < EAST; x += 8) {
                boolean dead = Math.floorMod(x + lane, 32) == 14;
                c.set(x, ceiling, lane, "polished_deepslate");
                c.set(x, ceiling - 1, lane, dead ? "waxed_copper_bulb[lit=false]" : "waxed_copper_bulb[lit=true]");
            }
            for (int x : new int[] {WEST - 5, EAST + 5}) {
                c.set(x, PLATFORM + 3, lane, "lantern[hanging=true]");
            }
        }
        for (int x : new int[] {52, 68, 92, 108}) {
            c.set(x, ceiling, 0, "iron_chain");
            c.set(x, ceiling - 1, 0, x == 92 ? "iron_chain" : "lantern[hanging=true]");
        }
    }

    /** 벽에 붙은 역명판. 폭 9칸. */
    private void nameBoard(Canvas b, boolean northWall) {
        for (int x = 0; x < 9; x++) {
            for (int y = 0; y < 4; y++) {
                boolean frame = x == 0 || x == 8 || y == 0 || y == 3;
                b.set(x, y, 0, frame ? "polished_blackstone" : y == 1 ? "orange_terracotta" : "white_concrete");
            }
        }
        b.text(4.5, 2.05, 1.02, 3.4f, 0x2E302F, "구도심");
        b.text(4.5, 1.2, 1.02, 1.7f, 0xF2EFE6, northWall ? "남부 해안  ◀  1호선  ▶  중앙 환승역"
                : "중앙 환승역  ◀  1호선  ▶  남부 해안");
    }

    /** 승강장 천장에 매단 행선지 표지. 양쪽에서 읽힌다. */
    private void guideBoard(int x0) {
        Canvas west = c.at(x0, CONCOURSE - 6, 3, 1);
        for (int i = 0; i < 7; i++) {
            west.set(i - 6, 0, 0, i == 0 || i == 6 ? "polished_blackstone" : "black_concrete");
        }
        for (int z : new int[] {-2, 2}) {
            c.set(x0, CONCOURSE - 5, z, "iron_chain");
            c.set(x0, CONCOURSE - 4, z, "iron_chain");
            c.set(x0, CONCOURSE - 3, z, "iron_chain");
        }
        c.at(x0, CONCOURSE - 6, 0, 1).text(0.5, 0.3, 1.02, 1.7f, 0xF2EFE6, "1  남부 해안    나가는 곳");
        c.at(x0, CONCOURSE - 6, 0, 3).text(0.5, 0.3, 1.02, 1.7f, 0xF2EFE6, "2  중앙 환승역    나가는 곳");
    }

    private void dressing() {
        int low = CONCOURSE - 3;
        guideBoard(56);
        guideBoard(97);
        for (int x = WEST; x <= EAST; x++) {
            for (int z : new int[] {-5, 5}) {
                if (!c.chance(16)) {
                    c.add(x, low, z, z < 0 ? "waxed_lightning_rod[facing=east]" : "iron_bars");
                }
            }
            if (c.chance(7)) {
                c.add(x, low, c.between(-7, 7), c.any("waxed_cut_copper", "iron_chain", "hanging_roots"));
            }
        }
        lights();
        for (int side : new int[] {0, 2}) {
            for (int x : new int[] {60, 92}) {
                nameBoard(c.at(side == 0 ? x : x + 8, PLATFORM + 1, side == 0 ? -HALF : HALF, side), side == 0);
            }
        }
        // 발전기와 배럴 바리케이드
        int g = 68;
        c.set(g, PLATFORM, 3, "waxed_copper_grate");
        c.set(g + 1, PLATFORM, 3, "blast_furnace[facing=south]");
        c.set(g + 2, PLATFORM, 3, "blast_furnace[facing=south]");
        c.set(g + 3, PLATFORM, 3, "waxed_copper_grate");
        c.set(g, PLATFORM + 1, 3, "waxed_cut_copper_slab");
        c.set(g + 1, PLATFORM + 1, 3, "waxed_cut_copper_slab");
        c.set(g + 2, PLATFORM + 1, 3, "waxed_cut_copper_slab");
        c.set(g + 3, PLATFORM + 1, 3, "waxed_lightning_rod[facing=up]");
        c.set(g + 1, PLATFORM, 2, "terracotta");
        c.set(g + 2, PLATFORM, 2, "barrel[facing=up]");
        for (int[] crate : new int[][] {{74, 0, 4}, {75, 0, 4}, {75, 1, 4}, {76, 0, 4}, {76, 0, 3}, {74, 0, 5}, {77, 0, 5}}) {
            c.set(crate[0], PLATFORM + crate[1], crate[2], c.any("barrel[facing=up]", "spruce_planks", "barrel[facing=south]"));
        }
        for (int x = 72; x <= 78; x++) {
            c.add(x, PLATFORM, 2, "iron_bars");
        }
        c.loot(77, PLATFORM, 4, "up");
        c.loot(53, PLATFORM, -4, "up");
        c.loot(110, PLATFORM, 4, "west");
        for (int[] seat : new int[][] {{58, -4}, {89, 3}, {102, -4}}) {
            bench(seat[0], PLATFORM, seat[1]);
        }
        // 자판기
        for (int x : new int[] {94, 95}) {
            c.set(x, PLATFORM, -4, x == 94 ? "red_concrete" : "light_gray_concrete");
            c.set(x, PLATFORM + 1, -4, x == 94 ? "red_terracotta" : "gray_stained_glass");
        }
        c.rubble(WEST, -6, EAST, 6, PLATFORM, 24);
        trackSteps();
    }
}

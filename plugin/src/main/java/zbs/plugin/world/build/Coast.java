package zbs.plugin.world.build;

import java.util.List;
import org.bukkit.DyeColor;
import zbs.plugin.world.build.Building.Plan;
import zbs.plugin.world.build.Building.Shop;
import zbs.plugin.world.build.Interior.Use;

/** 시안 1. 바다를 낀 해안 거리와 그 위 비탈의 집들. */
final class Coast {

    private static final int WEST = -122;
    private static final int EAST = 46;

    private final Canvas c;

    Coast(Canvas canvas) {
        this.c = canvas;
    }

    void build() {
        road();
        Props.patch(c, -88, 1, 6, 3);
        Props.patch(c, -31, -3, 5, 2);
        Props.patch(c, 17, 1, 7, 3);
        yards();
        terraces();
        fuelStation(-94);
        storefront(-64);
        Building.raise(c.at(-46, 0, -8, 0), new Plan(16, 13, 2, Mix.PALE, Mix.TRIM,
                List.of(new Shop(Use.HARDWARE, "torn", "gray_terracotta", "brown_terracotta", "", "대성철물", "공구 수도", ""),
                        new Shop(Use.STORE, "shutter", "white_terracotta", "blue_terracotta", "", "남해낚시", "미끼 얼음", "")),
                Use.APARTMENT, List.of("laundry", "vents"), -1));
        Building.raise(c.at(-26, 0, -9, 0), new Plan(14, 13, 3, Mix.CONCRETE, Mix.TRIM,
                List.of(new Shop(Use.OFFICE, "window", "red_terracotta", "white_terracotta", "", "해안여관", "2층 접수", "")),
                Use.APARTMENT, List.of("antenna", "railing"), 3));
        House.raise(c.at(-6, 0, -8, 0), 12, 11, Mix.OLIVE, "mud_brick");
        House.raise(c.at(12, 0, -10, 0), 11, 11, Mix.PALE, "deepslate_tile");
        hillside();
        harbour();
        Props.car(c.at(-104, 0, -10, 0), true, "smooth_sandstone");
        Props.car(c.at(-52, 0, -4, 0), false, "smooth_quartz");
        for (int x = -114; x < 40; x += 22) {
            Props.pole(c, x, -7, 11, true);
            if (x + 22 < 40) {
                for (int side : new int[] {-8, -6}) {
                    if (!c.chance(12)) {
                        Props.wire(c, x + 1, x + 21, 10, side);
                    }
                }
            }
        }
        Props.trash(c, -49, -7);
        Props.trash(c, -10, -7);
    }

    /** 건물 뒤편과 옆 빈터를 골목과 마당으로 마감한다. */
    private void yards() {
        for (int x = WEST; x <= EAST; x++) {
            for (int z = Terrain.TERRACE + 2; z <= -8; z++) {
                boolean soil = c.block(x, -1, z).getType().isOccluding() && c.empty(x, 0, z);
                if (soil) {
                    c.set(x, -1, z, z < Terrain.TERRACE + 3 ? Mix.CORNER : z < -17 ? Mix.ROAD : Mix.PAVING);
                }
            }
        }
        Props.fence(c, -121, -96, -8);
        for (int x : new int[] {-114, -100, 28, 38}) {
            Props.planter(c, x, -13);
        }
    }

    private void road() {
        for (int x = WEST; x <= EAST; x++) {
            for (int z = -4; z <= 4; z++) {
                c.set(x, -1, z, Mix.ROAD);
            }
            for (int z = -7; z <= -5; z++) {
                c.set(x, -1, z, drain(x + 11) && z == -5 ? Mix.CORNER : z == -5 ? Mix.TRIM : Mix.PAVING);
            }
            c.set(x, -1, 5, drain(x) ? Mix.CORNER : Mix.PAVING);
            if (!c.chance(4)) {
                c.set(x, -1, -4, "smooth_stone");
            }
            // 방파벽. 흉벽 높이가 들쭉날쭉하다.
            for (int y = -9; y < 0; y++) {
                c.set(x, y, 6, Mix.RETAINING);
                c.set(x, y, 7, Mix.RETAINING);
            }
            // 물때는 배수 구멍 아래로만 흐른다.
            if (Math.floorMod(x, 13) == 3) {
                for (int y = -6; y < -1; y++) {
                    c.wear(x, y, 7);
                    if (y < -4) {
                        c.wear(x + 1, y, 7);
                        c.wear(x - 1, y, 7);
                    }
                }
            }
            boolean merlon = Math.floorMod(x, 6) < 4;
            if (merlon && !c.chance(8)) {
                c.set(x, 0, 6, Mix.TRIM);
                c.set(x, 1, 6, "smooth_stone_slab");
            } else {
                c.set(x, 0, 6, "stone_brick_slab");
            }
        }
    }

    /** 연석 틈에 흙이 쌓이는 배수구 자리. */
    private static boolean drain(int x) {
        return Math.floorMod(x, 37) < 3;
    }

    /** 비탈을 받치는 돌담과 오르는 계단. */
    private void terraces() {
        for (int x = WEST; x <= 24; x++) {
            for (int level = 0; level < 2; level++) {
                int z = level == 0 ? Terrain.TERRACE : Terrain.UPPER_TERRACE;
                for (int y = 0; y < 4; y++) {
                    int in = y / 2;
                    c.set(x, level * 4 + y, z - 1 - in, Mix.RETAINING);
                    if (in == 1) {
                        c.set(x, level * 4 + y, z - 1, "air");
                    }
                }
                if (c.chance(70)) {
                    c.add(x, level * 4 + 2, z - 1, c.any("short_grass", "fern", "stone_brick_slab", "moss_carpet"));
                }
            }
        }
        for (int x : new int[] {-72, -29, 8}) {
            for (int level = 0; level < 2; level++) {
                int z = level == 0 ? Terrain.TERRACE : Terrain.UPPER_TERRACE;
                for (int step = 0; step < 4; step++) {
                    for (int dx = 0; dx < 3; dx++) {
                        c.fill(x + dx, level * 4, z + 2 - step, x + dx, level * 4 + step, z + 2 - step, Mix.RETAINING);
                        c.set(x + dx, level * 4 + step, z + 2 - step, "stone_brick_stairs[facing=north]");
                        for (int h = 1; h < 4; h++) {
                            c.set(x + dx, level * 4 + step + h, z + 2 - step, "air");
                        }
                        c.set(x + dx, level * 4 + 3, z - 2, Mix.PAVING);
                    }
                }
            }
            for (int z = -44; z <= -8; z++) {
                int y = z < Terrain.TERRACE - 1 ? 3 : -1;
                for (int dx = 0; dx < 3; dx++) {
                    if (c.block(x + dx, y, z).getType().isOccluding() && c.empty(x + dx, y + 1, z) && !c.chance(15)) {
                        c.set(x + dx, y, z, Mix.PAVING);
                    }
                }
            }
        }
    }

    private void hillside() {
        House.raise(c.at(-112, 4, -29, 0), 13, 11, Mix.PALE, "deepslate_tile");
        House.raise(c.at(-90, 4, -31, 0), 12, 11, Mix.OLIVE, "granite");
        House.raise(c.at(-60, 4, -28, 0), 14, 11, Mix.CONCRETE, "deepslate_tile");
        House.raise(c.at(-20, 4, -30, 0), 12, 11, Mix.PALE, "brick");
        House.raise(c.at(-82, 8, -51, 0), 13, 11, Mix.CONCRETE, "deepslate_tile");
        House.raise(c.at(-48, 8, -52, 0), 11, 11, Mix.OLIVE, "brick");
        House.raise(c.at(-14, 8, -50, 0), 13, 11, Mix.PALE, "deepslate_tile");
        // 텃밭과 울타리
        for (int[] yard : new int[][] {{-97, 4, -34}, {-42, 4, -34}, {-66, 8, -56}}) {
            for (int x = 0; x < 6; x++) {
                for (int z = 0; z < 6; z++) {
                    boolean rim = x == 0 || x == 5 || z == 0 || z == 5;
                    if (rim) {
                        if (!c.chance(24)) {
                            c.set(yard[0] + x, yard[1], yard[2] + z, "spruce_fence");
                        }
                    } else {
                        c.set(yard[0] + x, yard[1] - 1, yard[2] + z, "coarse_dirt");
                        c.set(yard[0] + x, yard[1], yard[2] + z, c.any("dead_bush", "short_grass", "air", "hay_block"));
                    }
                }
            }
        }
    }

    private void fuelStation(int x0) {
        for (int x = x0; x < x0 + 24; x++) {
            for (int z = -20; z <= -5; z++) {
                c.set(x, -1, z, Mix.ROAD);
            }
        }
        // 사무실
        Canvas shop = c.at(x0 + 1, 0, -15, 0);
        for (int x = 0; x < 22; x++) {
            for (int z = -6; z <= 0; z++) {
                boolean outer = x == 0 || x == 21 || z == -6 || z == 0;
                shop.set(x, -1, z, Mix.FLOOR);
                for (int y = 0; y < 4; y++) {
                    if (outer) {
                        shop.set(x, y, z, y == 0 ? Mix.CONCRETE : Mix.OLIVE);
                    }
                }
                shop.set(x, 4, z, Mix.RETAINING);
            }
        }
        for (int x = -1; x <= 22; x++) {
            if (!c.chance(8)) {
                shop.set(x, 4, 1, Mix.COPPER);
                shop.set(x, 5, 0, Mix.COPPER);
            }
        }
        for (int x : new int[] {0, 6, 13, 21}) {
            for (int y = 0; y < 4; y++) {
                shop.set(x, y, 1, Mix.TRIM);
            }
        }
        for (int[] opening : new int[][] {{2, 3}, {8, 4}, {15, 4}}) {
            for (int x = opening[0]; x < opening[0] + opening[1]; x++) {
                boolean door = x == opening[0] + 1;
                for (int y = door ? 0 : 1; y < 3; y++) {
                    shop.set(x, y, 0, "air");
                    if (!door && c.chance(45)) {
                        shop.set(x, y, 0, c.any("spruce_planks", "gray_stained_glass_pane"));
                    }
                }
            }
        }
        for (int x : new int[] {7, 14}) {
            for (int z = -5; z <= -1; z++) {
                for (int y = 0; y < 4; y++) {
                    shop.set(x, y, z, z == -3 && y < 2 ? "air" : "light_gray_terracotta");
                }
            }
        }
        Interior.furnish(shop, Use.HARDWARE, 1, -5, 6, -1, 0);
        Interior.furnish(shop, Use.STORE, 8, -5, 13, -1, 0);
        Interior.furnish(shop, Use.OFFICE, 15, -5, 20, -1, 0);
        shop.sign(11, 3, 1, "spruce", DyeColor.LIGHT_GRAY, "해안주유소", "", "휘발유 없음", "경유 없음");
        Roof.vents(shop, 16, -4, 5);
        // 지붕. 가장자리는 두껍고 안쪽은 얇다.
        Canvas canopy = c.at(x0 + 3, 0, -13, 0);
        for (int x = 0; x < 18; x++) {
            for (int z = 0; z < 8; z++) {
                boolean rim = x == 0 || x == 17 || z == 0 || z == 7;
                if (rim || !c.chance(6)) {
                    canopy.set(x, 6, z, Mix.OLIVE);
                }
                if (rim && !c.chance(6)) {
                    canopy.set(x, 7, z, Mix.COPPER);
                } else if (!rim && c.chance(16)) {
                    canopy.set(x, 5, z, "iron_chain");
                }
            }
        }
        for (int x : new int[] {2, 15}) {
            for (int z : new int[] {2, 5}) {
                for (int y = 0; y < 6; y++) {
                    canopy.set(x, y, z, y == 0 ? "polished_andesite" : Mix.TRIM.body());
                }
            }
        }
        canopy.set(8, 5, 3, "waxed_copper_bulb[lit=false]");
        for (int x = 4; x < 14; x++) {
            canopy.set(x, 0, 3, "smooth_stone_slab");
            canopy.set(x, 0, 4, "smooth_stone_slab");
        }
        for (int x : new int[] {5, 11}) {
            canopy.set(x, 0, 3, "waxed_cut_copper");
            canopy.set(x + 1, 0, 3, "waxed_cut_copper");
            canopy.set(x, 1, 3, "iron_block");
            canopy.set(x + 1, 1, 3, "light_gray_concrete");
            canopy.set(x, 2, 3, "waxed_cut_copper");
            canopy.set(x + 1, 2, 3, "waxed_cut_copper");
            canopy.set(x, 1, 4, "iron_trapdoor[facing=south,open=true]");
            canopy.set(x + 2, 1, 3, "polished_blackstone_wall");
            canopy.set(x + 2, 0, 3, "polished_blackstone_wall");
        }
    }

    /** 판자로 막은 녹색 2층 상점. */
    private void storefront(int x0) {
        Building.raise(c.at(x0, 0, -8, 0), new Plan(15, 13, 2, Mix.OLIVE, Mix.OLIVE,
                List.of(new Shop(Use.STORE, "window", "waxed_cut_copper", "brown_terracotta", "",
                        "해안슈퍼", "담배 우편", "")),
                Use.APARTMENT, List.of("antenna"), -1));
        Canvas shop = c.at(x0, 0, -8, 0);
        for (int x = -1; x <= 15; x++) {
            shop.set(x, 9, 1, Mix.COPPER);
            if (!c.chance(10)) {
                shop.set(x, 9, 2, "waxed_cut_copper_slab[type=top]");
            }
        }
    }

    private void harbour() {
        // 부두
        for (int z = 8; z <= 27; z++) {
            for (int x = -58; x <= -54; x++) {
                if (!c.chance(6)) {
                    c.set(x, -1, z, "spruce_planks");
                }
            }
            for (int x : new int[] {-59, -53}) {
                boolean post = z % 5 == 0;
                if (post) {
                    for (int y = -12; y <= 1; y++) {
                        c.set(x, y, z, "oak_log");
                    }
                } else if (!c.chance(12)) {
                    c.set(x, 0, z, "dark_oak_fence");
                    c.set(x, -1, z, "dark_oak_slab[type=top]");
                }
            }
        }
        for (int x = -58; x <= -54; x++) {
            c.set(x, 0, 6, "air");
            c.set(x, 1, 6, "air");
        }
        c.loot(-54, 0, 24, "up");
        c.add(-58, 0, 22, "barrel[facing=up]");
        boat(c.at(-48, -4, 13, 0));
        // 부두에서 배로 건너가는 널판
        for (int x = -53; x <= -49; x++) {
            c.set(x, 0, 17, "air");
            c.set(x, -1, 17, "spruce_planks");
        }
    }

    /** 기울지 않은 채 녹슨 예인선. 갑판에 올라설 수 있다. */
    private void boat(Canvas b) {
        for (int x = 0; x < 24; x++) {
            int half = x < 2 ? 2 : x > 18 ? Math.max(0, 3 - (x - 18) / 2) : 3;
            for (int z = -half; z <= half; z++) {
                boolean hull = Math.abs(z) == half || x == 0;
                for (int y = -2; y < 3; y++) {
                    if (hull) {
                        b.set(x, y, 4 + z, y < 0 ? "brown_concrete" : Mix.COPPER.body());
                    } else {
                        b.set(x, y, 4 + z, y == 2 ? "spruce_planks" : "air");
                    }
                }
                if (hull && x % 4 != 1) {
                    b.set(x, 3, 4 + z, "dark_oak_slab");
                }
            }
        }
        for (int x = 4; x < 10; x++) {
            for (int z = 2; z <= 6; z++) {
                boolean wall = x == 4 || x == 9 || z == 2 || z == 6;
                for (int y = 3; y < 6; y++) {
                    boolean glass = y == 4 && (x + z) % 2 == 0;
                    b.set(x, y, z, wall ? glass ? "gray_stained_glass_pane" : Mix.COPPER.body() : "air");
                }
                b.set(x, 6, z, "dark_oak_slab");
            }
        }
        b.set(4, 3, 4, "air");
        b.set(4, 4, 4, "air");
        b.loot(8, 3, 3, "west");
        b.set(8, 3, 5, "lectern[facing=west]");
        for (int y = 6; y < 14; y++) {
            b.set(12, y - 3, 4, "dark_oak_fence");
        }
        for (int i = 1; i < 8; i++) {
            b.set(12 + i, 10 - i / 3, 4, "dark_oak_fence");
        }
        b.set(19, 7, 4, "iron_chain");
        b.set(19, 6, 4, "iron_chain");
        for (int y = 7; y < 11; y++) {
            b.set(6, y, 4, "iron_bars");
        }
    }
}

package zbs.plugin.world;

import java.util.Locale;
import java.util.Random;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.block.sign.Side;
import org.bukkit.persistence.PersistentDataType;

/**
 * Phase 1 검증용 거리 하나. 전용 월드에만 짓기 때문에 기존 맵은 건드리지 않는다.
 * 난수 시드를 고정해 언제 만들어도 같은 모양이다.
 *
 * <p>Phase 3에서 구조물 템플릿이 들어오면 이 클래스는 지운다.
 */
public final class TestTown {

    public static final String WORLD = "zbs_test";

    private static final NamespacedKey BUILT = new NamespacedKey("zbs", "test_town_built");

    private static final String LAYERS = """
            {"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:stone","height":4},\
            {"block":"minecraft:dirt","height":3},{"block":"minecraft:grass_block","height":1}],\
            "biome":"minecraft:plains"}""";

    private static final Material[] ASPHALT = {Material.GRAY_CONCRETE_POWDER, Material.GRAY_CONCRETE_POWDER,
        Material.CYAN_TERRACOTTA, Material.CYAN_TERRACOTTA, Material.TUFF, Material.GRAVEL};
    private static final Material[] PAVING = {Material.SMOOTH_STONE, Material.ANDESITE, Material.ANDESITE,
        Material.STONE, Material.CRACKED_STONE_BRICKS, Material.MOSSY_COBBLESTONE};
    private static final Material[] PLASTER = {Material.WHITE_TERRACOTTA, Material.WHITE_TERRACOTTA,
        Material.LIGHT_GRAY_TERRACOTTA, Material.CALCITE, Material.DIORITE};
    private static final Material[] BRICK = {Material.BRICKS, Material.BRICKS, Material.BRICKS, Material.GRANITE,
        Material.TERRACOTTA};
    private static final Material[] CONCRETE = {Material.LIGHT_GRAY_CONCRETE, Material.LIGHT_GRAY_CONCRETE,
        Material.ANDESITE, Material.STONE, Material.LIGHT_GRAY_CONCRETE_POWDER};
    private static final Material[] RUBBLE = {Material.COBBLESTONE, Material.GRAVEL, Material.COBBLESTONE_SLAB,
        Material.BRICK_SLAB, Material.ANDESITE_SLAB, Material.TUFF_SLAB};

    private final World world;
    private final int ground;
    private final Random random = new Random(20261225);
    private final BiConsumer<Block, String> lootMarker;

    private TestTown(World world, BiConsumer<Block, String> lootMarker) {
        this.world = world;
        this.ground = world.getHighestBlockYAt(0, 0) + 1;
        this.lootMarker = lootMarker;
    }

    /** 있으면 불러오고, 없으면 새로 지어서 돌려준다. */
    public static World open(BiConsumer<Block, String> lootMarker) {
        World loaded = Bukkit.getWorld(WORLD);
        if (loaded != null) {
            return loaded;
        }
        World world = Bukkit.createWorld(WorldCreator.name(WORLD).type(WorldType.FLAT).generatorSettings(LAYERS)
                .generateStructures(false));
        if (!world.getPersistentDataContainer().has(BUILT)) {
            new TestTown(world, lootMarker).build();
            world.getPersistentDataContainer().set(BUILT, PersistentDataType.BOOLEAN, true);
            mainWorld().getPersistentDataContainer().set(BUILT, PersistentDataType.BOOLEAN, true);
        }
        return world;
    }

    /** 서버는 추가 월드를 스스로 불러오지 않는다. 지은 적이 있으면 시작할 때 다시 연다. */
    public static void reopen(BiConsumer<Block, String> lootMarker) {
        if (mainWorld().getPersistentDataContainer().has(BUILT)) {
            open(lootMarker);
        }
    }

    private static World mainWorld() {
        return Bukkit.getWorlds().getFirst();
    }

    private void build() {
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setTime(11800);
        street();
        store(-32, -18);
        shops(-50, 8);
        house(-8, 9);
        fuelStation(6, -22);
        checkpoint(36);
        wreck(-22, -2, Material.WHITE_CONCRETE, Material.LIGHT_GRAY_CONCRETE, true);
        wreck(13, 2, Material.GREEN_TERRACOTTA, Material.GREEN_CONCRETE, false);
        wreck(28, -3, Material.RED_TERRACOTTA, Material.RED_CONCRETE, true);
        overgrowth();
        Location spawn = new Location(world, -58.5, ground, 0.5, -90, 0);
        world.setSpawnLocation(spawn);
    }

    private void street() {
        for (int x = -70; x <= 80; x++) {
            for (int z = -4; z <= 4; z++) {
                set(x, -1, z, pick(ASPHALT));
            }
            if (Math.floorMod(x, 7) < 4 && random.nextInt(4) != 0) {
                set(x, -1, 0, random.nextInt(3) == 0 ? Material.YELLOW_TERRACOTTA : Material.YELLOW_CONCRETE_POWDER);
            }
            for (int z : new int[] {-6, -5, 5, 6}) {
                set(x, -1, z, pick(PAVING));
            }
        }
        // 가로등은 간격도 상태도 제각각이다.
        lamp(-52, -6, 6, true);
        lamp(-33, 6, 6, false);
        lamp(-11, -6, 3, false);
        lamp(12, 6, 6, true);
        lamp(33, -6, 5, false);
        // 도로 함몰
        for (int x = 1; x <= 5; x++) {
            for (int z = -2; z <= 1; z++) {
                if (Math.hypot(x - 3, z + 0.5) < 2.3) {
                    set(x, -1, z, Material.AIR);
                    set(x, -2, z, random.nextBoolean() ? Material.GRAVEL : Material.COARSE_DIRT);
                }
            }
        }
    }

    private void lamp(int x, int z, int height, boolean lit) {
        for (int y = 0; y < height; y++) {
            set(x, y, z, y == 0 ? Material.POLISHED_ANDESITE : Material.ANDESITE_WALL);
        }
        if (height < 6) {
            // 꺾여 쓰러진 기둥
            for (int i = 1; i <= 6 - height; i++) {
                set(x + i, 0, z, Material.ANDESITE_WALL);
            }
            return;
        }
        int reach = z < 0 ? 1 : -1;
        set(x, height, z, Material.ANDESITE_SLAB);
        set(x, height, z + reach, Material.ANDESITE_SLAB);
        set(x, height - 1, z + reach, lit ? data("minecraft:lantern[hanging=true]") : data("minecraft:iron_chain"));
    }

    /** 편의점: 유리 전면이 깨지고 진열대가 쓰러져 있다. 전리품은 진열대 뒤와 창고에 있다. */
    private void store(int x0, int z0) {
        int w = 15;
        int d = 11;
        floor(x0, z0, w, d, Material.SMOOTH_QUARTZ, Material.WHITE_CONCRETE, Material.DIORITE);
        walls(x0, z0, w, d, 4, PLASTER);
        roof(x0, z0, w, d, 4, Material.SMOOTH_STONE_SLAB, 0.03);
        int front = z0 + d - 1;
        for (int x = x0 + 1; x < x0 + w - 1; x++) {
            boolean door = x == x0 + 10 || x == x0 + 11;
            for (int y = 0; y < 3; y++) {
                boolean broken = door || random.nextInt(100) < 45;
                set(x, y, front, broken ? Material.AIR : Material.GLASS_PANE);
            }
            if (!door && random.nextInt(3) == 0) {
                set(x, 0, front + 1, data("minecraft:light_gray_carpet"));
            }
            // 바랜 간판 띠. 군데군데 떨어져 나갔다.
            if (random.nextInt(6) != 0) {
                set(x, 3, front + 1, x % 5 == 0 ? Material.WHITE_TERRACOTTA : Material.GREEN_TERRACOTTA);
            }
        }
        connect(x0, 0, front, w, 3);
        sign(x0 + 7, 3, front + 2, BlockFace.SOUTH, Material.BIRCH_WALL_SIGN, DyeColor.GRAY, "", "해안로 편의점",
                "24시", "");
        for (int row = 0; row < 3; row++) {
            int z = z0 + 3 + row * 2;
            for (int x = x0 + 2; x < x0 + 8; x++) {
                if (row == 1 && x > x0 + 4) {
                    // 이 줄은 넘어져 바닥에 널려 있다.
                    set(x, 0, z, data("minecraft:spruce_trapdoor[half=bottom,open=false]"));
                    continue;
                }
                set(x, 0, z, data("minecraft:spruce_slab[type=top]"));
                if (random.nextInt(3) == 0) {
                    set(x, 1, z, data("minecraft:spruce_trapdoor[half=bottom,open=false]"));
                }
            }
        }
        for (int z = z0 + 5; z < z0 + 9; z++) {
            set(x0 + 12, 0, z, Material.SMOOTH_STONE);
        }
        set(x0 + 12, 1, z0 + 6, data("minecraft:heavy_weighted_pressure_plate"));
        // 창고 칸막이
        for (int x = x0 + 9; x < x0 + w - 1; x++) {
            for (int y = 0; y < 4; y++) {
                if (x != x0 + 10 || y > 1) {
                    set(x, y, z0 + 3, Material.LIGHT_GRAY_TERRACOTTA);
                }
            }
        }
        loot(x0 + 13, 0, z0 + 1, "up");
        loot(x0 + 12, 0, z0 + 1, "south");
        loot(x0 + 1, 0, z0 + 1, "south");
        loot(x0 + 13, 0, z0 + 7, "west");
        set(x0 + 5, 3, z0 + 5, data("minecraft:redstone_lamp"));
        set(x0 + 3, 3, z0 + 1, data("minecraft:cobweb"));
        set(x0 + 9, 0, z0 + 1, data("minecraft:cobweb"));
    }

    /** 잠긴 셔터가 늘어선 상가. 가운데 칸만 뜯겨 있다. */
    private void shops(int x0, int z0) {
        int w = 17;
        int d = 9;
        floor(x0, z0, w, d, Material.STONE, Material.ANDESITE, Material.POLISHED_ANDESITE);
        walls(x0, z0, w, d, 5, CONCRETE);
        roof(x0, z0, w, d, 5, Material.ANDESITE_SLAB, 0.02);
        for (int unit = 0; unit < 3; unit++) {
            int left = x0 + 1 + unit * 5 + (unit == 2 ? 1 : 0);
            for (int x = left; x < left + 4; x++) {
                for (int y = 0; y < 3; y++) {
                    boolean torn = unit == 1 && (y == 0 || (y == 1 && x != left + 3));
                    set(x, y, z0, torn ? Material.AIR
                            : unit == 0 ? Material.WAXED_WEATHERED_CUT_COPPER : Material.WAXED_EXPOSED_CUT_COPPER);
                }
            }
            if (unit > 0) {
                int wall = left - 1;
                for (int z = z0 + 1; z < z0 + d - 1; z++) {
                    for (int y = 0; y < 5; y++) {
                        set(wall, y, z, pick(CONCRETE));
                    }
                }
            }
        }
        sign(x0 + 3, 3, z0 - 1, BlockFace.NORTH, Material.SPRUCE_WALL_SIGN, DyeColor.LIGHT_GRAY, "", "대성철물",
                "공구 · 수도", "");
        sign(x0 + 8, 3, z0 - 1, BlockFace.NORTH, Material.BIRCH_WALL_SIGN, DyeColor.BROWN, "", "해안약국", "", "");
        sign(x0 + 14, 3, z0 - 1, BlockFace.NORTH, Material.DARK_OAK_WALL_SIGN, DyeColor.LIGHT_GRAY, "임대", "문의",
                "", "");
        loot(x0 + 7, 0, z0 + 7, "north");
        loot(x0 + 9, 0, z0 + 5, "west");
        set(x0 + 6, 0, z0 + 4, data("minecraft:spruce_stairs[facing=east,half=top]"));
        set(x0 + 8, 0, z0 + 3, data("minecraft:spruce_trapdoor[open=true,facing=west]"));
        rubble(x0 + 8, z0 - 2, 2, 7);
    }

    /** 2층 벽돌 주택. 북동쪽 모서리가 무너져 2층으로 올라갈 잔해 비탈이 생겼다. */
    private void house(int x0, int z0) {
        int w = 13;
        int d = 11;
        floor(x0, z0, w, d, Material.SPRUCE_PLANKS, Material.SPRUCE_PLANKS, Material.DARK_OAK_PLANKS);
        walls(x0, z0, w, d, 8, BRICK);
        for (int x = x0 + 1; x < x0 + w - 1; x++) {
            for (int z = z0 + 1; z < z0 + d - 1; z++) {
                set(x, 3, z, Material.SPRUCE_PLANKS);
            }
        }
        for (int row = 0; row <= d / 2 + 1; row++) {
            for (int x = x0 - 1; x <= x0 + w; x++) {
                if (random.nextInt(12) != 0) {
                    set(x, 8 + row - 1, z0 - 1 + row, data("minecraft:deepslate_tile_stairs[facing=south]"));
                    set(x, 8 + row - 1, z0 + d - row, data("minecraft:deepslate_tile_stairs[facing=north]"));
                }
            }
        }
        // 앞문과 창문
        set(x0 + 4, 0, z0, Material.AIR);
        set(x0 + 4, 1, z0, Material.AIR);
        for (int[] window : new int[][] {{2, 1}, {7, 1}, {2, 5}, {6, 5}}) {
            for (int dx = 0; dx < 2; dx++) {
                set(x0 + window[0] + dx, window[1], z0, random.nextBoolean() ? Material.AIR : Material.GLASS_PANE);
                set(x0 + window[0] + dx, window[1], z0 + d - 1,
                        random.nextInt(3) == 0 ? Material.AIR : Material.SPRUCE_FENCE);
            }
        }
        // 무너진 모서리
        for (int x = x0 + 6; x <= x0 + w; x++) {
            for (int z = z0 - 1; z <= z0 + 6; z++) {
                double reach = Math.hypot(x0 + w - x, z - z0 + 1);
                for (int y = 0; y < 16; y++) {
                    if (reach < 3.2 + y * 0.45 + random.nextDouble() * 0.9 && y > 0) {
                        set(x, y, z, Material.AIR);
                    }
                }
            }
        }
        for (int step = 0; step < 4; step++) {
            for (int dz = 0; dz < 3; dz++) {
                for (int y = 0; y < 3 - step; y++) {
                    set(x0 + 8 + step, y, z0 + 2 + dz, random.nextBoolean() ? Material.COBBLESTONE : Material.BRICKS);
                }
                set(x0 + 8 + step, Math.max(0, 3 - step), z0 + 2 + dz,
                        random.nextBoolean() ? Material.BRICK_SLAB : Material.COBBLESTONE_SLAB);
            }
        }
        rubble(x0 + w + 1, z0 + 1, 3, 16);
        // 1층 부엌, 2층 침실
        set(x0 + 1, 0, z0 + 8, Material.SMOKER);
        set(x0 + 1, 0, z0 + 7, Material.CAULDRON);
        set(x0 + 4, 0, z0 + 6, Material.SPRUCE_FENCE);
        set(x0 + 4, 1, z0 + 6, Material.SPRUCE_PRESSURE_PLATE);
        set(x0 + 5, 0, z0 + 6, data("minecraft:spruce_stairs[facing=east]"));
        loot(x0 + 1, 0, z0 + 9, "up");
        loot(x0 + 1, 4, z0 + 9, "east");
        loot(x0 + 5, 4, z0 + 9, "up");
        set(x0 + 2, 4, z0 + 7, Material.LIGHT_GRAY_WOOL);
        set(x0 + 3, 4, z0 + 7, Material.WHITE_WOOL);
        set(x0 + 1, 6, z0 + 1, Material.COBWEB);
    }

    /** 주유소. 지붕 한쪽 기둥이 꺾여 내려앉았다. */
    private void fuelStation(int x0, int z0) {
        for (int x = x0; x < x0 + 20; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                set(x, -1, z, pick(ASPHALT));
            }
        }
        for (int x = x0 + 3; x < x0 + 17; x++) {
            int sag = Math.max(0, (x - x0 - 11) / 2);
            for (int z = z0 + 7; z < z0 + 14; z++) {
                boolean edge = x == x0 + 3 || x == x0 + 16 || z == z0 + 7 || z == z0 + 13;
                if (random.nextInt(18) != 0) {
                    set(x, 5 - sag, z, edge ? Material.ORANGE_TERRACOTTA : Material.LIGHT_GRAY_CONCRETE);
                }
            }
        }
        for (int[] pillar : new int[][] {{5, 9, 5}, {5, 11, 5}, {15, 9, 2}, {15, 11, 3}}) {
            for (int y = 0; y < pillar[2]; y++) {
                set(x0 + pillar[0], y, z0 + pillar[1], Material.POLISHED_ANDESITE);
            }
        }
        for (int x : new int[] {x0 + 7, x0 + 10, x0 + 13}) {
            set(x, 0, z0 + 10, Material.SMOOTH_STONE);
            if (x != x0 + 13) {
                set(x, 1, z0 + 10, Material.GRAY_CONCRETE);
                set(x, 2, z0 + 10, Material.SMOOTH_STONE_SLAB);
            }
        }
        // 사무실
        floor(x0 + 4, z0, 9, 6, Material.SMOOTH_STONE, Material.STONE, Material.ANDESITE);
        walls(x0 + 4, z0, 9, 6, 4, CONCRETE);
        roof(x0 + 4, z0, 9, 6, 4, Material.STONE_SLAB, 0.05);
        for (int y = 0; y < 2; y++) {
            set(x0 + 6, y, z0 + 5, Material.AIR);
        }
        for (int x = x0 + 8; x < x0 + 11; x++) {
            set(x, 1, z0 + 5, random.nextBoolean() ? Material.AIR : Material.GLASS_PANE);
        }
        sign(x0 + 7, 2, z0 + 6, BlockFace.SOUTH, Material.SPRUCE_WALL_SIGN, DyeColor.LIGHT_GRAY, "해안주유소", "",
                "휘발유 없음", "경유 없음");
        loot(x0 + 11, 0, z0 + 1, "west");
        loot(x0 + 5, 0, z0 + 1, "up");
        set(x0 + 9, 0, z0 + 3, data("minecraft:smooth_stone_slab[type=top]"));
        set(x0 + 10, 0, z0 + 3, data("minecraft:smooth_stone_slab[type=top]"));
    }

    /** 도로를 막은 군 검문소. Tier 2 전리품이 있다. */
    private void checkpoint(int x0) {
        // 지그재그 차단벽
        for (int z = -4; z <= 1; z++) {
            barrier(x0, z);
        }
        for (int z = -1; z <= 4; z++) {
            barrier(x0 + 6, z);
        }
        set(x0, 0, -3, Material.AIR);
        set(x0, 1, -3, Material.AIR);
        for (int[] bag : new int[][] {{9, -4}, {10, -4}, {11, -4}, {11, -3}, {9, 4}, {10, 4}, {11, 4}, {12, 3}}) {
            set(x0 + bag[0], 0, bag[1], Material.PACKED_MUD);
            if (random.nextInt(3) != 0) {
                set(x0 + bag[0], 1, bag[1], Material.MUD_BRICK_SLAB);
            }
        }
        tent(x0 + 10, 9);
        tent(x0 + 17, 11);
        // 감시대
        int tx = x0 + 16;
        int tz = -13;
        for (int[] leg : new int[][] {{0, 0}, {4, 0}, {0, 4}, {4, 4}}) {
            for (int y = 0; y < 6; y++) {
                set(tx + leg[0], y, tz + leg[1], Material.STRIPPED_SPRUCE_LOG);
            }
        }
        for (int x = tx; x <= tx + 4; x++) {
            for (int z = tz; z <= tz + 4; z++) {
                set(x, 6, z, Material.SPRUCE_PLANKS);
                boolean rim = x == tx || x == tx + 4 || z == tz || z == tz + 4;
                if (rim && random.nextInt(7) != 0) {
                    set(x, 7, z, Material.PACKED_MUD);
                }
            }
        }
        for (int y = 0; y <= 6; y++) {
            set(tx + 2, y, tz + 5, data("minecraft:ladder[facing=south]"));
            if (y < 6) {
                set(tx + 2, y, tz + 4, Material.STRIPPED_SPRUCE_LOG);
            }
        }
        set(tx + 2, 7, tz + 4, Material.AIR);
        loot(tx + 1, 7, tz + 1, "up");
        // 컨테이너 사무실
        for (int x = x0 + 4; x < x0 + 13; x++) {
            for (int z = -14; z < -9; z++) {
                boolean wall = x == x0 + 4 || x == x0 + 12 || z == -14 || z == -10;
                set(x, -1, z, Material.SPRUCE_PLANKS);
                set(x, 3, z, Material.GREEN_TERRACOTTA);
                for (int y = 0; y < 3 && wall; y++) {
                    set(x, y, z, (x + z) % 2 == 0 ? Material.GREEN_TERRACOTTA : Material.GREEN_CONCRETE);
                }
            }
        }
        set(x0 + 6, 0, -10, Material.AIR);
        set(x0 + 6, 1, -10, Material.AIR);
        set(x0 + 9, 1, -10, Material.IRON_BARS);
        loot(x0 + 11, 0, -13, "west");
        loot(x0 + 5, 0, -13, "up");
        sign(x0 + 8, 1, -9, BlockFace.SOUTH, Material.SPRUCE_WALL_SIGN, DyeColor.LIGHT_GRAY, "제3검문소", "",
                "신분증 제시", "야간 통행 금지");
        sign(x0 - 1, 0, 1, BlockFace.WEST, Material.BIRCH_WALL_SIGN, DyeColor.BLACK, "", "정지", "", "");
    }

    private void barrier(int x, int z) {
        set(x, 0, z, random.nextInt(4) == 0 ? Material.CRACKED_STONE_BRICKS : Material.SMOOTH_STONE);
        if (random.nextInt(5) != 0) {
            set(x, 1, z, Math.floorMod(z, 3) == 0 ? Material.ORANGE_TERRACOTTA : Material.SMOOTH_STONE_SLAB);
        }
    }

    private void tent(int x0, int z0) {
        for (int x = x0; x < x0 + 6; x++) {
            for (int i = 0; i < 3; i++) {
                if (random.nextInt(9) != 0) {
                    set(x, i, z0 + i, Material.GREEN_WOOL);
                }
                if (random.nextInt(9) != 0) {
                    set(x, i, z0 + 5 - i, Material.GREEN_WOOL);
                }
            }
        }
        loot(x0 + 4, 0, z0 + 2, "up");
        set(x0 + 2, 0, z0 + 3, Material.LIGHT_GRAY_CARPET);
    }

    /** 버려진 승용차. */
    private void wreck(int x0, int z0, Material body, Material panel, boolean burnt) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 2; z++) {
                boolean wheel = x == 1 || x == 3;
                set(x0 + x, 0, z0 + z, wheel ? Material.POLISHED_BLACKSTONE : random.nextBoolean() ? body : panel);
            }
        }
        for (int x = 1; x < 4; x++) {
            for (int z = 0; z < 2; z++) {
                set(x0 + x, 1, z0 + z, burnt && random.nextInt(3) == 0 ? Material.AIR
                        : x == 2 ? body : Material.GRAY_STAINED_GLASS);
            }
        }
        if (burnt) {
            set(x0 + 4, 0, z0, Material.COAL_BLOCK);
            set(x0 + 5, 0, z0 + 1, Material.GRAY_CARPET);
        } else {
            set(x0, 1, z0, data("minecraft:iron_trapdoor[open=true,facing=east]"));
        }
    }

    private void overgrowth() {
        Material[] weeds = {Material.SHORT_GRASS, Material.SHORT_GRASS, Material.FERN, Material.DEAD_BUSH,
            Material.LEAF_LITTER};
        for (int x = -70; x <= 80; x++) {
            for (int z = -40; z <= 40; z++) {
                Block floor = at(x, -1, z);
                Block above = at(x, 0, z);
                if (!above.isEmpty()) {
                    continue;
                }
                if (floor.getType() == Material.GRASS_BLOCK) {
                    int roll = random.nextInt(100);
                    if (roll < 26) {
                        above.setType(weeds[random.nextInt(weeds.length)], false);
                    } else if (roll < 34) {
                        floor.setType(Material.COARSE_DIRT, false);
                    }
                } else if (Math.abs(z) <= 6 && random.nextInt(60) == 0) {
                    floor.setType(Material.MOSS_BLOCK, false);
                    above.setType(Material.SHORT_GRASS, false);
                }
            }
        }
        for (int[] tree : new int[][] {{-62, -14}, {-40, 26}, {-12, 28}, {-6, -16}, {30, 14}, {31, -18}, {66, 12},
            {-60, 22}, {20, 24}, {70, -16}}) {
            deadTree(tree[0], tree[1]);
        }
    }

    private void deadTree(int x, int z) {
        int height = 4 + random.nextInt(4);
        for (int y = 0; y < height; y++) {
            set(x, y, z, Material.OAK_LOG);
        }
        for (int i = 0; i < 4; i++) {
            BlockFace face = new BlockFace[] {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}[i];
            int y = height - 1 - random.nextInt(3);
            int reach = random.nextInt(3);
            for (int r = 1; r <= reach; r++) {
                set(x + face.getModX() * r, y + r / 2, z + face.getModZ() * r, Material.OAK_WOOD);
            }
        }
    }

    private void floor(int x0, int z0, int w, int d, Material... mix) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                set(x, -1, z, pick(mix));
            }
        }
    }

    private void walls(int x0, int z0, int w, int d, int height, Material[] mix) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                if (x == x0 || x == x0 + w - 1 || z == z0 || z == z0 + d - 1) {
                    for (int y = 0; y < height; y++) {
                        set(x, y, z, pick(mix));
                    }
                }
            }
        }
    }

    private void roof(int x0, int z0, int w, int d, int y, Material material, double holes) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                if (random.nextDouble() >= holes) {
                    set(x, y, z, material);
                }
            }
        }
    }

    private void rubble(int x0, int z0, int radius, int pieces) {
        for (int i = 0; i < pieces; i++) {
            int x = x0 + random.nextInt(-radius, radius + 1);
            int z = z0 + random.nextInt(-radius, radius + 1);
            if (at(x, 0, z).isEmpty()) {
                set(x, 0, z, pick(RUBBLE));
            }
        }
    }

    /** 유리판과 울타리는 물리 갱신 없이 놓으면 기둥만 남으므로 이웃과 잇는다. */
    private void connect(int x0, int y0, int z, int w, int h) {
        for (int x = x0; x < x0 + w; x++) {
            for (int y = y0; y < y0 + h; y++) {
                Block block = at(x, y, z);
                if (block.getBlockData() instanceof MultipleFacing pane) {
                    pane.setFace(BlockFace.EAST, !at(x + 1, y, z).isEmpty());
                    pane.setFace(BlockFace.WEST, !at(x - 1, y, z).isEmpty());
                    block.setBlockData(pane, false);
                }
            }
        }
    }

    private void loot(int x, int y, int z, String facing) {
        set(x, y, z, data("minecraft:barrel[facing=" + facing + "]"));
        lootMarker.accept(at(x, y, z), "zone");
    }

    private void sign(int x, int y, int z, BlockFace face, Material material, DyeColor color, String... lines) {
        set(x, y, z, data("minecraft:" + material.getKey().getKey() + "[facing=" + face.name().toLowerCase(Locale.ROOT) + "]"));
        Sign sign = (Sign) at(x, y, z).getState();
        for (int i = 0; i < lines.length; i++) {
            sign.getSide(Side.FRONT).line(i, Component.text(lines[i]));
        }
        sign.getSide(Side.FRONT).setColor(color);
        sign.setWaxed(true);
        sign.update(true, false);
    }

    private Material pick(Material[] mix) {
        return mix[random.nextInt(mix.length)];
    }

    private Block at(int x, int y, int z) {
        return world.getBlockAt(x, ground + y, z);
    }

    private void set(int x, int y, int z, Material material) {
        at(x, y, z).setType(material, false);
    }

    private void set(int x, int y, int z, BlockData data) {
        at(x, y, z).setBlockData(data, false);
    }

    private static BlockData data(String value) {
        return Bukkit.createBlockData(value);
    }
}

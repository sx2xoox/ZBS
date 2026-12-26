package zbs.plugin.world.build;

import java.util.function.BiConsumer;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataType;

/**
 * 시안을 옮긴 견본 구역. 안개 해안 거리, 늦가을 구도심 교차로, 구도심 남역이 한 줄로 이어진다.
 * 전용 월드에만 짓고, 시드를 고정해 언제 만들어도 같은 모양이다.
 *
 * <p>Phase 3의 전체 맵은 여기 쓰인 {@link Building}, {@link House}, {@link Props}를 부품으로 쓴다.
 */
public final class SampleMap {

    public static final String WORLD = "zbs_sample";

    private static final NamespacedKey BUILT = new NamespacedKey("zbs", "sample_built");
    private static final int MIN_X = -126;
    private static final int MAX_X = 168;
    private static final int MIN_Z = -96;
    private static final int MAX_Z = 74;

    private SampleMap() {
    }

    /** 있으면 불러오고, 없으면 새로 지어서 돌려준다. */
    public static World open(BiConsumer<Block, String> lootMarker) {
        World loaded = Bukkit.getWorld(WORLD);
        if (loaded != null) {
            return loaded;
        }
        // 26.4 빌드 71은 일반 월드에서 사용자 지형을 무시한다. 평지 월드에서는 제대로 부른다.
        World world = Bukkit.createWorld(WorldCreator.name(WORLD).type(WorldType.FLAT).generator(new Terrain())
                .generateStructures(false));
        if (!world.getPersistentDataContainer().has(BUILT)) {
            build(world, lootMarker);
            world.getPersistentDataContainer().set(BUILT, PersistentDataType.BOOLEAN, true);
            mainWorld().getPersistentDataContainer().set(BUILT, PersistentDataType.BOOLEAN, true);
        }
        return world;
    }

    /** @param name town, station. 그 밖에는 해안 거리 입구 */
    public static Location spot(World world, String name) {
        return switch (name) {
            case "town" -> new Location(world, 108.5, Terrain.GROUND + 1, 12.5, 160, 0);
            case "station" -> new Location(world, 88.5, Terrain.GROUND + 1 + Station.PLATFORM, 0.5, 90, 0);
            default -> world.getSpawnLocation();
        };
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

    private static void build(World world, BiConsumer<Block, String> lootMarker) {
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setTime(1200);
        Canvas canvas = new Canvas(world, Terrain.GROUND + 1, 20261225, lootMarker);
        new Coast(canvas).build();
        new Downtown(canvas).build();
        new Station(canvas).build();
        overgrow(world, canvas);
        canvas.connect();
        world.setSpawnLocation(new Location(world, -112.5, Terrain.GROUND + 1, 0.5, -90, 0));
    }

    /** 흙에는 풀과 나무, 금 간 길에는 잡초를 놓는다. */
    private static void overgrow(World world, Canvas c) {
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                int y = world.getHighestBlockYAt(x, z) - Terrain.GROUND - 1;
                Material floor = c.block(x, y, z).getType();
                boolean soil = floor == Material.GRASS_BLOCK || floor == Material.MOSS_BLOCK
                        || floor == Material.COARSE_DIRT || floor == Material.PODZOL;
                if (!soil || !c.empty(x, y + 1, z)) {
                    continue;
                }
                boolean paved = y == -1 && z > -20 && z < 12;
                int roll = c.between(0, 999);
                if (!paved && z < -21 && roll < (y > 9 ? 42 : 7) && clear(c, x, y + 1, z)) {
                    Props.tree(c, x, y + 1, z);
                } else if (roll < 330) {
                    c.set(x, y + 1, z, c.any("short_grass", "short_grass", "fern", "short_grass", "fern", "dead_bush"));
                } else if (roll < 380 && c.empty(x, y + 2, z)) {
                    c.set(x, y + 1, z, "tall_grass[half=lower]");
                    c.set(x, y + 2, z, "tall_grass[half=upper]");
                } else if (roll < 395) {
                    c.set(x, y + 1, z, "oak_leaves");
                }
            }
        }
    }

    /** 나무가 건물이나 계단을 덮지 않게 둘레를 본다. */
    private static boolean clear(Canvas c, int x, int y, int z) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                Material near = c.block(x + dx, y + 2, z + dz).getType();
                if (!near.isAir() && !near.name().endsWith("_LEAVES") && near != Material.GRASS_BLOCK
                        && near != Material.DIRT && near != Material.COARSE_DIRT) {
                    return false;
                }
            }
        }
        return true;
    }
}

package zbs.plugin.world.build;

import java.util.List;
import java.util.Random;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

/** 견본 구역의 지형. 남쪽은 바다, 북쪽은 계단식 비탈을 지나 야산으로 이어진다. */
final class Terrain extends ChunkGenerator {

    /** 도로면 블록의 y. */
    static final int GROUND = 63;
    static final int SEA = 60;
    /** 해안 거리의 북쪽 비탈은 이 선부터 4칸씩 두 번 올라간다. */
    static final int TERRACE = -23;
    static final int UPPER_TERRACE = -45;

    private static final int CITY_EDGE = 40;

    private final SimplexOctaveGenerator hills = new SimplexOctaveGenerator(20261225L, 4);
    private final SimplexOctaveGenerator detail = new SimplexOctaveGenerator(77L, 2);

    Terrain() {
        hills.setScale(1 / 90.0);
        detail.setScale(1 / 14.0);
    }

    /** 땅 표면 블록의 y. */
    int height(int x, int z) {
        double noise = hills.noise(x, z, 0.5, 0.5, true);
        double rough = detail.noise(x, z, 0.5, 0.5, true);
        double shore = shoreline(x);
        if (z > shore) {
            double depth = Math.min(16, (z - shore) * (x > CITY_EDGE + 20 || x < -125 ? 0.35 : 9));
            return (int) Math.round(GROUND - depth + (depth > 4 ? rough : 0));
        }
        double town = 1 - smooth((x - 22) / 18.0);
        double base = GROUND + town * (z < UPPER_TERRACE ? 8 : z < TERRACE ? 4 : 0);
        double start = x > CITY_EDGE ? 78 : 66;
        double rise = smooth((-z - start) / 90.0) * (34 + noise * 22);
        double west = smooth((-x - 128) / 60.0) * smooth((20 - z) / 40.0) * (16 + noise * 12);
        double east = smooth((x - 172) / 60.0) * (20 + noise * 14);
        double extra = Math.max(rise, Math.max(west, east));
        return (int) Math.round(base + extra + (extra > 1 ? rough * 1.6 : 0));
    }

    /** 이 z보다 남쪽이 바다다. */
    private static double shoreline(int x) {
        if (x < -125) {
            return 7 + smooth((-125 - x) / 70.0) * 55;
        }
        return 7 + smooth((x - 44) / 26.0) * 72 - smooth((x - 190) / 60.0) * 30;
    }

    private static double smooth(double t) {
        double v = Math.clamp(t, 0, 1);
        return v * v * (3 - 2 * v);
    }

    @Override
    public void generateSurface(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = chunkX * 16 + dx;
                int z = chunkZ * 16 + dz;
                int top = height(x, z);
                int slope = Math.max(Math.abs(height(x + 1, z) - top), Math.abs(height(x, z + 1) - top));
                data.setRegion(dx, info.getMinHeight(), dz, dx + 1, info.getMaxHeight(), dz + 1, Material.AIR);
                data.setRegion(dx, info.getMinHeight(), dz, dx + 1, info.getMinHeight() + 1, dz + 1, Material.BEDROCK);
                data.setRegion(dx, info.getMinHeight() + 1, dz, dx + 1, top - 3, dz + 1, Material.STONE);
                data.setRegion(dx, top - 3, dz, dx + 1, top, dz + 1, Material.DIRT);
                data.setBlock(dx, top, dz, surface(random, top, slope));
                if (top < SEA) {
                    data.setRegion(dx, top + 1, dz, dx + 1, SEA + 1, dz + 1, Material.WATER);
                }
            }
        }
    }

    private static Material surface(Random random, int top, int slope) {
        int roll = random.nextInt(100);
        if (top <= SEA + 1) {
            return roll < 45 ? Material.GRAVEL : roll < 80 ? Material.SAND : Material.ANDESITE;
        }
        if (slope >= 3) {
            return roll < 50 ? Material.STONE : roll < 80 ? Material.ANDESITE : Material.MOSSY_COBBLESTONE;
        }
        return roll < 94 ? Material.GRASS_BLOCK : roll < 97 ? Material.COARSE_DIRT
                : roll < 99 ? Material.PODZOL : Material.MOSS_BLOCK;
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return new BiomeProvider() {
            @Override
            public Biome getBiome(WorldInfo world, int x, int y, int z) {
                return Biome.SWAMP;
            }

            @Override
            public List<Biome> getBiomes(WorldInfo world) {
                return List.of(Biome.SWAMP);
            }
        };
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }
}

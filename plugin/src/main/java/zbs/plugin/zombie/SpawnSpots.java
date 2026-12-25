package zbs.plugin.zombie;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** 좀비가 설 수 있는 자리를 찾는다. 청크를 새로 불러오지 않는다. */
final class SpawnSpots {

    private static final int ATTEMPTS = 6;

    private SpawnSpots() {
    }

    static Location find(Location center, double min, double max) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        World world = center.getWorld();
        for (int i = 0; i < ATTEMPTS; i++) {
            double angle = random.nextDouble(Math.PI * 2);
            double distance = random.nextDouble(min, max);
            int x = (int) Math.floor(center.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(center.getZ() + Math.sin(angle) * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            for (int y = center.getBlockY() + 5; y >= center.getBlockY() - 8; y--) {
                if (standable(world.getBlockAt(x, y, z))) {
                    return new Location(world, x + 0.5, y, z + 0.5, random.nextFloat(360), 0);
                }
            }
        }
        return null;
    }

    static boolean inPlainSight(Player player, Location spot) {
        Location eye = player.getEyeLocation();
        Vector toSpot = spot.clone().add(0, 1.2, 0).toVector().subtract(eye.toVector());
        if (toSpot.angle(eye.getDirection()) > Math.toRadians(60)) {
            return false;
        }
        return eye.getWorld().rayTraceBlocks(eye, toSpot, toSpot.length(), FluidCollisionMode.NEVER, true) == null;
    }

    private static boolean standable(Block feet) {
        return feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable()
                && feet.getRelative(0, -1, 0).isSolid();
    }
}

package zbs.plugin.match;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

/** 가스 경계. 보는 사람 가까이에만 그려 넓은 맵에서도 가볍다. */
final class GasWall {

    private static final Particle.DustOptions GAS = new Particle.DustOptions(Color.fromRGB(0x9C9A5E), 3.4f);
    private static final double SIGHT = 26;
    private static final double GAP = 1.3;

    private GasWall() {
    }

    static void draw(Player viewer, Location middle, double radius) {
        Location at = viewer.getLocation();
        double angle = Math.atan2(at.getZ() - middle.getZ(), at.getX() - middle.getX());
        double span = radius < 1 ? 0 : Math.min(Math.PI, SIGHT / radius);
        for (double a = angle - span; a <= angle + span; a += GAP / Math.max(1, radius)) {
            double x = middle.getX() + Math.cos(a) * radius;
            double z = middle.getZ() + Math.sin(a) * radius;
            if (Math.hypot(x - at.getX(), z - at.getZ()) > SIGHT) {
                continue;
            }
            viewer.spawnParticle(Particle.DUST, x, at.getY() + 1.6, z, 3, 0.35, 1.7, 0.35, 0, GAS, true);
        }
    }
}

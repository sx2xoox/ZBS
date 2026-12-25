package zbs.plugin.world;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;
import zbs.core.noise.NoiseBus;
import zbs.core.noise.NoiseEvent;
import zbs.plugin.config.GameConfig;

/** 걷기·질주·근접 공격이 내는 소음. */
public final class MovementNoise implements Listener {

    private static final double MOVED = 0.4;

    private final Supplier<GameConfig> config;
    private final NoiseBus noise;
    private final Map<UUID, Location> last = new HashMap<>();

    public MovementNoise(Supplier<GameConfig> config, NoiseBus noise) {
        this.config = config;
        this.noise = noise;
    }

    /** 0.5초마다 부른다. */
    public void sample(Player player) {
        Location now = player.getLocation();
        Location before = last.put(player.getUniqueId(), now);
        if (before == null || before.getWorld() != now.getWorld() || before.distance(now) < MOVED
                || player.isFlying() || player.isInsideVehicle()) {
            return;
        }
        publish(player, player.isSneaking() ? "sneak" : player.isSprinting() ? "sprint" : "walk");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        // 총 피해도 같은 이벤트로 오지만 총성이 더 크므로 결과가 달라지지 않는다.
        if (event.getDamager() instanceof Player player && event.getCause() == DamageCause.ENTITY_ATTACK) {
            publish(player, "melee");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        last.remove(event.getPlayer().getUniqueId());
    }

    private void publish(Player player, String id) {
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Location at = player.getLocation();
        noise.publish(new NoiseEvent(at.getWorld().getUID(), at.getX(), at.getY(), at.getZ(),
                config.get().noises().get(id), player.getUniqueId()));
    }
}

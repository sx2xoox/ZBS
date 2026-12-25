package zbs.plugin.world;

import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import zbs.plugin.config.GameConfig;

/** 맵 훼손과 바닐라 몹 스폰을 막는다. */
public final class WorldGuard implements Listener {

    /** 관리자나 플러그인이 의도한 스폰. */
    private static final Set<SpawnReason> INTENDED = Set.of(SpawnReason.CUSTOM, SpawnReason.COMMAND,
            SpawnReason.SPAWNER_EGG, SpawnReason.DEFAULT);

    private final Supplier<GameConfig> config;

    public WorldGuard(Supplier<GameConfig> config) {
        this.config = config;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        guard(event.getPlayer(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        guard(event.getPlayer(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (config.get().settings().blockNaturalSpawns() && event.getEntity() instanceof Mob
                && !INTENDED.contains(event.getSpawnReason())) {
            event.setCancelled(true);
        }
    }

    private void guard(Player player, Cancellable event) {
        boolean builder = player.getGameMode() == GameMode.CREATIVE && player.hasPermission("zbs.build");
        if (config.get().settings().protectBlocks() && !builder) {
            event.setCancelled(true);
        }
    }
}

package zbs.plugin;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import zbs.plugin.combat.Fighter;
import zbs.plugin.match.Match;

/** 바닐라 규칙을 끈다. 크리에이티브 모드는 건드리지 않는다. */
final class Guard implements Listener {

    private final Supplier<Match> match;

    Guard(Supplier<Match> match) {
        this.match = match;
    }

    /** 피해는 모두 이 플러그인이 계산한다. 떨어져도 다치지 않는다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player || event.getEntity() instanceof Mannequin) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHeal(EntityRegainHealthEvent event) {
        event.setCancelled(event.getEntity() instanceof Player);
    }

    @EventHandler
    public void onHunger(FoodLevelChangeEvent event) {
        event.setFoodLevel(20);
    }

    @EventHandler
    public void onReloadKey(PlayerSwapHandItemsEvent event) {
        event.setCancelled(true);
        match.get().reload(event.getPlayer());
    }

    @EventHandler
    public void onSneakWhileWatching(PlayerStopSpectatingEntityEvent event) {
        Fighter fighter = match.get().fighter(event.getPlayer());
        if (fighter != null && match.get().spectating().next(fighter)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        block(event.getPlayer(), event);
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent event) {
        block(event.getPlayer(), event);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            block(player, event);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        block(event.getPlayer(), event);
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        block(event.getPlayer(), event);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        block(event.getPlayer(), event);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        block(event.getPlayer(), event);
    }

    private static void block(Player player, Cancellable event) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            event.setCancelled(true);
        }
    }
}

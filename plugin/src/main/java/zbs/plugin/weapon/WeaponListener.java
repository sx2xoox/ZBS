package zbs.plugin.weapon;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.block.Container;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Interaction;
import org.bukkit.inventory.EquipmentSlot;
import zbs.plugin.item.ItemFactory;

/** 모드 없는 접속의 우클릭 사격과 모두의 F 재장전. 모드 사용자의 사격은 ModLink로 들어온다. */
public final class WeaponListener implements Listener {

    private final WeaponService weapons;
    private final ItemFactory items;

    public WeaponListener(WeaponService weapons, ItemFactory items) {
        this.weapons = weapons;
        this.items = items;
    }

    // 허공 우클릭은 처음부터 취소된 상태로 들어오므로 ignoreCancelled를 쓰지 않는다.
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !holdsGun(event.getPlayer())) {
            return;
        }
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && opens(event)) {
            return;
        }
        if (event.getAction().isRightClick()) {
            event.setCancelled(true);
            pull(event.getPlayer());
        }
    }

    private void pull(Player player) {
        if (!weapons.usesMod(player)) {
            weapons.pullTrigger(player, Bukkit.getCurrentTick());
        }
    }

    /** 총을 든 채로도 상자와 문은 쓸 수 있다. 모드가 없으면 웅크릴 때(조준) 사격이 우선한다. */
    private boolean opens(PlayerInteractEvent event) {
        var block = event.getClickedBlock();
        if (block == null || event.getPlayer().isSneaking() && !weapons.usesMod(event.getPlayer())) {
            return false;
        }
        return block.getState(false) instanceof Container
                || block.getBlockData() instanceof Openable;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        fireAtEntity(event, event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        fireAtEntity(event, event);
    }

    private void fireAtEntity(PlayerInteractEntityEvent event, Cancellable cancellable) {
        if (event.getHand() != EquipmentSlot.HAND || event.getRightClicked() instanceof Interaction
                || !holdsGun(event.getPlayer())) {
            return;
        }
        cancellable.setCancelled(true);
        pull(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (holdsGun(event.getPlayer())) {
            event.setCancelled(true);
            weapons.startReload(event.getPlayer(), Bukkit.getCurrentTick());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeldChange(PlayerItemHeldEvent event) {
        weapons.interrupt(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        weapons.forget(event.getPlayer());
    }

    /** 총으로 때리는 공격은 없다. */
    @EventHandler(ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (!weapons.applyingGunDamage() && event.getDamager() instanceof Player player && holdsGun(player)) {
            event.setCancelled(true);
        }
    }

    /** 바닐라 넉백을 그대로 두면 연사가 좀비를 공중에 띄운다. */
    @EventHandler(ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (weapons.applyingGunDamage()) {
            event.setCancelled(true);
        }
    }

    private boolean holdsGun(Player player) {
        return items.gunOf(player.getInventory().getItemInMainHand()) != null;
    }
}

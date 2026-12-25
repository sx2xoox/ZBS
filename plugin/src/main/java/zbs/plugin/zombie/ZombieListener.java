package zbs.plugin.zombie;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.SoundCategory;
import zbs.plugin.config.SoundCue;

/** 바닐라 좀비 동작 중 겹치는 것을 막는다. */
public final class ZombieListener implements Listener {

    private static final SoundCue DEATH = new SoundCue("minecraft:entity.zombie.death", 0.8f, 0.75f, 0.12f);

    private final ZombieFactory factory;

    public ZombieListener(ZombieFactory factory) {
        this.factory = factory;
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (factory.typeOf(event.getEntity()) != null) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            DEATH.play(event.getEntity().getLocation(), SoundCategory.HOSTILE);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (factory.typeOf(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (factory.typeOf(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }
}

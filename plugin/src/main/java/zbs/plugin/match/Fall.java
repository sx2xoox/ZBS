package zbs.plugin.match;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import zbs.core.match.Side;
import zbs.plugin.combat.Effects;
import zbs.plugin.combat.Field;
import zbs.plugin.combat.Fighter;
import zbs.plugin.item.GunItems;

/** 쓰러진 자리에 남는 것. */
final class Fall {

    private Fall() {
    }

    /** 라운드가 끝날 때까지 누워 있는 몸. */
    static Mannequin show(Field field, Effects effects, Fighter victim) {
        Location at = victim.player().getLocation();
        at.setPitch(0);
        Mannequin fallen = field.place(at.getWorld().spawn(at, Mannequin.class, body -> {
            body.setProfile(ResolvableProfile.resolvableProfile(victim.player().getPlayerProfile()));
            body.setDescription(null);
            body.setPose(Pose.SLEEPING, true);
            body.setCollidable(false);
            body.setInvulnerable(true);
            body.setSilent(true);
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.LEGS}) {
                body.getEquipment().setItem(slot, victim.player().getInventory().getItem(slot));
            }
        }));
        at.getWorld().spawnParticle(Particle.SMOKE, at.clone().add(0, 0.6, 0), 14, 0.3, 0.3, 0.3, 0.02);
        effects.sound(at, "entity.player.death", 0.9f, 0.85f);
        return fallen;
    }

    static void flag(Field field, Effects effects, Location at, Side side, int ticks, Runnable revive) {
        ItemStack banner = ItemStack.of(side == Side.OLIVE ? Material.GREEN_BANNER : Material.ORANGE_BANNER);
        ItemDisplay pole = field.place(at.getWorld().spawn(at.clone().add(0, 1, 0), ItemDisplay.class, display -> {
            display.setItemStack(banner);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.HEAD);
        }));
        field.run(age -> {
            if (age % 20 == 0) {
                effects.sound(at, "block.note_block.chime", 1.6f, 0.8f + age / 60f);
                at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 1, 0), 16, 0.4, 0.8, 0.4, 0,
                        new Particle.DustOptions(GunItems.color(side), 1.4f));
            }
            if (age < ticks) {
                return true;
            }
            effects.sound(at, "item.totem.use", 0.9f, 1.3f);
            pole.remove();
            revive.run();
            return false;
        });
    }
}

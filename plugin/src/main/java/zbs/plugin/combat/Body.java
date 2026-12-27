package zbs.plugin.combat;

import java.util.function.Supplier;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.plugin.Plugin;
import zbs.core.augment.Augment;
import zbs.core.augment.Tuning;
import zbs.plugin.config.GameConfig;

/** 증강과 총에 따라 달라지는 몸. 속도, 점프, 중력, 크기, 최대 체력. */
public final class Body {

    private final Supplier<GameConfig> config;
    private final NamespacedKey key;

    public Body(Plugin plugin, Supplier<GameConfig> config) {
        this.config = config;
        this.key = new NamespacedKey(plugin, "body");
    }

    /** 라운드 시작 때 크기와 체력을 정하고 가득 채운다. */
    public void prepare(Fighter fighter) {
        Tuning tuning = config.get().tuning();
        boolean small = fighter.has(Augment.SMALL);
        double max = config.get().rules().health();
        max *= small ? tuning.get(Augment.SMALL, "health") : 1;
        max *= fighter.has(Augment.GLASS_CANNON) ? tuning.get(Augment.GLASS_CANNON, "health") : 1;
        fighter.maxHealth = max;
        fighter.health = max;
        fighter.player().getAttribute(Attribute.MAX_HEALTH).setBaseValue(max / Combat.HEALTH_PER_HEART);
        Combat.showHealth(fighter);
        scale(fighter, Attribute.SCALE, small ? tuning.get(Augment.SMALL, "scale") : 1);
        tick(fighter, 0);
    }

    public void tick(Fighter fighter, long now) {
        Tuning tuning = config.get().tuning();
        double speed = 1;
        if (fighter.gun != null) {
            speed *= fighter.gun.speed();
            speed *= fighter.aiming ? 1 - fighter.spec.aimSlow() : 1;
        }
        speed *= fighter.has(Augment.SMALL) ? tuning.get(Augment.SMALL, "speed") : 1;
        speed *= now < fighter.rushingUntil ? tuning.get(Augment.REAPER, "speed") : 1;
        speed *= now < fighter.slowedUntil ? tuning.get(Augment.SLOW_ROUND, "slow") : 1;
        double gravity = 1;
        double jump = 1;
        if (fighter.has(Augment.LOW_GRAVITY)) {
            gravity = tuning.get(Augment.LOW_GRAVITY, "gravity");
            // 높이는 속도의 제곱을 중력으로 나눈 값에 비례한다.
            jump = Math.sqrt(tuning.get(Augment.LOW_GRAVITY, "jump") * gravity);
        }
        scale(fighter, Attribute.MOVEMENT_SPEED, fighter.frozen ? 0 : speed);
        scale(fighter, Attribute.JUMP_STRENGTH, fighter.frozen ? 0 : jump);
        scale(fighter, Attribute.GRAVITY, gravity);
    }

    /** 원래 몸으로 되돌린다. */
    public void clear(Fighter fighter) {
        fighter.frozen = false;
        for (Attribute attribute : new Attribute[] {Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH,
            Attribute.GRAVITY, Attribute.SCALE}) {
            scale(fighter, attribute, 1);
        }
        fighter.player().getAttribute(Attribute.MAX_HEALTH).setBaseValue(20);
        fighter.player().setHealth(20);
    }

    private void scale(Fighter fighter, Attribute attribute, double factor) {
        AttributeInstance instance = fighter.player().getAttribute(attribute);
        AttributeModifier current = instance.getModifier(key);
        double amount = factor - 1;
        if (current == null ? Math.abs(amount) < 1e-9 : Math.abs(current.getAmount() - amount) < 1e-9) {
            return;
        }
        if (current != null) {
            instance.removeModifier(key);
        }
        if (Math.abs(amount) >= 1e-9) {
            instance.addTransientModifier(new AttributeModifier(key, amount,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }
}

package zbs.plugin.combat;

import java.util.Collection;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import zbs.core.augment.Augment;
import zbs.core.net.ModMessage;
import zbs.core.net.ModMessage.Effect;
import zbs.core.net.ModMessage.HitKind;
import zbs.plugin.config.GameConfig;

/** 체력과 죽음. 바닐라 피해는 쓰지 않는다. */
public final class Combat {

    /** 바닐라 하트 하나가 몇인지. 체력 100이 하트 20칸이다. */
    public static final double HEALTH_PER_HEART = 5;

    /** 죽었을 때. */
    public interface Down {
        void accept(Fighter victim, Fighter killer, Blow blow);
    }

    /**
     * @param bullet 총알 한 번. 거울 방패가 막을 수 있다
     * @param cause  총이 아닌 이유. 총이면 빈 문자열
     */
    public record Blow(double damage, boolean head, boolean bullet, String cause) {
        static Blow of(double damage, String cause) {
            return new Blow(damage, false, false, cause);
        }
    }

    private final Supplier<GameConfig> config;
    private final Supplier<Collection<Fighter>> fighters;
    private final BooleanSupplier live;
    private final Field field;
    private final Effects effects;
    private final Effects.Net net;
    private final Down down;

    public Combat(Supplier<GameConfig> config, Supplier<Collection<Fighter>> fighters, BooleanSupplier live,
                  Field field, Effects effects, Effects.Net net, Down down) {
        this.config = config;
        this.fighters = fighters;
        this.live = live;
        this.field = field;
        this.effects = effects;
        this.net = net;
        this.down = down;
    }

    /** @return 실제로 맞았으면 true. 거울 방패가 돌려보냈으면 false */
    public boolean hurt(Fighter victim, Fighter attacker, Blow blow) {
        if (!victim.alive || !live.getAsBoolean() || blow.damage() <= 0) {
            return false;
        }
        if (blow.bullet() && attacker != null && attacker != victim && victim.has(Augment.MIRROR)
                && victim.charges.merge(Augment.MIRROR, -1, (a, b) -> a + b) >= 0) {
            effects.sound(victim.eye(), "item.shield.block", 1.4f, 1.6f);
            effects.sound(victim.eye(), "block.amethyst_block.break", 1.6f, 1.3f);
            effects.arc(victim.eye(), attacker.eye());
            hurt(attacker, victim, Blow.of(blow.damage(), "거울 방패"));
            return false;
        }
        double dealt = Math.min(blow.damage(), victim.health);
        victim.health -= dealt;
        boolean dead = victim.health <= 0.001;
        if (attacker != null && attacker != victim) {
            attacker.damageDealt += dealt;
            net.send(attacker.player(), new ModMessage.Hit(dead ? HitKind.KILL
                    : blow.head() ? HitKind.HEAD : HitKind.BODY));
            if (attacker.alive && attacker.has(Augment.VAMPIRE)) {
                heal(attacker, dealt * config.get().tuning().get(Augment.VAMPIRE, "heal"));
            }
        }
        if (dead) {
            down.accept(victim, attacker, blow);
            return true;
        }
        showHealth(victim);
        Location from = attacker == null ? victim.player().getLocation() : attacker.player().getLocation();
        Vector toward = from.toVector().subtract(victim.player().getLocation().toVector());
        float yaw = (float) Math.toDegrees(Math.atan2(toward.getZ(), toward.getX())) - victim.player().getYaw();
        victim.player().playHurtAnimation(yaw);
        effects.sound(victim.player().getLocation(), "entity.player.hurt", 0.5f, 0.95f);
        net.send(victim.player(), new ModMessage.Screen(Effect.HURT,
                (float) Math.clamp(dealt / 40, 0.25, 1)));
        return true;
    }

    public void heal(Fighter fighter, double amount) {
        fighter.health = Math.min(fighter.maxHealth, fighter.health + amount);
        showHealth(fighter);
    }

    public static void showHealth(Fighter fighter) {
        fighter.player().setHealth(Math.clamp(fighter.health / HEALTH_PER_HEART, 0.1,
                fighter.maxHealth / HEALTH_PER_HEART));
    }

    /**
     * 반경 안의 적에게 피해를 주고 밀어낸다. 쏜 사람은 다치지 않고 밀리기만 한다.
     *
     * @param spared 이미 직접 맞아 폭발 피해는 받지 않는 사람. 없으면 null
     */
    public void explode(Location at, double radius, double damage, double knockback, Fighter owner,
                        Fighter spared, String cause) {
        effects.burst(at, radius);
        for (Fighter near : fighters.get()) {
            if (!near.alive || near.player().getWorld() != at.getWorld()
                    || near != owner && !near.hittableBy(owner)) {
                continue;
            }
            Vector away = near.box(0).getCenter().subtract(at.toVector());
            double distance = Math.max(0, away.length() - 0.5);
            if (distance > radius || !Effects.sees(at.clone().add(0, 0.1, 0), near.eye())) {
                continue;
            }
            double strength = 1 - 0.6 * distance / radius;
            push(near, away, knockback * strength);
            if (near != owner && near != spared) {
                hurt(near, owner, Blow.of(damage * strength, cause));
            }
        }
        explodePuppets(at, radius, damage, owner);
    }

    private void explodePuppets(Location at, double radius, double damage, Fighter owner) {
        for (Puppet puppet : field.puppets()) {
            Location eye = puppet.eye();
            if (eye.getWorld() != at.getWorld() || !puppet.hittableBy(owner)) {
                continue;
            }
            double distance = Math.max(0, puppet.box(0).getCenter().distance(at.toVector()) - 0.5);
            if (distance <= radius && Effects.sees(at.clone().add(0, 0.1, 0), eye)) {
                net.send(owner.player(), new ModMessage.Hit(HitKind.BODY));
                puppet.hit(owner, new Puppet.Hurt(damage * (1 - 0.6 * distance / radius), false));
            }
        }
    }

    public void push(Fighter victim, Vector away, double power) {
        if (power <= 0) {
            return;
        }
        Vector flat = away.clone().setY(0);
        if (flat.lengthSquared() > 1e-6) {
            flat.normalize();
        }
        victim.player().setVelocity(flat.multiply(power).setY(0.18 + power * 0.22));
    }
}
